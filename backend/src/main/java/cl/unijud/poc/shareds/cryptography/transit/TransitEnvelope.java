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

    /**
     * Propósito: construir el cifrador Transit con proveedor de DEK y versión activa aprobada.
     * Detalle: recibe las operaciones de claves y el registro de activación consultado por versión.
     * Observación: no permite cifrar hasta que ambas fuentes confirmen la misma versión.
     */
    TransitEnvelope(TransitKeys keys, IntSupplier active) {
        this.keys = keys;
        this.active = active;
    }

    /**
     * Propósito: impedir escrituras con una versión Transit no aprobada.
     * Detalle: compara versión solicitada, activación firmada y última versión observada del proveedor.
     * Observación: cualquier discrepancia detiene la operación antes de generar ciphertext.
     */
    public void verifyActive(int version) {
        if (version <= 0 || active.getAsInt() != version || keys.latest() != version) {
            throw new IllegalStateException("Versión de escritura no habilitada.");
        }
    }

    /**
     * Propósito: cifrar un documento con DEK generada por Transit y AAD vinculada al documento y versión.
     * Detalle: valida tamaño, versión activa y wrapper, genera nonce, ejecuta AES-GCM y limpia la DEK local.
     * Observación: vuelve a verificar activación antes de devolver el payload para cerrar carreras de rotación.
     */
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

    /**
     * Propósito: desenvolver y autenticar un payload Transit autorizado.
     * Detalle: deriva AAD, solicita la DEK al proveedor, descifra AES-GCM y limpia la DEK al finalizar.
     * Observación: una autenticación fallida se traduce en error cerrado sin bytes parciales.
     */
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

    /**
     * Propósito: ejecutar AES-GCM autenticado sobre un payload Transit.
     * Detalle: valida DEK de 256 bits, configura nonce y AAD y procesa la entrada completa.
     * Observación: oculta detalles criptográficos del error para no filtrar integridad o claves.
     */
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

    /**
     * Propósito: construir el AAD binario estable que ata un ciphertext a su objeto y versión.
     * Detalle: valida el identificador, incorpora dominio, formato y versión en un ByteBuffer determinista.
     * Observación: modificar este formato invalida intencionalmente sobres existentes.
     */
    private static byte[] context(String documentId, long contentVersion) {
        if (documentId == null || !documentId.matches("[A-Za-z0-9._:-]{1,128}") || contentVersion < 1) {
            throw new IllegalArgumentException("Contexto de documento inválido.");
        }
        byte[] id = documentId.getBytes(StandardCharsets.UTF_8);
        return ByteBuffer.allocate(20 + DOMAIN.length + id.length)
                .putInt(1).putInt(DOMAIN.length).put(DOMAIN).putInt(id.length).put(id).putLong(contentVersion).array();
    }
}
