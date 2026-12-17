package cl.unijud.poc.features.causa.registro.repositories;

import java.util.Optional;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class CaseRegistrationRepository {
    private final JdbcClient jdbc;

    /**
     * Propósito: preparar el acceso SQL para registrar causas y sus RIT.
     * Detalle: recibe el cliente JDBC administrado por Spring y lo conserva para las operaciones transaccionales.
     * Observación: no ejecuta SQL al construir el repositorio.
     */
    public CaseRegistrationRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /**
     * Propósito: insertar los metadatos de una causa pública.
     * Detalle: enlaza RIT, procedimiento, tribunal y estado mediante parámetros SQL y confirma la actualización.
     * Observación: la unicidad del RIT se garantiza en la base y la transacción la controla el caso de uso.
     */
    public void insertPublic(String rit, String procedure, String court, String estado) {
        jdbc.sql("""
                INSERT INTO causa_publica (rit, tipo_procedimiento, tribunal, estado)
                VALUES (:rit, :tipo, :tribunal, :estado)
                """).param("rit", rit).param("tipo", procedure).param("tribunal", court)
                .param("estado", estado).update();
    }

    /**
     * Propósito: insertar una causa reservada asociada a un tribunal.
     * Detalle: persiste el RIT, el identificador de tribunal y la clasificación RESERVADA con parámetros enlazados.
     * Observación: no acepta una clasificación enviada por el cliente.
     */
    public void insertReserved(String rit, String court) {
        jdbc.sql("""
                INSERT INTO causa_restringida (rit, tribunal_id, clasificacion)
                VALUES (:rit, :tribunal, 'RESERVADA')
                """).param("rit", rit).param("tribunal", court).update();
    }

    /**
     * Propósito: obtener el rol y tribunal judicial vigentes de una cuenta.
     * Detalle: consulta el perfil judicial por usuario y transforma la primera fila en una asignación.
     * Observación: una cuenta sin perfil devuelve Optional vacío.
     */
    public Optional<Assignment> assignment(String username) {
        return jdbc.sql("""
                SELECT rol, tribunal_id FROM perfil_judicial WHERE usuario = :usuario
                """).param("usuario", username)
                .query((row, index) -> new Assignment(row.getString("rol"), row.getString("tribunal_id")))
                .optional();
    }

    /**
     * Propósito: comprobar si un RIT ya fue ocupado por una causa.
     * Detalle: cuenta la clave en causa_rit y devuelve el total obtenido.
     * Observación: la comprobación no reemplaza la restricción única frente a concurrencia.
     */
    public long countRit(String rit) {
        return jdbc.sql("SELECT COUNT(*) FROM causa_rit WHERE rit = :rit")
                .param("rit", rit).query(Long.class).single();
    }

    /**
     * Propósito: reservar atómicamente un RIT antes de crear la causa.
     * Detalle: inserta la clave sintética y deja que la base rechace duplicados concurrentes.
     * Observación: el llamador traduce la violación de unicidad a conflicto funcional.
     */
    public void insertRit(String rit) {
        jdbc.sql("INSERT INTO causa_rit (rit) VALUES (:rit)").param("rit", rit).update();
    }

    public record Assignment(String role, String tribunal) {}
}
