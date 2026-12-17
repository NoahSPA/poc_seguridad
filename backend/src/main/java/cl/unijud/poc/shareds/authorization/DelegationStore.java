package cl.unijud.poc.shareds.authorization;

import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import cl.unijud.poc.shareds.audit.AuditStorage;
import org.springframework.stereotype.Repository;

@Repository
class DelegationStore {
    private final AuditStorage storage;

    /**
     * Propósito: preparar el repositorio segregado de grants y revocaciones.
     * Detalle: recibe el almacenamiento de auditoría que expone la conexión escritora autorizada.
     * Observación: el repositorio no crea tablas ni administra credenciales.
     */
    DelegationStore(AuditStorage storage) {
        this.storage = storage;
    }

    /**
     * Propósito: encontrar otorgantes cuyos grants siguen vigentes para un beneficiario.
     * Detalle: filtra usuario, RIT, tipo, ventana temporal y ausencia de revocación.
     * Observación: si el almacén no está configurado devuelve vacío y no concede acceso.
     */
    List<String> activeGrantors(String user, String rit, Instant instant, boolean exceptional) {
        if (!storage.writableConfigured()) {
            return List.of();
        }
        return storage.writer().sql("""
                        SELECT DISTINCT d.otorgante FROM delegacion_causa d
                        WHERE d.beneficiario = :user AND d.rit = :rit AND d.accion = 'LECTURA_RESERVADA'
                          AND d.inicio <= :instant AND d.expira > :instant AND d.excepcional = :exceptional
                          AND NOT EXISTS (SELECT 1 FROM revocacion_delegacion r WHERE r.delegacion_id = d.id)
                        """).param("user", user).param("rit", rit).param("instant", instant.atOffset(ZoneOffset.UTC))
                .param("exceptional", exceptional)
                .query(String.class).list();
    }

    /**
     * Propósito: persistir un grant temporal en la tabla segregada.
     * Detalle: inserta otorgante, beneficiario, alcance, vigencia, motivo, ticket y tipo de acceso con parámetros.
     * Observación: la transacción exterior coordina esta inserción con su evento de auditoría.
     */
    void insert(Grant grant) {
        storage.writer().sql("""
                        INSERT INTO delegacion_causa (id, otorgante, beneficiario, rit, accion, inicio, expira, motivo, ticket, excepcional)
                        VALUES (:id, :grantor, :user, :rit, 'LECTURA_RESERVADA', :start, :expires, :reason, :ticket, :exceptional)
                        """).param("id", grant.id()).param("grantor", grant.grantor()).param("user", grant.beneficiary())
                .param("rit", grant.rit()).param("start", grant.startsAt().atOffset(ZoneOffset.UTC))
                .param("expires", grant.expiresAt().atOffset(ZoneOffset.UTC))
                .param("reason", grant.reason()).param("ticket", grant.ticket()).param("exceptional", grant.exceptional()).update();
    }

    /**
     * Propósito: recuperar un grant perteneciente al otorgante autenticado.
     * Detalle: filtra por identificador y otorgante y reconstruye el registro con sus fechas y atributos.
     * Observación: un grant de otra cuenta se comporta como inexistente.
     */
    Optional<Grant> findOwned(UUID id, String grantor) {
        return storage.writer().sql("""
                        SELECT id, otorgante, beneficiario, rit, inicio, expira, motivo, ticket, excepcional
                        FROM delegacion_causa WHERE id = :id AND otorgante = :grantor
                        """).param("id", id).param("grantor", grantor)
                .query((row, index) -> new Grant(row.getObject("id", UUID.class), row.getString("otorgante"),
                        row.getString("beneficiario"), row.getString("rit"), row.getObject("inicio", OffsetDateTime.class).toInstant(),
                        row.getObject("expira", OffsetDateTime.class).toInstant(), row.getString("motivo"), row.getString("ticket"), row.getBoolean("excepcional")))
                .optional();
    }

    /**
     * Propósito: comprobar si un grant ya tiene revocación persistida.
     * Detalle: consulta la existencia de la fila de revocación para el identificador recibido.
     * Observación: la respuesta se usa para mantener la revocación idempotente.
     */
    boolean revoked(UUID id) {
        return storage.writer().sql("SELECT EXISTS (SELECT 1 FROM revocacion_delegacion WHERE delegacion_id = :id)")
                .param("id", id).query(Boolean.class).single();
    }

    /**
     * Propósito: registrar la revocación de un grant.
     * Detalle: inserta identificador, instante UTC y responsable en la tabla append-only.
     * Observación: una segunda inserción puede producir conflicto de unicidad y la capa superior decide si es carrera válida.
     */
    void revoke(UUID id, String actor, Instant time) {
        storage.writer().sql("""
                        INSERT INTO revocacion_delegacion (delegacion_id, momento, responsable)
                        VALUES (:id, :time, :actor)
                        """).param("id", id).param("time", time.atOffset(ZoneOffset.UTC)).param("actor", actor).update();
    }

    record Grant(UUID id, String grantor, String beneficiary, String rit, Instant startsAt, Instant expiresAt,
            String reason, String ticket, boolean exceptional) {}
}
