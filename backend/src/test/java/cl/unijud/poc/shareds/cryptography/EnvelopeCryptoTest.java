package cl.unijud.poc.shareds.cryptography;

import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.UUID;

import javax.crypto.AEADBadTagException;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;
import org.springframework.mock.env.MockEnvironment;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class EnvelopeCryptoTest {
    private static final String RIT = "C-310-2026";
    private final String originalKey = key();
    private final MockEnvironment environment = new MockEnvironment().withProperty("POC_KEK_V1", originalKey);
    private final EnvelopeCrypto crypto = new EnvelopeCrypto(new EnvironmentKeyProvider(environment));

    @Test
    void authenticatesPlaintextAndUsesDistinctDataKeysForSuccessiveContentVersions() throws Exception {
        byte[] payload = syntheticPayload();
        var first = crypto.encrypt(RIT, 1, payload);
        var second = crypto.encrypt(RIT, 2, payload);

        assertThat(first.ciphertext().length).isEqualTo(payload.length + 16);
        assertThat(first.nonce().length).isEqualTo(12);
        assertThat(first.wrappedDataKey().length).isEqualTo(40);
        assertThat(java.util.Arrays.equals(first.wrappedDataKey(), second.wrappedDataKey())).isFalse();
        assertThat(java.util.Arrays.equals(crypto.decrypt(RIT, 1, first), payload)).isTrue();
        assertThat(java.util.Arrays.equals(crypto.decrypt(RIT, 2, second), payload)).isTrue();
    }

    @Test
    void rejectsAlteredCiphertextTagAndDifferentResourceOrVersion() throws Exception {
        var original = crypto.encrypt(RIT, 1, syntheticPayload());
        byte[] damagedCiphertext = original.ciphertext().clone();
        damagedCiphertext[0] ^= 1;
        byte[] damagedTag = original.ciphertext().clone();
        damagedTag[damagedTag.length - 1] ^= 1;

        for (var damaged : new byte[][] {damagedCiphertext, damagedTag}) {
            var altered = new EnvelopeCrypto.Envelope(original.aadVersion(), original.keyVersion(), original.nonce(),
                    original.wrappedDataKey(), damaged);
            assertThatThrownBy(() -> crypto.decrypt(RIT, 1, altered)).isInstanceOf(AEADBadTagException.class);
        }
        assertThatThrownBy(() -> crypto.decrypt("O-410-2026", 1, original)).isInstanceOf(AEADBadTagException.class);
        assertThatThrownBy(() -> crypto.decrypt(RIT, 2, original)).isInstanceOf(AEADBadTagException.class);
    }

    @Test
    void rewrapPreservesCiphertextAndUsesTheNewVersionAfterTheOldKeyIsRemoved() throws Exception {
        byte[] payload = syntheticPayload();
        var original = crypto.encrypt(RIT, 1, payload);
        environment.setProperty("POC_KEK_V2", key());
        var rotated = crypto.rewrap(RIT, 1, original, "V2");
        environment.setProperty("POC_KEK_V1", "");

        assertThat(rotated.keyVersion()).isEqualTo("V2");
        assertThat(java.util.Arrays.equals(rotated.ciphertext(), original.ciphertext())).isTrue();
        assertThat(java.util.Arrays.equals(rotated.nonce(), original.nonce())).isTrue();
        assertThat(java.util.Arrays.equals(rotated.wrappedDataKey(), original.wrappedDataKey())).isFalse();
        assertThat(java.util.Arrays.equals(crypto.decrypt(RIT, 1, rotated), payload)).isTrue();
        assertThatThrownBy(() -> crypto.decrypt(RIT, 1, original)).isInstanceOf(GeneralSecurityException.class);
    }

    @Test
    void rewrapRejectsReusingTheSameKekUnderANewVersion() throws Exception {
        var original = crypto.encrypt(RIT, 1, syntheticPayload());
        environment.setProperty("POC_KEK_V2", originalKey);

        assertThatThrownBy(() -> crypto.rewrap(RIT, 1, original, "V2"))
                .isInstanceOf(GeneralSecurityException.class)
                .hasMessage("La nueva versión debe usar material de clave distinto.");
    }

    @Test
    void automaticTemporaryKekIsRejectedBeforeWritingEnvelopesToAPersistentDatabase(@TempDir Path directory) {
        var dataSource = new DriverManagerDataSource("jdbc:h2:file:" + directory.resolve("fixtures"), "sa", "");
        var store = new ReservedDocumentStore(JdbcClient.create(dataSource));
        var maintenance = new ReservedDocumentMaintenance(new EnvironmentKeyProvider(environment), crypto,
                store, dataSource, true, false, true);

        assertThatThrownBy(() -> maintenance.run(null))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("Una KEK temporal exige una base judicial en memoria.");
    }

    @Test
    void rotationPersistsNewWrappingAndAllowsReopeningWithOnlyTheNewKey(@TempDir Path directory) throws Exception {
        String url = "jdbc:h2:file:" + directory.resolve("rotation");
        var dataSource = new DriverManagerDataSource(url, "sa", "");
        new ResourceDatabasePopulator(new ClassPathResource("db/migration/V2__acceso_restringido_sintetico.sql"),
                new ClassPathResource("db/migration/V3__documentos_reservados_cifrados.sql")).execute(dataSource);
        var store = new ReservedDocumentStore(JdbcClient.create(dataSource));
        var provider = new EnvironmentKeyProvider(environment);
        new ReservedDocumentMaintenance(provider, crypto, store, dataSource, true, false, false).run(null);
        var before = store.latest(RIT).orElseThrow();

        environment.setProperty("POC_KEK_V2", key());
        environment.setProperty("POC_ACTIVE_KEK_VERSION", "V2");
        new ReservedDocumentMaintenance(provider, crypto, store, dataSource, false, true, false).run(null);
        environment.setProperty("POC_KEK_V1", "");

        var reopened = new ReservedDocumentStore(JdbcClient.create(new DriverManagerDataSource(url, "sa", "")));
        for (String rit : new String[] {RIT, "O-410-2026"}) {
            var rotated = reopened.latest(rit).orElseThrow();
            assertThat(rotated.envelope().keyVersion()).isEqualTo("V2");
            assertThat(crypto.decrypt(rit, rotated.contentVersion(), rotated.envelope()).length).isPositive();
        }
        assertThat(java.util.Arrays.equals(before.envelope().ciphertext(), reopened.latest(RIT).orElseThrow()
                .envelope().ciphertext())).isTrue();
    }

    private static byte[] syntheticPayload() {
        return UUID.randomUUID().toString().getBytes(StandardCharsets.UTF_8);
    }

    private static String key() {
        byte[] bytes = new byte[32];
        new SecureRandom().nextBytes(bytes);
        return Base64.getEncoder().encodeToString(bytes);
    }
}
