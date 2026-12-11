package cl.unijud.poc.judicial;

import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
class PublicCaseController {
    private final JdbcClient jdbc;

    PublicCaseController(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @GetMapping("/api/v1/causas/publicas")
    ResponseEntity<PublicCase> findByRit(@RequestParam(name = "rit", defaultValue = "") String input) {
        var rit = Rit.normalize(input);
        if (rit.isEmpty()) {
            return ResponseEntity.badRequest().build();
        }

        return ResponseEntity.of(jdbc.sql("""
                        SELECT p.rit, p.tipo_procedimiento, p.tribunal, p.estado
                        FROM causa_publica p
                        WHERE p.rit = :rit
                          AND NOT EXISTS (SELECT 1 FROM causa_restringida r WHERE r.rit = p.rit)
                        """)
                .param("rit", rit.orElseThrow())
                .query((row, index) -> new PublicCase(row.getString("rit"), row.getString("tipo_procedimiento"),
                        row.getString("tribunal"), row.getString("estado")))
                .optional());
    }

    record PublicCase(String rit, String tipoProcedimiento, String tribunal, String estado) {}
}
