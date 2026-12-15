package cl.unijud.poc.shareds.cryptography.transit;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.OffsetDateTime;

final class OracleActivationFence {
    static final class Unavailable extends IllegalStateException {
        Unavailable() {
            super("Activación de Oracle no vigente.");
        }
    }

    static final String READ = """
            SELECT estado,secuencia,manifiesto_sha256,version_kek,expira
            FROM crypto_owner.crypto_activacion WHERE id=1
            """;

    record Pin(String state, long sequence, String digest, int version, Instant expiresAt) {
        void require(SignedActivation.Approval approval) {
            if (!"ACTIVE".equals(state) || sequence != approval.sequence() || version != approval.version()
                    || !approval.digest().equals(digest) || !approval.expiresAt().equals(expiresAt)
                    || !expiresAt.isAfter(Instant.now())) {
                throw new Unavailable();
            }
        }
    }

    private OracleActivationFence() {}

    static Pin read(ResultSet row) throws SQLException {
        var expiry = row.getObject("expira", OffsetDateTime.class);
        return new Pin(row.getString("estado"), row.getLong("secuencia"), row.getString("manifiesto_sha256"),
                row.getInt("version_kek"), expiry == null ? null : expiry.toInstant());
    }

    static void requireSame(SignedActivation.Approval expected, SignedActivation.Approval current, int version) {
        if (version != expected.version() || !expected.digest().equals(current.digest())) {
            throw new Unavailable();
        }
    }
}
