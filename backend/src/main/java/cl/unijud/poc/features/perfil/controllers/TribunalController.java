package cl.unijud.poc.features.perfil.controllers;

import java.util.List;

import jakarta.servlet.http.HttpSession;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/tribunal")
class TribunalController {
    private static final String ACTIVE = "UNIJUD_TRIBUNAL_ACTIVO";
    private final JdbcClient jdbc;

    /**
     * Propósito: consultar y elegir el tribunal activo de la sesión.
     * Detalle: guarda el cliente JDBC que leerá las asignaciones de la cuenta.
     * Observación: no consulta tribunales durante la construcción.
     */
    TribunalController(JdbcClient jdbc) { this.jdbc = jdbc; }

    /**
     * Propósito: mostrar el tribunal activo y los asignados a la cuenta.
     * Detalle: lee el atributo de sesión; si no hay selección y la cuenta tiene un solo tribunal, lo deja activo.
     * Observación: no comprueba un permiso extra. La lista sale de las asignaciones abiertas.
     */
    @GetMapping
    ResponseEntity<View> current(Authentication auth, HttpSession session) {
        String selected = (String) session.getAttribute(ACTIVE);
        List<String> tribunals = assignedTribunals(auth);
        if (selected == null && tribunals.size() == 1) { selected = tribunals.getFirst(); session.setAttribute(ACTIVE, selected); }
        return ResponseEntity.ok(new View(selected, tribunals));
    }

    /**
     * Propósito: listar los códigos de tribunal abiertos de la cuenta autenticada.
     * Detalle: une usuario, asignación y tribunal vigentes y ordena por código.
     * Observación: una asignación con fin no entra. No filtra por el tribunal ya elegido.
     */
    private List<String> assignedTribunals(Authentication auth) {
        return jdbc.sql("""
                SELECT t.codigo FROM usuario u
                JOIN usuario_tribunal ut ON ut.id_usuario=u.id_usuario
                JOIN tribunal t ON t.id_tribunal=ut.id_tribunal
                WHERE u.proveedor='POC' AND u.subject=:usuario AND u.estado='ACTIVO'
                  AND ut.fin IS NULL
                ORDER BY t.codigo
                """).param("usuario", auth.getName()).query(String.class).list();
    }

    /**
     * Propósito: dejar en sesión un tribunal que la cuenta tiene asignado.
     * Detalle: cuenta la asignación abierta de ese código; si no hay fila responde 403. Si hay, guarda el código y devuelve la vista.
     * Observación: no acepta un tribunal ajeno. El cuerpo no se valida más allá de esa cuenta.
     */
    @PostMapping
    ResponseEntity<View> select(Authentication auth, HttpSession session, @RequestBody Selection body) {
        boolean allowed = jdbc.sql("""
                SELECT COUNT(*) FROM usuario u JOIN usuario_tribunal ut ON ut.id_usuario=u.id_usuario
                JOIN tribunal t ON t.id_tribunal=ut.id_tribunal
                WHERE u.proveedor='POC' AND u.subject=:usuario AND u.estado='ACTIVO'
                  AND t.codigo=:tribunal AND ut.fin IS NULL
                """).param("usuario", auth.getName()).param("tribunal", body.tribunal()).query(Number.class).single().intValue() > 0;
        if (!allowed) return ResponseEntity.status(403).build();
        session.setAttribute(ACTIVE, body.tribunal());
        return ResponseEntity.ok(new View(body.tribunal(), assignedTribunals(auth)));
    }

    record Selection(String tribunal) {}
    record View(String activo, List<String> tribunales) {}
}
