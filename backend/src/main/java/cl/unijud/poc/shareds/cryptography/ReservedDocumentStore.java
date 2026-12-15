package cl.unijud.poc.shareds.cryptography;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import cl.unijud.poc.shareds.cryptography.EnvelopeCrypto.Envelope;

@Repository
class ReservedDocumentStore {
    private static final String READ = """
            SELECT rit, version_contenido, version_aad, version_kek, nonce, dek_envuelta, ciphertext
            FROM documento_reservado
            """;
    private final JdbcClient jdbc;

    ReservedDocumentStore(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    Optional<Document> latest(String rit) {
        return jdbc.sql(READ + "WHERE rit = :rit ORDER BY version_contenido DESC FETCH FIRST 1 ROW ONLY")
                .param("rit", rit)
                .query(ReservedDocumentStore::readDocument)
                .optional();
    }

    void insert(String rit, int contentVersion, Envelope envelope) {
        jdbc.sql("""
                        INSERT INTO documento_reservado
                            (rit, version_contenido, version_aad, version_kek, nonce, dek_envuelta, ciphertext)
                        VALUES (:rit, :contentVersion, :aadVersion, :keyVersion, :nonce, :wrappedDataKey, :ciphertext)
                        """)
                .param("rit", rit)
                .param("contentVersion", contentVersion)
                .param("aadVersion", envelope.aadVersion())
                .param("keyVersion", envelope.keyVersion())
                .param("nonce", envelope.nonce())
                .param("wrappedDataKey", envelope.wrappedDataKey())
                .param("ciphertext", envelope.ciphertext())
                .update();
    }

    List<Document> wrappedWithOtherVersions(String targetVersion) {
        return jdbc.sql(READ + "WHERE version_kek <> :targetVersion ORDER BY rit, version_contenido")
                .param("targetVersion", targetVersion)
                .query(ReservedDocumentStore::readDocument)
                .list();
    }

    boolean replaceWrapping(Document previous, Envelope updated) {
        return jdbc.sql("""
                        UPDATE documento_reservado SET version_kek = :targetVersion, dek_envuelta = :newWrappedKey
                        WHERE rit = :rit AND version_contenido = :contentVersion
                            AND version_kek = :previousVersion AND dek_envuelta = :oldWrappedKey
                        """)
                .param("rit", previous.rit())
                .param("contentVersion", previous.contentVersion())
                .param("targetVersion", updated.keyVersion())
                .param("newWrappedKey", updated.wrappedDataKey())
                .param("previousVersion", previous.envelope().keyVersion())
                .param("oldWrappedKey", previous.envelope().wrappedDataKey())
                .update() == 1;
    }

    private static Document readDocument(ResultSet row, int index) throws SQLException {
        return new Document(row.getString("rit"), row.getInt("version_contenido"),
                new Envelope(row.getInt("version_aad"), row.getString("version_kek"), row.getBytes("nonce"),
                        row.getBytes("dek_envuelta"), row.getBytes("ciphertext")));
    }

    record Document(String rit, int contentVersion, Envelope envelope) {}
}
