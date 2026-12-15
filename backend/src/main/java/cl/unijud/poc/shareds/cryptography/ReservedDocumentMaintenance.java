package cl.unijud.poc.shareds.cryptography;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.sql.SQLException;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;

import javax.sql.DataSource;

import cl.unijud.poc.shareds.support.DatabaseVendor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

@Component
final class ReservedDocumentMaintenance implements ApplicationRunner {
    private final KeyProvider keys;
    private final EnvelopeCrypto crypto;
    private final ReservedDocumentStore store;
    private final DataSource dataSource;
    private final boolean seedFixtures;
    private final boolean rotateKeys;
    private final boolean ephemeralKey;

    ReservedDocumentMaintenance(KeyProvider keys, EnvelopeCrypto crypto, ReservedDocumentStore store, DataSource dataSource,
            @Value("${poc.crypto.seed-fixtures:false}") boolean seedFixtures,
            @Value("${poc.crypto.rotate-keys:false}") boolean rotateKeys,
            @Value("${poc.crypto.ephemeral-kek:false}") boolean ephemeralKey) {
        this.keys = keys;
        this.crypto = crypto;
        this.store = store;
        this.dataSource = dataSource;
        this.seedFixtures = seedFixtures;
        this.rotateKeys = rotateKeys;
        this.ephemeralKey = ephemeralKey;
    }

    @Override
    public void run(ApplicationArguments arguments) throws GeneralSecurityException, SQLException {
        if ((seedFixtures || rotateKeys) && ephemeralKey) {
            try (var connection = dataSource.getConnection()) {
                if (!DatabaseVendor.isInMemory(connection.getMetaData().getURL())) {
                    throw new IllegalStateException("Una KEK temporal exige una base judicial en memoria.");
                }
            }
        }
        if (seedFixtures) {
            for (String rit : List.of("C-310-2026", "O-410-2026")) {
                seed(rit);
            }
        }
        if (rotateKeys) {
            rotateToActiveVersion();
        }
    }

    private void seed(String rit) throws GeneralSecurityException {
        if (store.latest(rit).isPresent()) {
            return;
        }
        byte[] plaintext = ("Documento sintético UNIJUD · " + UUID.randomUUID()).getBytes(StandardCharsets.UTF_8);
        try {
            store.insert(rit, 1, crypto.encrypt(rit, 1, plaintext));
        } finally {
            Arrays.fill(plaintext, (byte) 0);
        }
    }

    void rotateToActiveVersion() throws GeneralSecurityException {
        String targetVersion = keys.activeVersion();
        for (var document : store.wrappedWithOtherVersions(targetVersion)) {
            var rotated = crypto.rewrap(document.rit(), document.contentVersion(), document.envelope(), targetVersion);
            if (!store.replaceWrapping(document, rotated)) {
                throw new IllegalStateException("El sobre cambió durante la rotación. Repite la operación con ambas versiones disponibles.");
            }
        }
    }
}
