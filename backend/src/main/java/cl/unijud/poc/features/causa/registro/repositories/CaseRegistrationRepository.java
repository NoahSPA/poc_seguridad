package cl.unijud.poc.features.causa.registro.repositories;

import java.util.Optional;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class CaseRegistrationRepository {
    private final JdbcClient jdbc;

    public CaseRegistrationRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    public void insertPublic(String rit, String procedure, String court, String estado) {
        jdbc.sql("""
                INSERT INTO causa_publica (rit, tipo_procedimiento, tribunal, estado)
                VALUES (:rit, :tipo, :tribunal, :estado)
                """).param("rit", rit).param("tipo", procedure).param("tribunal", court)
                .param("estado", estado).update();
    }

    public void insertReserved(String rit, String court) {
        jdbc.sql("""
                INSERT INTO causa_restringida (rit, tribunal_id, clasificacion)
                VALUES (:rit, :tribunal, 'RESERVADA')
                """).param("rit", rit).param("tribunal", court).update();
    }

    public Optional<Assignment> assignment(String username) {
        return jdbc.sql("""
                SELECT rol, tribunal_id FROM perfil_judicial WHERE usuario = :usuario
                """).param("usuario", username)
                .query((row, index) -> new Assignment(row.getString("rol"), row.getString("tribunal_id")))
                .optional();
    }

    public long countRit(String rit) {
        return jdbc.sql("SELECT COUNT(*) FROM causa_rit WHERE rit = :rit")
                .param("rit", rit).query(Long.class).single();
    }

    public void insertRit(String rit) {
        jdbc.sql("INSERT INTO causa_rit (rit) VALUES (:rit)").param("rit", rit).update();
    }

    public record Assignment(String role, String tribunal) {}
}
