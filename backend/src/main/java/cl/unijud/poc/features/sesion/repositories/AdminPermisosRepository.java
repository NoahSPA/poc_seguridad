package cl.unijud.poc.features.sesion.repositories;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class AdminPermisosRepository {
    private final JdbcClient jdbc;

    public AdminPermisosRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    public boolean isAdmin(String username) {
        return jdbc.sql("""
                SELECT EXISTS (SELECT 1 FROM perfil_simulacion WHERE usuario = :usuario AND rol = 'ADMIN_PERMISOS')
                """).param("usuario", username).query(Boolean.class).single();
    }
}
