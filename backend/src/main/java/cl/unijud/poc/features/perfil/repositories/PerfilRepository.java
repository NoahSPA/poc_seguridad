package cl.unijud.poc.features.perfil.repositories;

import java.util.List;
import java.util.Optional;

import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import jakarta.servlet.http.HttpServletRequest;

@Repository
public class PerfilRepository {
    private final JdbcClient jdbc;
    private final HttpServletRequest request;

    /**
     * Propósito: preparar las consultas de perfiles históricos y del modelo.
     * Detalle: recibe el cliente SQL administrado por Spring y lo conserva para lecturas parametrizadas.
     * Observación: no consulta ni cachea perfiles durante la construcción.
     */
    public PerfilRepository(JdbcClient jdbc, HttpServletRequest request) {
        this.jdbc = jdbc;
        this.request = request;
    }

    /**
     * Propósito: saber si el perfil puede leerse desde el modelo 1.0.
     * Detalle: cuenta filas de usuario. Si la tabla no existe, responde falso.
     * Observación: un falso deja el perfil histórico solo cuando el modelo no está en esa base.
     */
    public boolean modeloPresente() {
        try {
            jdbc.sql("SELECT COUNT(*) FROM usuario").query(Number.class).single();
            return true;
        } catch (DataAccessException absent) {
            return false;
        }
    }

    /**
     * Propósito: leer el rol y el tribunal abiertos de una cuenta del modelo.
     * Detalle: une usuario, rol y tribunal vigentes y devuelve el primero.
     * Observación: no usa perfil_judicial. Una cuenta sin rol abierto no aparece.
     */
    public Optional<Assignment> modelo(String username) {
        return jdbc.sql("""
                SELECT r.codigo AS rol, t.codigo AS tribunal_id
                FROM usuario u
                JOIN usuario_rol ur ON ur.id_usuario = u.id_usuario
                JOIN rol r ON r.id_rol = ur.id_rol
                LEFT JOIN usuario_tribunal ut ON ut.id_usuario = u.id_usuario AND ut.fin IS NULL
                LEFT JOIN tribunal t ON t.id_tribunal = ut.id_tribunal
                WHERE u.proveedor = 'POC' AND u.subject = :usuario AND u.estado = 'ACTIVO'
                  AND ur.fin IS NULL AND ur.revocado_en IS NULL AND r.estado = 'ACTIVO'
                  AND (:tribunal IS NULL OR t.codigo = :tribunal)
                FETCH FIRST 1 ROW ONLY
                """).param("usuario", username)
                .param("tribunal", selectedTribunal())
                .query((row, index) -> new Assignment(row.getString("rol"), row.getString("tribunal_id")))
                .optional();
    }

    /**
     * Propósito: listar los permisos abiertos de la cuenta en el modelo.
     * Detalle: une los roles vigentes con rol_permiso y permiso activos.
     * Observación: un permiso cerrado no entra. No lee la matriz histórica.
     */
    public List<String> permisosModelo(String username) {
        return jdbc.sql("""
                SELECT DISTINCT p.codigo
                FROM usuario u
                JOIN usuario_rol ur ON ur.id_usuario = u.id_usuario
                JOIN rol_permiso rp ON rp.id_rol = ur.id_rol
                JOIN permiso p ON p.id_permiso = rp.id_permiso
                WHERE u.proveedor = 'POC' AND u.subject = :usuario AND u.estado = 'ACTIVO'
                  AND ur.fin IS NULL AND ur.revocado_en IS NULL
                  AND rp.fin IS NULL AND p.estado = 'ACTIVO'
                  AND (:tribunal IS NULL OR EXISTS (
                    SELECT 1 FROM ambito a JOIN tribunal t ON t.id_tribunal = a.id_tribunal
                    WHERE a.id_ambito = ur.id_ambito AND t.codigo = :tribunal
                  ))
                ORDER BY p.codigo
                """).param("usuario", username).param("tribunal", selectedTribunal()).query(String.class).list();
    }

    /**
     * Propósito: acotar el perfil al tribunal elegido en la sesión.
     * Detalle: lee el atributo de sesión del tribunal activo y devuelve el código si es un texto no vacío.
     * Observación: sin sesión o con un valor inutilizable devuelve nulo y la consulta no filtra por tribunal.
     */
    private String selectedTribunal() {
        var session = request.getSession(false);
        Object selected = session == null ? null : session.getAttribute("UNIJUD_TRIBUNAL_ACTIVO");
        return selected instanceof String value && !value.isBlank() ? value : null;
    }

    /**
     * Propósito: leer la asignación judicial histórica de una cuenta.
     * Detalle: consulta rol y tribunal por usuario y devuelve la primera asignación encontrada.
     * Observación: la ausencia de fila se representa como Optional vacío.
     */
    public Optional<Assignment> judicial(String username) {
        return assignment("SELECT rol, tribunal_id FROM perfil_judicial WHERE usuario = :usuario", username);
    }

    /**
     * Propósito: leer la asignación de simulación histórica de una cuenta.
     * Detalle: consulta rol y tribunal en perfil_simulacion y devuelve una asignación opcional.
     * Observación: no concede permisos; solo expone el perfil vigente al caso de uso.
     */
    public Optional<Assignment> simulation(String username) {
        return assignment("SELECT rol, tribunal_id FROM perfil_simulacion WHERE usuario = :usuario", username);
    }

    /**
     * Propósito: comprobar si la cuenta tiene perfil auditor histórico.
     * Detalle: busca una fila por usuario y devuelve verdadero cuando existe.
     * Observación: no sustituye la comprobación de permisos del modelo cuando ese catálogo está presente.
     */
    public boolean auditor(String username) {
        return jdbc.sql("SELECT 1 FROM perfil_auditor WHERE usuario = :usuario")
                .param("usuario", username).query(Integer.class).optional().isPresent();
    }

    /**
     * Propósito: ejecutar la consulta parametrizada común a perfiles históricos.
     * Detalle: enlaza el usuario, transforma la fila en Assignment y devuelve como máximo una coincidencia.
     * Observación: el SQL lo proporciona únicamente el código interno del repositorio.
     */
    private Optional<Assignment> assignment(String sql, String username) {
        return jdbc.sql(sql).param("usuario", username)
                .query((row, index) -> new Assignment(row.getString("rol"), row.getString("tribunal_id")))
                .optional();
    }

    public record Assignment(String rol, String tribunal) {}
}
