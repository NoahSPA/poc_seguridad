package cl.unijud.poc.shareds.cryptography.transit;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.OffsetDateTime;

/** Utilidades de lectura y comparación de la activación vigente dentro de Oracle. */
final class OracleActivationFence {
    static final class Unavailable extends IllegalStateException {
        /**
         * Propósito: traducir un fence de activación no vigente a un error uniforme.
         * Detalle: construye un estado ilegal con un mensaje genérico de activación Oracle no vigente.
         * Observación: no incluye secuencia, digest, versión ni causa de la discrepancia.
         */
        Unavailable() {
            super("Activación de Oracle no vigente.");
        }
    }

    static final String READ = """
            SELECT estado,secuencia,manifiesto_sha256,version_kek,expira
            FROM crypto_owner.crypto_activacion WHERE id=1
            """;

    /** Snapshot de activación usado para impedir mezclar versiones o manifiestos durante una transacción. */
    record Pin(String state, long sequence, String digest, int version, Instant expiresAt) {
        /**
         * Propósito: rechazar una fila Oracle que no coincida íntegramente con la aprobación firmada.
         * Detalle: exige estado ACTIVE, misma secuencia, versión, digest y expiración, y que la vigencia no haya vencido.
         * Observación: cualquier discrepancia o expiración lanza indisponibilidad y detiene la transacción.
         */
        void require(SignedActivation.Approval approval) {
            if (!"ACTIVE".equals(state) || sequence != approval.sequence() || version != approval.version()
                    || !approval.digest().equals(digest) || !approval.expiresAt().equals(expiresAt)
                    || !expiresAt.isAfter(Instant.now())) {
                throw new Unavailable();
            }
        }
    }

    /**
     * Propósito: impedir instancias de esta utilidad de activación.
     * Detalle: el constructor privado no recibe dependencias ni guarda estado.
     * Observación: todas las operaciones son estáticas y no abren conexión por sí solas.
     */
    private OracleActivationFence() {}

    /**
     * Propósito: convertir la fila de activación en un pin tipado para la comparación transaccional.
     * Detalle: lee estado, secuencia, digest y versión, y traduce la expiración de Oracle a Instant o nulo.
     * Observación: una expiración nula no se corrige aquí; require la rechazará al comparar.
     */
    static Pin read(ResultSet row) throws SQLException {
        var expiry = row.getObject("expira", OffsetDateTime.class);
        return new Pin(row.getString("estado"), row.getLong("secuencia"), row.getString("manifiesto_sha256"),
                row.getInt("version_kek"), expiry == null ? null : expiry.toInstant());
    }

    /**
     * Propósito: impedir que un rewrap o una escritura mezclen versiones o manifiestos distintos.
     * Detalle: exige que la versión coincida con la aprobación esperada y que el digest actual sea el mismo.
     * Observación: no relee Oracle; solo compara las aprobaciones ya observadas y cierra si divergen.
     */
    static void requireSame(SignedActivation.Approval expected, SignedActivation.Approval current, int version) {
        if (version != expected.version() || !expected.digest().equals(current.digest())) {
            throw new Unavailable();
        }
    }
}
