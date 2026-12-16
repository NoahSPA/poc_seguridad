package cl.unijud.poc.features.perfil.repositories;

import java.util.List;
import java.util.Optional;

import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class PerfilRepository {
    private final JdbcClient jdbc;

    public PerfilRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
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
                FETCH FIRST 1 ROW ONLY
                """).param("usuario", username)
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
                ORDER BY p.codigo
                """).param("usuario", username).query(String.class).list();
    }

    public Optional<Assignment> judicial(String username) {
        return assignment("SELECT rol, tribunal_id FROM perfil_judicial WHERE usuario = :usuario", username);
    }

    public Optional<Assignment> simulation(String username) {
        return assignment("SELECT rol, tribunal_id FROM perfil_simulacion WHERE usuario = :usuario", username);
    }

    public boolean auditor(String username) {
        return jdbc.sql("SELECT 1 FROM perfil_auditor WHERE usuario = :usuario")
                .param("usuario", username).query(Integer.class).optional().isPresent();
    }

    private Optional<Assignment> assignment(String sql, String username) {
        return jdbc.sql(sql).param("usuario", username)
                .query((row, index) -> new Assignment(row.getString("rol"), row.getString("tribunal_id")))
                .optional();
    }

    public record Assignment(String rol, String tribunal) {}
}
