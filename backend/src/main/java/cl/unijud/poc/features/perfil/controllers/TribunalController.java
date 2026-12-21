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

    TribunalController(JdbcClient jdbc) { this.jdbc = jdbc; }

    @GetMapping
    ResponseEntity<View> current(Authentication auth, HttpSession session) {
        String selected = (String) session.getAttribute(ACTIVE);
        List<String> tribunals = assignedTribunals(auth);
        if (selected == null && tribunals.size() == 1) { selected = tribunals.getFirst(); session.setAttribute(ACTIVE, selected); }
        return ResponseEntity.ok(new View(selected, tribunals));
    }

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
