package cl.unijud.poc.shareds.cryptography;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Arrays;

import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;

import org.springframework.stereotype.Service;

@Service
final class EnvelopeCrypto {
    private static final String CONTENT_ALGORITHM = "AES/GCM/NoPadding";
    private static final int AAD_VERSION = 1;
    private static final int NONCE_BYTES = 12;
    private static final int TAG_BITS = 128;
    private static final int WRAPPED_KEY_BYTES = 40;
    private static final int MAX_PLAINTEXT_BYTES = 1024 * 1024;

    private final KeyProvider keys;
    private final SecureRandom random = new SecureRandom();

    EnvelopeCrypto(KeyProvider keys) {
        this.keys = keys;
    }

    Envelope encrypt(String rit, int contentVersion, byte[] plaintext) throws GeneralSecurityException {
        if (plaintext.length > MAX_PLAINTEXT_BYTES) {
            throw new GeneralSecurityException("Tamaño de documento fuera del límite de la PoC.");
        }
        var generator = KeyGenerator.getInstance("AES");
        generator.init(256, random);
        SecretKey dataKey = generator.generateKey();
        byte[] nonce = new byte[NONCE_BYTES];
        random.nextBytes(nonce);

        Cipher cipher = contentCipher(Cipher.ENCRYPT_MODE, dataKey, nonce, rit, contentVersion);
        String keyVersion = keys.activeVersion();
        return new Envelope(AAD_VERSION, keyVersion, nonce, keys.wrap(keyVersion, dataKey), cipher.doFinal(plaintext));
    }

    byte[] decrypt(String rit, int contentVersion, Envelope envelope) throws GeneralSecurityException {
        SecretKey dataKey = unwrap(envelope);
        return decrypt(rit, contentVersion, envelope, dataKey);
    }

    Envelope rewrap(String rit, int contentVersion, Envelope envelope, String targetVersion)
            throws GeneralSecurityException {
        SecretKey dataKey = unwrap(envelope);
        byte[] plaintext = decrypt(rit, contentVersion, envelope, dataKey);
        try {
            byte[] wrappedDataKey = keys.wrap(targetVersion, dataKey);
            if (MessageDigest.isEqual(envelope.wrappedDataKey(), wrappedDataKey)) {
                throw new GeneralSecurityException("La nueva versión debe usar material de clave distinto.");
            }
            return new Envelope(envelope.aadVersion(), targetVersion, envelope.nonce(),
                    wrappedDataKey, envelope.ciphertext());
        } finally {
            Arrays.fill(plaintext, (byte) 0);
        }
    }

    private SecretKey unwrap(Envelope envelope) throws GeneralSecurityException {
        if (envelope.aadVersion() != AAD_VERSION || envelope.nonce().length != NONCE_BYTES
                || envelope.wrappedDataKey().length != WRAPPED_KEY_BYTES
                || envelope.ciphertext().length < TAG_BITS / 8
                || envelope.ciphertext().length > MAX_PLAINTEXT_BYTES + TAG_BITS / 8) {
            throw new GeneralSecurityException("Formato de sobre no válido.");
        }
        return keys.unwrap(envelope.keyVersion(), envelope.wrappedDataKey());
    }

    private static byte[] decrypt(String rit, int contentVersion, Envelope envelope, SecretKey dataKey)
            throws GeneralSecurityException {
        Cipher cipher = contentCipher(Cipher.DECRYPT_MODE, dataKey, envelope.nonce(), rit, contentVersion);
        return cipher.doFinal(envelope.ciphertext());
    }

    private static Cipher contentCipher(int mode, SecretKey key, byte[] nonce, String rit, int contentVersion)
            throws GeneralSecurityException {
        Cipher cipher = Cipher.getInstance(CONTENT_ALGORITHM);
        cipher.init(mode, key, new GCMParameterSpec(TAG_BITS, nonce));
        cipher.updateAAD(("unijud:documento-reservado:1\n" + rit + "\n" + contentVersion)
                .getBytes(StandardCharsets.UTF_8));
        return cipher;
    }

    record Envelope(int aadVersion, String keyVersion, byte[] nonce, byte[] wrappedDataKey, byte[] ciphertext) {}
}
