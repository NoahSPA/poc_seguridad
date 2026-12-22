package cl.unijud.poc.features.sesion.repositories;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class AdminPermisosRepository {
    private final JdbcClient jdbc;

    /**
     * Propósito: consultar si una cuenta tiene el perfil de administración de permisos.
     * Detalle: guarda el cliente JDBC que usará la lectura parametrizada.
     * Observación: no consulta perfiles durante la construcción.
     */
    public AdminPermisosRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /**
     * Propósito: saber si la cuenta puede revocar sesiones.
     * Detalle: cuenta filas de perfil_simulacion con rol ADMIN_PERMISOS para el usuario indicado.
     * Observación: Oracle no acepta SELECT EXISTS en la lista de proyección; un fallo de consulta no concede el permiso.
     */
    public boolean isAdmin(String username) {
        Long matches = jdbc.sql("""
                SELECT COUNT(*) FROM perfil_simulacion WHERE usuario = :usuario AND rol = 'ADMIN_PERMISOS'
                """).param("usuario", username).query(Long.class).single();
        return matches != null && matches > 0;
    }
}
