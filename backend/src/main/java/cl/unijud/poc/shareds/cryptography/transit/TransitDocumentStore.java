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

    /**
     * Propósito: conectar el almacén de documentos Transit con JDBC, cifrado, activación y transacciones.
     * Detalle: conserva las dependencias y crea una plantilla transaccional con propagación nueva e independiente.
     * Observación: no abre conexiones ni cifra en la construcción; cada escritura usa su propia transacción.
     */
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

    /**
     * Propósito: resolver el documento y el escritor asociados a un RIT sintético.
     * Detalle: consulta el caso por RIT y devuelve el vínculo si existe una fila.
     * Observación: no descifra contenido; la ausencia se expresa como Optional vacío.
     */
    public Optional<Binding> binding(String rit) {
        return jdbc.sql("SELECT doc_id, escritor FROM crypto_owner.crypto_caso WHERE rit=:rit")
                .param("rit", rit).query((row, index) -> new Binding(row.getString(1), row.getString(2))).optional();
    }

    private record Row(TransitPayload payload, String request) {}

    /**
     * Propósito: reconstruir un sobre Transit desde la fila persistida sin aceptar longitudes fuera de límite.
     * Detalle: lee el BLOB, exige un tamaño entre 17 bytes y el máximo más el tag, arma el payload y libera el BLOB.
     * Observación: una longitud inválida falla cerrado; el BLOB se libera aunque la reconstrucción falle.
     */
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

    /**
     * Propósito: cargar el sobre y el identificador de solicitud de una versión de documento.
     * Detalle: consulta por identificador y versión y mapea la fila a payload más solicitud.
     * Observación: no descifra; la ausencia se devuelve como Optional vacío.
     */
    private Optional<Row> row(String documentId, int version) {
        return jdbc.sql("""
                SELECT formato,alias_kek,version_kek,dek_envuelta,nonce,contenido,solicitud
                FROM crypto_owner.crypto_documento WHERE doc_id=:id AND version_contenido=:v
                """).param("id", documentId).param("v", version)
                .query((rs, index) -> new Row(payload(rs), rs.getString("solicitud"))).optional();
    }

    /**
     * Propósito: recuperar el texto claro de un documento Transit ya autorizado para lectura.
     * Detalle: inicia el evento JFR, busca la fila, descifra si existe y marca confirmado o no encontrado.
     * Observación: el evento se confirma siempre; un fallo de autenticación se propaga sin devolver bytes parciales.
     */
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

    /**
     * Propósito: persistir un documento cifrado y registrar el resultado de la escritura.
     * Detalle: inicia el evento JFR, delega la persistencia y marca confirmado, ya aplicado, denegación de activación o conflicto.
     * Observación: el evento se confirma siempre; denegación y conflicto se relanzan después de registrarlos.
     */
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

    /**
     * Propósito: cifrar y guardar una versión nueva solo si la activación sigue vigente, o reintentar si ya existe.
     * Detalle: valida tamaño y versión, reintenta si hay fila, exige aprobación y pin, cifra, revalida y inserta en transacción nueva.
     * Observación: un choque de clave única reintenta contra la fila concurrente; el texto claro no se persiste.
     */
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

    /**
     * Propósito: exigir que la activación Oracle coincida con la aprobación usada para cifrar.
     * Detalle: lee el pin de activación y delega la comparación de estado, secuencia, digest, versión y expiración.
     * Observación: una fila ausente o un pin distinto aborta la escritura sin confirmar el documento.
     */
    private void requirePin(SignedActivation.Approval approval) {
        jdbc.sql(OracleActivationFence.READ).query((row, index) -> OracleActivationFence.read(row))
                .single().require(approval);
    }

    /**
     * Propósito: tratar un reintento idempotente solo si la solicitud y el contenido coinciden.
     * Detalle: exige el mismo identificador de solicitud, descifra el sobre previo, compara en tiempo constante y limpia el texto previo.
     * Observación: una solicitud distinta o un contenido distinto se traduce en conflicto; el texto previo se borra siempre.
     */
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
