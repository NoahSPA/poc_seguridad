package cl.unijud.poc.features.causa.publica.repositories;

import java.util.Optional;

import cl.unijud.poc.features.causa.PublicCase;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class PublicCaseRepository {
    private final JdbcClient jdbc;

    public PublicCaseRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    public Optional<PublicCase> findVisible(String rit) {
        return jdbc.sql("""
                        SELECT p.rit, p.tipo_procedimiento, p.tribunal, p.estado
                        FROM causa_publica p
                        WHERE p.rit = :rit
                          AND NOT EXISTS (SELECT 1 FROM causa_restringida r WHERE r.rit = p.rit)
                        """)
                .param("rit", rit)
                .query((row, index) -> new PublicCase(row.getString("rit"), row.getString("tipo_procedimiento"),
                        row.getString("tribunal"), row.getString("estado")))
                .optional();
    }
}
