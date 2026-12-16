package cl.unijud.poc.shareds.cryptography;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.util.Arrays;
import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;

/** Prueba de auditoría aislada: usa las clases fuente actuales y KEK efímera. */
public class EnvelopeBindingProbe {
    /** Propósito: probar la vinculación del sobre. Detalle: sustituye sobres en memoria. Observación: no usa BD ni secretos reales. */
    public static void main(String[] args) throws Exception {
        var generator = KeyGenerator.getInstance("AES"); generator.init(256);
        SecretKey master = generator.generateKey();
        KeyProvider provider = new KeyProvider() {
            public String activeVersion() { return "V1"; }
            public byte[] wrap(String version, SecretKey key) throws GeneralSecurityException {
                Cipher c = Cipher.getInstance("AES_256/KW/NoPadding"); c.init(Cipher.WRAP_MODE, master); return c.wrap(key);
            }
            public SecretKey unwrap(String version, byte[] key) throws GeneralSecurityException {
                Cipher c = Cipher.getInstance("AES_256/KW/NoPadding"); c.init(Cipher.UNWRAP_MODE, master); return (SecretKey)c.unwrap(key,"AES",Cipher.SECRET_KEY);
            }
        };
        var crypto = new ReservadoOperativo(new EnvelopeCrypto(provider));
        byte[] expected = "DOCUMENTO-A-SINTETICO".getBytes(StandardCharsets.UTF_8);
        var first = crypto.cifrar("contenido:C-1-2026", expected);
        byte[] substituted = crypto.abrir("contenido:C-1-2026", first.nonce(), first.blob(), first.versionClave());
        if (!Arrays.equals(expected, substituted)) throw new AssertionError("Unexpected roundtrip");
        System.out.println("SAME_CASE_OTHER_DOCUMENT_OR_VERSION: ACCEPTED (document identity/version absent from API)");
        try {
            crypto.abrir("contenido:C-2-2026", first.nonce(), first.blob(), first.versionClave());
            throw new AssertionError("Different context accepted");
        } catch (GeneralSecurityException expectedFailure) {
            System.out.println("DIFFERENT_CASE: REJECTED");
        }
        byte[] altered = first.blob().clone(); altered[altered.length-1] ^= 1;
        try {
            crypto.abrir("contenido:C-1-2026", first.nonce(), altered, first.versionClave());
            throw new AssertionError("Altered ciphertext accepted");
        } catch (GeneralSecurityException expectedFailure) {
            System.out.println("CIPHERTEXT_BIT_FLIP: REJECTED");
        }
    }
}
