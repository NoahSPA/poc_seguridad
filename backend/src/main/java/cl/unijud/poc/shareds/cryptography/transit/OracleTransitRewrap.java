package cl.unijud.poc.shareds.cryptography.transit;

import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.util.ArrayList;
import java.util.UUID;

/** Ejecutable de mantenimiento. Un registro por transacción. */
public final class OracleTransitRewrap {
    /**
     * Propósito: impedir instancias de este ejecutable de mantenimiento.
     * Detalle: el constructor privado no recibe dependencias ni guarda estado.
     * Observación: el trabajo ocurre solo en main, con la identidad de rewrap.
     */
    private OracleTransitRewrap() {}

    /**
     * Propósito: reenvolver una DEK o un lote acotado usando identidad y configuración de mantenimiento.
     * Detalle: exige dos argumentos, construye el cliente Transit y el registro firmado, abre Oracle con la cuenta de rewrap y ejecuta lote o documento único.
     * Observación: cualquier fallo imprime un mensaje genérico y termina con código 1; no revela URL, token ni contraseña.
     */
    public static void main(String[] args) {
        try {
            if (args.length != 2) throw new IllegalArgumentException();
            var transit = new OpenBaoTransit(URI.create(required("BAO_ADDR")), path("BAO_CA_FILE"), path("BAO_TOKEN_FILE"));
            var expected = new SignedActivation.Expected(required("CRYPTO_ENVIRONMENT"), required("ACTIVATION_MANAGER_ID"),
                    required("ACTIVATION_CLUSTER_ID"), required("ACTIVATION_SIGNER_ID"), required("ACTIVATION_SEAL_GENERATION"),
                    required("ACTIVATION_SNAPSHOT_ID"), required("ACTIVATION_SNAPSHOT_SHA256"));
            var registry = new SignedActivation(path("ACTIVATION_MANIFEST"), path("ACTIVATION_PUBLIC_KEY_DER"),
                    expected, transit::clusterId);
            String url = required("CRYPTO_ORACLE_URL");
            if (!url.startsWith("jdbc:oracle:thin:@")) throw new IllegalArgumentException();
            try (var connection = DriverManager.getConnection(url, "CRYPTO_REWRAP",
                    Files.readString(path("CRYPTO_REWRAP_PASSWORD_FILE")).strip())) {
                var keys = new TransitRewrap(transit, registry);
                if ("--batch".equals(args[0])) {
                    batch(connection, keys, registry, Integer.parseInt(args[1]));
                } else {
                    var approved = registry.observedApproval();
                    boolean changed = rewrap(connection, keys, registry, approved, UUID.fromString(args[0]),
                            Integer.parseInt(args[1]));
                    System.out.println(changed ? "Envoltura actualizada." : "Versión ya activa.");
                }
            }
        } catch (Exception failure) {
            System.err.println("Rewrap no confirmado. Verificar versión aprobada, identidad y revisión.");
            System.exit(1);
        }
    }

    private record Document(UUID id, int version) {}

    /**
     * Propósito: reenvolver un lote acotado de documentos cuya KEK quedó atrás de la aprobación.
     * Detalle: exige un límite entre 1 y 1000, lee la aprobación observada, selecciona filas antiguas y procesa cada documento con fence.
     * Observación: un límite fuera de rango aborta el lote; cada documento se confirma en su propia transacción.
     */
    private static void batch(Connection db, TransitRewrap keys, SignedActivation registry, int limit) throws Exception {
        if (limit < 1 || limit > 1000) throw new IllegalArgumentException();
        var approval = registry.observedApproval();
        var documents = new ArrayList<Document>();
        try (var select = db.prepareStatement("""
                SELECT doc_id,version_contenido FROM crypto_owner.crypto_rewrap_metadata
                WHERE version_kek < ? ORDER BY doc_id,version_contenido FETCH FIRST ? ROWS ONLY
                """)) {
            select.setInt(1, approval.version());
            select.setInt(2, limit);
            try (var rows = select.executeQuery()) {
                while (rows.next()) documents.add(new Document(UUID.fromString(rows.getString(1)), rows.getInt(2)));
            }
        }
        for (var document : documents) {
            rewrap(db, keys, registry, approval, document.id(), document.version());
        }
        System.out.println("Filas procesadas: " + documents.size());
    }

