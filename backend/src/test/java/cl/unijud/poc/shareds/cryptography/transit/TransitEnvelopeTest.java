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

    /**
     * Propósito: comprobar el viaje de ida y vuelta y un vector conocido AES-256-GCM.
     * Detalle: cifra y descifra el fixture, y compara el cifrado de un bloque nulo con el valor esperado.
     * Observación: usa claves falsas en memoria; no llama a OpenBao.
     */
    @Test void E01_roundTripAndAes256GcmKnownAnswer() {
        var payload = envelope.encrypt("doc", 1, fixture);
        assertThat(envelope.decrypt("doc", 1, payload)).isEqualTo(fixture);
        byte[] encrypted = TransitEnvelope.crypt(Cipher.ENCRYPT_MODE, new byte[32], new byte[12], new byte[0], new byte[16]);
        assertThat(HexFormat.of().formatHex(encrypted)).isEqualTo("cea7403d4d606b6e074ec5d3baf39d18d0d1c8a799996bf0265b98b5d48ab919");
    }

    /**
     * Propósito: exigir clave de datos y nonce distintos en cada escritura.
     * Detalle: cifra dos veces el mismo fixture y compara nonce, texto cifrado y clave envuelta.
     * Observación: no reutiliza el material de la escritura anterior.
     */
    @Test void E02_newKeyAndNoncePerWrite() {
        var a = envelope.encrypt("doc", 1, fixture);
        var b = envelope.encrypt("doc", 1, fixture);
        assertThat(a.nonce()).isNotEqualTo(b.nonce());
        assertThat(a.ciphertext()).isNotEqualTo(b.ciphertext());
        assertThat(keys.keys.get(a.wrappedDek())).isNotEqualTo(keys.keys.get(b.wrappedDek()));
    }

    /**
     * Propósito: rechazar un sobre con cuerpo, etiqueta, nonce o contexto alterados.
     * Detalle: modifica extremos del cifrado y el nonce, y descifra con otro documento u otra versión.
     * Observación: el fallo no devuelve texto claro parcial.
     */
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

    /**
     * Propósito: rechazar formato desconocido o tamaño excesivo antes de pedir una clave.
     * Detalle: intenta cifrar por encima del límite y construir sobres con versión, alias, nonce o etiqueta inválidos.
     * Observación: el mapa de claves falsas permanece vacío tras el rechazo por tamaño.
     */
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

    /**
     * Propósito: rechazar la sustitución de una DEK envuelta válida por otra también válida.
     * Detalle: cifra dos sobres, intercambia el envoltorio y exige fallo al descifrar.
     * Observación: no acepta un sobre híbrido aunque ambas claves existan.
     */
    @Test void rejectsSubstitutionOfValidWrappedDek() {
        var original = envelope.encrypt("doc", 1, fixture);
        var unrelated = envelope.encrypt("doc", 1, fixture);
        var swapped = new TransitPayload(1, original.alias(), 1, unrelated.wrappedDek(),
                original.nonce(), original.ciphertext());
        assertThatIllegalStateException().isThrownBy(() -> envelope.decrypt("doc", 1, swapped));
    }

    /**
     * Propósito: bloquear un desajuste de versión y conservar el contenido histórico al reenvolver.
     * Detalle: sube la versión del gestor, falla el cifrado nuevo, reenvuelve el sobre viejo y descifra ambos.
     * Observación: el reenvoltorio no cambia nonce ni texto cifrado; repetirlo devuelve el mismo sobre.
     */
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
        /**
         * Propósito: informar la versión vigente del gestor falso.
         * Detalle: devuelve el entero latest de esta instancia.
         * Observación: no consulta OpenBao ni cambia el mapa de claves.
         */
        public int latest() { return latest; }
        /**
         * Propósito: emitir una DEK de prueba ligada a la versión aprobada.
         * Detalle: exige que la versión pedida coincida con latest, genera 32 bytes y guarda el envoltorio.
         * Observación: no borra la clave del mapa; solo sirve dentro de esta prueba.
         */
        public DataKey generate(int approvedVersion) {
            assertThat(approvedVersion).isEqualTo(latest);
            byte[] key = new byte[32];
            random.nextBytes(key);
            String wrapped = remember(key, latest);
            return new DataKey(key, wrapped);
        }
        /**
         * Propósito: recuperar una copia de la DEK asociada a un envoltorio de prueba.
         * Detalle: busca el material en el mapa y devuelve un clon.
         * Observación: no borra el original del mapa.
         */
        public byte[] unwrap(String wrapped) { return keys.get(wrapped).clone(); }
        /**
         * Propósito: reenvolver una DEK de prueba hacia otra versión.
         * Detalle: recupera el material del envoltorio y lo registra de nuevo con la versión destino.
         * Observación: no llama a Transit; el envoltorio nuevo es sintético.
         */
        public String rewrap(String wrapped, int target) { return remember(keys.get(wrapped), target); }
        /**
         * Propósito: registrar una DEK bajo un envoltorio sintético versionado.
         * Detalle: genera una etiqueta aleatoria, arma el texto vault y guarda una copia de la clave.
         * Observación: el mapa retiene el material hasta el fin de la prueba.
         */
        private String remember(byte[] key, int version) {
            byte[] label = new byte[60];
            random.nextBytes(label);
            String wrapped = "vault:v" + version + ":" + Base64.getEncoder().encodeToString(label);
            keys.put(wrapped, Arrays.copyOf(key, key.length));
            return wrapped;
        }
    }
}
