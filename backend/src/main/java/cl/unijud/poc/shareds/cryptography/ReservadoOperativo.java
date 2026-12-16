package cl.unijud.poc.shareds.cryptography;

import java.security.GeneralSecurityException;
import java.util.Arrays;

import org.springframework.stereotype.Service;

@Service
public class ReservadoOperativo {
    private final EnvelopeCrypto crypto;

    /**
     * Propósito: cifrar un campo del modelo sin abrir el sobre a otros módulos.
     * Detalle: pide un sobre AES-GCM al cifrado ya existente y junta la DEK envuelta con el ciphertext.
     * Observación: el texto claro no se conserva; el llamador debe borrarlo. El contexto entra al AAD y no se guarda en claro.
     */
    public ReservadoOperativo(EnvelopeCrypto crypto) {
        this.crypto = crypto;
    }

    /**
     * Propósito: proteger un campo antes de escribirlo en la causa o el documento.
     * Detalle: cifra con el contexto indicado y devuelve el nonce y el blob empaquetado.
     * Observación: un fallo de la KEK sale como excepción y el llamador responde vacío, sin texto claro.
     */
    public Campo cifrar(String contexto, byte[] claro) throws GeneralSecurityException {
        EnvelopeCrypto.Envelope sobre = crypto.encrypt(contexto, 1, claro);
        byte[] blob = new byte[sobre.wrappedDataKey().length + sobre.ciphertext().length];
        System.arraycopy(sobre.wrappedDataKey(), 0, blob, 0, sobre.wrappedDataKey().length);
        System.arraycopy(sobre.ciphertext(), 0, blob, sobre.wrappedDataKey().length, sobre.ciphertext().length);
        int version = Integer.parseInt(sobre.keyVersion().substring(1));
        return new Campo(sobre.nonce(), blob, version);
    }

    /**
     * Propósito: recuperar un campo solo después de que la autorización ya permitió la lectura.
     * Detalle: separa la DEK envuelta del ciphertext y pide el descifrado con el mismo contexto.
     * Observación: un blob corto o una versión desconocida falla cerrado y no devuelve un arreglo vacío como si fuera válido.
     */
    public byte[] abrir(String contexto, byte[] nonce, byte[] blob, int versionClave) throws GeneralSecurityException {
        if (nonce == null || blob == null || blob.length <= 40) {
            throw new GeneralSecurityException("El campo reservado no tiene sobre.");
        }
        byte[] wrapped = Arrays.copyOfRange(blob, 0, 40);
        byte[] ciphertext = Arrays.copyOfRange(blob, 40, blob.length);
        var sobre = new EnvelopeCrypto.Envelope(1, "V" + versionClave, nonce, wrapped, ciphertext);
        return crypto.decrypt(contexto, 1, sobre);
    }

    public record Campo(byte[] nonce, byte[] blob, int versionClave) {}
}