    /**
     * Propósito: registrar el resultado de un rewrap unitario y distinguir idempotencia de denegación.
     * Detalle: inicia el evento JFR, aplica la actualización y marca confirmado o ya aplicado; si el fence niega, registra denegación y relanza.
     * Observación: el evento se confirma siempre; el resultado por defecto permanece en fallo si no se asigna otro.
     */
    private static boolean rewrap(Connection db, TransitRewrap keys, SignedActivation registry,
            SignedActivation.Approval approval, UUID id, int version) throws Exception {
        var event = TransitOperationEvent.start(TransitOperationEvent.Operation.REWRAP);
        event.approvedVersion = approval.version();
        try {
            boolean changed = updateWrapper(db, keys, registry, approval, id, version);
            event.result(changed ? TransitOperationEvent.Result.CONFIRMED : TransitOperationEvent.Result.ALREADY_APPLIED);
            return changed;
        } catch (OracleActivationFence.Unavailable failure) {
            event.result(TransitOperationEvent.Result.ACTIVATION_DENIED);
            throw failure;
        } finally {
            event.commit();
        }
    }

    /**
     * Propósito: sustituir la envoltura de una DEK solo si la revisión y la activación siguen vigentes.
     * Detalle: valida la versión de contenido, lee metadatos, pide el rewrap, revalida la aprobación y actualiza con control optimista de revisión.
     * Observación: si la versión ya es la aprobada no escribe; ante cualquier fallo hace rollback y, si el rollback falla, deja autocommit apagado.
     */
    private static boolean updateWrapper(Connection db, TransitRewrap keys, SignedActivation registry,
            SignedActivation.Approval approval, UUID id, int version) throws Exception {
        if (version < 1) throw new IllegalArgumentException();
        requirePin(db, approval);
        long revision;
        int priorVersion;
        String priorWrapper;
        try (var select = db.prepareStatement("""
                SELECT version_kek,dek_envuelta,revision FROM crypto_owner.crypto_rewrap_metadata
                WHERE doc_id=? AND version_contenido=?
                """)) {
            select.setString(1, id.toString());
            select.setInt(2, version);
            try (var row = select.executeQuery()) {
                if (!row.next()) throw new IllegalArgumentException();
                priorVersion = row.getInt("version_kek");
                priorWrapper = row.getString("dek_envuelta");
                revision = row.getLong("revision");
            }
        }
        String next = keys.rewrapWrapper(priorWrapper, priorVersion, approval.version());
        OracleActivationFence.requireSame(approval, registry.approval(), approval.version());
        if (priorVersion == approval.version()) return false;
        db.setAutoCommit(false);
        try {
            try (var update = db.prepareStatement("""
                    UPDATE crypto_owner.crypto_rewrap_metadata SET dek_envuelta=?,version_kek=?,revision=revision+1
                    WHERE doc_id=? AND version_contenido=? AND revision=? AND version_kek=?
                    """)) {
                update.setString(1, next);
                update.setInt(2, approval.version());
                update.setString(3, id.toString());
                update.setInt(4, version);
                update.setLong(5, revision);
                update.setInt(6, priorVersion);
                if (update.executeUpdate() != 1) throw new IllegalStateException();
            }
            OracleActivationFence.requireSame(approval, registry.approval(), approval.version());
            requirePin(db, approval);
            db.commit();
        } catch (Exception | Error failure) {
            // If rollback fails, leave autocommit off. The caller closes the connection.
            try {
                db.rollback();
            } catch (Exception rollbackFailure) {
                failure.addSuppressed(rollbackFailure);
            }
            throw failure;
        }
        db.setAutoCommit(true);
        return true;
    }

    /**
     * Propósito: exigir que la activación Oracle coincida con la aprobación firmada dentro de la misma conexión.
     * Detalle: lee la fila de activación y delega la comparación de estado, secuencia, digest, versión y expiración.
     * Observación: una fila ausente o un pin distinto cierra la operación sin actualizar envolturas.
     */
    private static void requirePin(Connection db, SignedActivation.Approval approval) throws Exception {
        try (var select = db.prepareStatement(OracleActivationFence.READ); var row = select.executeQuery()) {
            if (!row.next()) throw new IllegalStateException("Activación de Oracle ausente.");
            OracleActivationFence.read(row).require(approval);
        }
    }

    /**
     * Propósito: obtener una variable de entorno obligatoria sin filtrar su contenido.
     * Detalle: lee el nombre indicado y exige un valor no vacío ni en blanco.
     * Observación: la ausencia o el vacío se convierten en argumento inválido sin incluir el valor en el error.
     */
    private static String required(String name) {
        String value = System.getenv(name);
        if (value == null || value.isBlank()) throw new IllegalArgumentException();
        return value;
    }

    /**
     * Propósito: resolver una ruta de archivo a partir de una variable de entorno obligatoria.
     * Detalle: exige la variable y construye la ruta con el valor obtenido.
     * Observación: no comprueba existencia ni permisos; el fallo aparece al abrir el archivo.
     */
    private static Path path(String name) {
        return Path.of(required(name));
    }
}
