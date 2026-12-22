package cl.unijud.poc.shareds.cryptography;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.Arrays;
import java.util.Base64;

import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;

class EnvelopeRotationTest {
    /**
     * Propósito: comprobar la reenvoltura de una DEK sin usar la KEK del PDB.
     * Detalle: cifra con dos claves efímeras, reenvuelve a la segunda y abre el sobre solo con esa versión.
     * Observación: no abre Oracle ni escribe claves. El texto claro se borra al terminar.
     */
    @Test
    void rewrapOpensWithOnlyTheNewKek() throws Exception {
        byte[] first = randomKey();
        byte[] second = randomKey();
        byte[] plaintext = "rotacion-sintetica".getBytes(StandardCharsets.UTF_8);
        try {
            var both = crypto(first, second);
            var envelope = both.encrypt("C-1-2026", 1, plaintext);
            var rotated = both.rewrap("C-1-2026", 1, envelope, "V2");
            assertThat(rotated.nonce()).containsExactly(envelope.nonce());
            assertThat(rotated.ciphertext()).containsExactly(envelope.ciphertext());
            assertThat(Arrays.equals(rotated.wrappedDataKey(), envelope.wrappedDataKey())).isFalse();
            assertThat(crypto(null, second).decrypt("C-1-2026", 1, rotated)).containsExactly(plaintext);
            assertThatThrownBy(() -> crypto(first, null).decrypt("C-1-2026", 1, rotated))
                    .isInstanceOf(GeneralSecurityException.class);
        } finally {
            Arrays.fill(plaintext, (byte) 0);
            Arrays.fill(first, (byte) 0);
            Arrays.fill(second, (byte) 0);
        }
    }

    private static EnvelopeCrypto crypto(byte[] first, byte[] second) {
        var environment = new MockEnvironment();
        if (first != null) {
            environment.setProperty("POC_KEK_V1", Base64.getEncoder().encodeToString(first));
        }
        if (second != null) {
            environment.setProperty("POC_KEK_V2", Base64.getEncoder().encodeToString(second));
        }
        return new EnvelopeCrypto(new EnvironmentKeyProvider(environment));
    }

    private static byte[] randomKey() {
        byte[] key = new byte[32];
        new SecureRandom().nextBytes(key);
        return key;
    }
}
