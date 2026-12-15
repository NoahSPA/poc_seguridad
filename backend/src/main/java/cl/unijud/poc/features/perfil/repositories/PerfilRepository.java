package cl.unijud.poc.features.perfil.repositories;

import java.util.Optional;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class PerfilRepository {
    private final JdbcClient jdbc;

    public PerfilRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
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
