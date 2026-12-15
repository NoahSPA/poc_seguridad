package cl.unijud.poc.shareds.cryptography.transit;

import java.security.SecureRandom;
import java.util.Arrays;
import java.util.Base64;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import javax.crypto.Cipher;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.*;

class TransitEnvelopeTest {
    private final FakeKeys keys = new FakeKeys();
    private final AtomicInteger active = new AtomicInteger(1);
    private final TransitEnvelope envelope = new TransitEnvelope(keys, active::get);
    private final byte[] fixture = {7, 12, 23};

    @Test void E01_roundTripAndAes256GcmKnownAnswer() {
        var payload = envelope.encrypt("doc", 1, fixture);
        assertThat(envelope.decrypt("doc", 1, payload)).isEqualTo(fixture);
        byte[] encrypted = TransitEnvelope.crypt(Cipher.ENCRYPT_MODE, new byte[32], new byte[12], new byte[0], new byte[16]);
        assertThat(HexFormat.of().formatHex(encrypted)).isEqualTo("cea7403d4d606b6e074ec5d3baf39d18d0d1c8a799996bf0265b98b5d48ab919");
    }

    @Test void E02_newKeyAndNoncePerWrite() {
        var a = envelope.encrypt("doc", 1, fixture);
        var b = envelope.encrypt("doc", 1, fixture);
        assertThat(a.nonce()).isNotEqualTo(b.nonce());
        assertThat(a.ciphertext()).isNotEqualTo(b.ciphertext());
        assertThat(keys.keys.get(a.wrappedDek())).isNotEqualTo(keys.keys.get(b.wrappedDek()));
    }

    @Test void E03_tamperedBodyTagNonceOrContextRejects() {
        var a = envelope.encrypt("doc", 1, fixture);
        for (int index : new int[]{0, a.ciphertext().length - 1}) {
            byte[] corrupt = a.ciphertext();
            corrupt[index] ^= 1;
            var changed = new TransitPayload(1, a.alias(), 1, a.wrappedDek(), a.nonce(), corrupt);
            assertThatIllegalStateException().isThrownBy(() -> envelope.decrypt("doc", 1, changed));
        }
        byte[] nonce = a.nonce();
        nonce[0] ^= 1;
        var changed = new TransitPayload(1, a.alias(), 1, a.wrappedDek(), nonce, a.ciphertext());
        assertThatIllegalStateException().isThrownBy(() -> envelope.decrypt("doc", 1, changed));
        assertThatIllegalStateException().isThrownBy(() -> envelope.decrypt("other", 1, a));
        assertThatIllegalStateException().isThrownBy(() -> envelope.decrypt("doc", 2, a));
    }

    @Test void E04_rejectUnknownFormatAndOversizeBeforeCallingTransit() {
        assertThatIllegalArgumentException().isThrownBy(() -> envelope.encrypt("doc", 1, new byte[TransitPayload.LIMIT + 1]));
        assertThat(keys.keys).isEmpty();
        String wrapper = "vault:v1:" + "A".repeat(80);
        assertThatIllegalArgumentException().isThrownBy(() -> new TransitPayload(2, TransitPayload.ALIAS, 1, wrapper, new byte[12], new byte[16]));
        assertThatIllegalArgumentException().isThrownBy(() -> new TransitPayload(1, TransitPayload.ALIAS, 2, wrapper, new byte[12], new byte[16]));
        assertThatIllegalArgumentException().isThrownBy(() -> new TransitPayload(1, "otro-alias", 1, wrapper, new byte[12], new byte[16]));
        assertThatIllegalArgumentException().isThrownBy(() -> new TransitPayload(1, TransitPayload.ALIAS, 1, wrapper, null, new byte[16]));
        assertThatIllegalArgumentException().isThrownBy(() -> new TransitPayload(1, TransitPayload.ALIAS, 1, wrapper, new byte[12], new byte[15]));
    }

    @Test void rejectsSubstitutionOfValidWrappedDek() {
        var original = envelope.encrypt("doc", 1, fixture);
        var unrelated = envelope.encrypt("doc", 1, fixture);
        var swapped = new TransitPayload(1, original.alias(), 1, unrelated.wrappedDek(),
                original.nonce(), original.ciphertext());
        assertThatIllegalStateException().isThrownBy(() -> envelope.decrypt("doc", 1, swapped));
    }

    @Test void versionMismatchBlocksAndRewrapPreservesHistoricalContent() {
        var historical = envelope.encrypt("doc", 1, fixture);
        keys.latest = 2;
        assertThatIllegalStateException().isThrownBy(() -> envelope.encrypt("doc", 2, fixture));
        active.set(2);
        TransitRewrap maintenance = new TransitRewrap(keys, active::get);
        var next = maintenance.rewrap(historical);
        assertThat(next.nonce()).isEqualTo(historical.nonce());
        assertThat(next.ciphertext()).isEqualTo(historical.ciphertext());
        assertThat(envelope.decrypt("doc", 1, historical)).isEqualTo(fixture);
        assertThat(envelope.decrypt("doc", 1, next)).isEqualTo(fixture);
        assertThat(maintenance.rewrap(next)).isSameAs(next);
    }

    private static class FakeKeys implements TransitKeys {
        int latest = 1;
        final Map<String, byte[]> keys = new HashMap<>();
        final SecureRandom random = new SecureRandom();
        public int latest() { return latest; }
        public DataKey generate(int approvedVersion) {
            assertThat(approvedVersion).isEqualTo(latest);
            byte[] key = new byte[32];
            random.nextBytes(key);
            String wrapped = remember(key, latest);
            return new DataKey(key, wrapped);
        }
        public byte[] unwrap(String wrapped) { return keys.get(wrapped).clone(); }
        public String rewrap(String wrapped, int target) { return remember(keys.get(wrapped), target); }
        private String remember(byte[] key, int version) {
            byte[] label = new byte[60];
            random.nextBytes(label);
            String wrapped = "vault:v" + version + ":" + Base64.getEncoder().encodeToString(label);
            keys.put(wrapped, Arrays.copyOf(key, key.length));
            return wrapped;
        }
    }
}
