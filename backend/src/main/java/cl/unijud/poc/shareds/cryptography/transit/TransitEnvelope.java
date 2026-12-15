package cl.unijud.poc.shareds.cryptography.transit;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.Arrays;
import java.util.function.IntSupplier;
import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;

public final class TransitEnvelope {
    private static final byte[] DOMAIN = TransitPayload.ALIAS.getBytes(StandardCharsets.US_ASCII);
    private final TransitKeys keys;
    private final IntSupplier active;
    private final SecureRandom random = new SecureRandom();

    TransitEnvelope(TransitKeys keys, IntSupplier active) {
        this.keys = keys;
        this.active = active;
    }

    public void verifyActive(int version) {
        if (version <= 0 || active.getAsInt() != version || keys.latest() != version) {
            throw new IllegalStateException("Versión de escritura no habilitada.");
        }
    }

    public TransitPayload encrypt(String documentId, long contentVersion, byte[] plaintext) {
        byte[] aad = context(documentId, contentVersion);
        if (plaintext == null || plaintext.length > TransitPayload.LIMIT) {
            throw new IllegalArgumentException("Tamaño de documento fuera de límite.");
        }
        int version = active.getAsInt();
        verifyActive(version);
        TransitKeys.DataKey dek = keys.generate(version);
        byte[] nonce = new byte[12];
        try {
            if (!TransitPayload.validWrapper(dek.wrapped(), version)) {
                throw new IllegalStateException("Versión inesperada de Transit.");
            }
            random.nextBytes(nonce);
            byte[] ciphertext = crypt(Cipher.ENCRYPT_MODE, dek.bytes(), nonce, aad, plaintext);
            verifyActive(version);
            return new TransitPayload(1, TransitPayload.ALIAS, version, dek.wrapped(), nonce, ciphertext);
        } finally {
            Arrays.fill(dek.bytes(), (byte) 0);
        }
    }

    public byte[] decrypt(String documentId, long contentVersion, TransitPayload payload) {
        byte[] aad = context(documentId, contentVersion);
        if (payload == null) throw new IllegalArgumentException("Sobre Transit inválido.");
        byte[] dek = keys.unwrap(payload.wrappedDek());
        try {
            return crypt(Cipher.DECRYPT_MODE, dek, payload.nonce(), aad, payload.ciphertext());
        } finally {
            Arrays.fill(dek, (byte) 0);
        }
    }

    static byte[] crypt(int mode, byte[] key, byte[] iv, byte[] aad, byte[] input) {
        if (key == null || key.length != 32) throw new IllegalStateException("Longitud de DEK inválida.");
        try {
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(mode, new SecretKeySpec(key, "AES"), new GCMParameterSpec(128, iv));
            cipher.updateAAD(aad);
            return cipher.doFinal(input);
        } catch (GeneralSecurityException ex) {
            throw new IllegalStateException("No se pudo autenticar o procesar el documento.");
        }
    }

    private static byte[] context(String documentId, long contentVersion) {
        if (documentId == null || !documentId.matches("[A-Za-z0-9._:-]{1,128}") || contentVersion < 1) {
            throw new IllegalArgumentException("Contexto de documento inválido.");
        }
        byte[] id = documentId.getBytes(StandardCharsets.UTF_8);
        return ByteBuffer.allocate(20 + DOMAIN.length + id.length)
                .putInt(1).putInt(DOMAIN.length).put(DOMAIN).putInt(id.length).put(id).putLong(contentVersion).array();
    }
}
