package cl.unijud.poc.features.causa.publica.repositories;

import java.util.Optional;

import cl.unijud.poc.features.causa.PublicCase;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class PublicCaseRepository {
    private final JdbcClient jdbc;

    /**
     * Propósito: conservar el cliente SQL usado por las consultas públicas.
     * Detalle: recibe el cliente configurado por Spring y lo guarda para las operaciones posteriores.
     * Observación: no abre conexiones ni ejecuta consultas durante la construcción.
     */
    public PublicCaseRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /**
     * Propósito: buscar una causa pública que no haya sido restringida.
     * Detalle: consulta por RIT, excluye cualquier coincidencia en causa_restringida y transforma la fila visible en DTO.
     * Observación: la ausencia de fila se representa como Optional vacío y no revela si existía una causa reservada.
     */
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
