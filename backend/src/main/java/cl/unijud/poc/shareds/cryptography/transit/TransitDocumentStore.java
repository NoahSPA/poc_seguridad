package cl.unijud.poc.shareds.cryptography.transit;

import java.security.MessageDigest;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.util.Arrays;
import java.util.Optional;
import java.util.UUID;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.core.support.SqlBinaryValue;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

@Repository
@ConditionalOnProperty(name = "unijud.transit.enabled", havingValue = "true")
public class TransitDocumentStore {
    public static final int MAX_BYTES = 10 * 1024 * 1024;
    private final JdbcClient jdbc;
    private final TransitEnvelope crypto;
    private final SignedActivation active;
    private final TransactionTemplate transaction;

    public TransitDocumentStore(JdbcClient jdbc, TransitEnvelope crypto, SignedActivation active,
            PlatformTransactionManager transactions) {
        this.jdbc = jdbc;
        this.crypto = crypto;
        this.active = active;
        this.transaction = new TransactionTemplate(transactions);
        this.transaction.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
    }

    public record Binding(String documentId, String writer) {}
    public static final class Conflict extends RuntimeException {}

    public Optional<Binding> binding(String rit) {
        return jdbc.sql("SELECT doc_id, escritor FROM crypto_owner.crypto_caso WHERE rit=:rit")
                .param("rit", rit).query((row, index) -> new Binding(row.getString(1), row.getString(2))).optional();
    }

    private record Row(TransitPayload payload, String request) {}

    static TransitPayload payload(ResultSet row) throws SQLException {
        var blob = row.getBlob("contenido");
        try {
            long length = blob.length();
            if (length < 17 || length > MAX_BYTES + 16L) {
                throw new IllegalStateException("Longitud de documento inválida.");
            }
            return new TransitPayload(row.getInt("formato"), row.getString("alias_kek"),
                    row.getInt("version_kek"), row.getString("dek_envuelta"), row.getBytes("nonce"),
                    blob.getBytes(1, (int) length));
        } finally {
            blob.free();
        }
    }

    private Optional<Row> row(String documentId, int version) {
        return jdbc.sql("""
                SELECT formato,alias_kek,version_kek,dek_envuelta,nonce,contenido,solicitud
                FROM crypto_owner.crypto_documento WHERE doc_id=:id AND version_contenido=:v
                """).param("id", documentId).param("v", version)
                .query((rs, index) -> new Row(payload(rs), rs.getString("solicitud"))).optional();
    }

    public Optional<byte[]> read(String documentId, int version) {
        var event = TransitOperationEvent.start(TransitOperationEvent.Operation.READ);
        try {
            var plain = row(documentId, version).map(stored -> crypto.decrypt(documentId, version, stored.payload()));
            event.result(plain.isPresent() ? TransitOperationEvent.Result.CONFIRMED : TransitOperationEvent.Result.NOT_FOUND);
            return plain;
        } finally {
            event.commit();
        }
    }

    public boolean write(String id, int version, UUID request, UUID decision, byte[] plain) {
        var event = TransitOperationEvent.start(TransitOperationEvent.Operation.WRITE);
        try {
            boolean created = persist(id, version, request, decision, plain, event);
            event.result(created ? TransitOperationEvent.Result.CONFIRMED : TransitOperationEvent.Result.ALREADY_APPLIED);
            return created;
        } catch (OracleActivationFence.Unavailable failure) {
            event.result(TransitOperationEvent.Result.ACTIVATION_DENIED);
            throw failure;
        } catch (Conflict conflict) {
            event.result(TransitOperationEvent.Result.CONFLICT);
            throw conflict;
        } finally {
            event.commit();
        }
    }

    private boolean persist(String id, int version, UUID request, UUID decision, byte[] plain, TransitOperationEvent event) {
        if (plain.length == 0 || plain.length > MAX_BYTES || version < 1) {
            throw new IllegalArgumentException("Versión o tamaño inválido.");
        }
        var existing = row(id, version);
        if (existing.isPresent()) {
            return retry(id, version, request, plain, existing.get());
        }
        var approval = active.approval();
        event.approvedVersion = approval.version();
        requirePin(approval);
        var encrypted = crypto.encrypt(id, version, plain);
        OracleActivationFence.requireSame(approval, active.approval(), encrypted.kekVersion());
        try {
            transaction.executeWithoutResult(status -> {
                jdbc.sql("""
                    INSERT INTO crypto_owner.crypto_documento
                    (doc_id,version_contenido,formato,alias_kek,version_kek,dek_envuelta,nonce,contenido,solicitud,decision_id)
                    VALUES (:id,:v,:format,:alias,:keyVersion,:wrapped,:nonce,:body,:request,:decision)
                    """).param("id", id).param("v", version).param("format", encrypted.format())
                    .param("alias", encrypted.alias()).param("keyVersion", encrypted.kekVersion())
                    .param("wrapped", encrypted.wrappedDek()).param("nonce", encrypted.nonce())
                    .param("body", new SqlBinaryValue(encrypted.ciphertext()), Types.BLOB)
                    .param("request", request.toString()).param("decision", decision.toString()).update();
                // The database trigger holds the shared activation row until commit or rollback.
                OracleActivationFence.requireSame(approval, active.approval(), encrypted.kekVersion());
                requirePin(approval);
            });
        } catch (DuplicateKeyException concurrent) {
            return retry(id, version, request, plain, row(id, version).orElseThrow(Conflict::new));
        }
        return true;
    }

    private void requirePin(SignedActivation.Approval approval) {
        jdbc.sql(OracleActivationFence.READ).query((row, index) -> OracleActivationFence.read(row))
                .single().require(approval);
    }

    private boolean retry(String id, int version, UUID request, byte[] plain, Row prior) {
        if (!request.toString().equals(prior.request())) {
            throw new Conflict();
        }
        byte[] previous = crypto.decrypt(id, version, prior.payload());
        try {
            if (!MessageDigest.isEqual(previous, plain)) {
                throw new Conflict();
            }
            return false;
        } finally {
            Arrays.fill(previous, (byte) 0);
        }
    }
}
