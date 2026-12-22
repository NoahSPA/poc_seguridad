package cl.unijud.poc.shareds.cryptography.transit;

import java.util.regex.Pattern;

public record TransitPayload(int format, String alias, int kekVersion, String wrappedDek, byte[] nonce, byte[] ciphertext) {
    public static final int LIMIT = 10 * 1024 * 1024;
    public static final String ALIAS = "unijud-reservados";
    // 12 bytes de nonce + 32 de DEK cifrada + 16 de tag, sin padding base64.
    private static final Pattern WRAPPER = Pattern.compile("vault:v([1-9][0-9]{0,9}):[A-Za-z0-9+/]{80}");

    /**
     * Propósito: rechazar un sobre Transit mal formado antes de persistirlo o descifrarlo.
     * Detalle: exige formato 1, alias esperado, envoltura versionada, nonce de 12 bytes y ciphertext dentro de límites, y clona nonce y ciphertext.
     * Observación: un sobre inválido lanza argumento ilegal; las copias evitan que el llamador mute el contenido interno.
     */
    public TransitPayload {
        if (format != 1 || !ALIAS.equals(alias) || !validWrapper(wrappedDek, kekVersion)
                || nonce == null || nonce.length != 12 || ciphertext == null
                || ciphertext.length < 16 || ciphertext.length > LIMIT + 16) {
            throw new IllegalArgumentException("Sobre Transit inválido.");
        }
        nonce = nonce.clone();
        ciphertext = ciphertext.clone();
    }

    /**
     * Propósito: comprobar que una envoltura Transit corresponde a la versión de KEK esperada.
     * Detalle: exige versión positiva y que la versión extraída de la envoltura coincida.
     * Observación: una envoltura nula, mal formada o de otra versión se trata como no válida.
     */
    static boolean validWrapper(String wrapped, int version) {
        return version > 0 && wrapperVersion(wrapped) == version;
    }

    /**
     * Propósito: extraer la versión de KEK de una envoltura Transit o indicar que es inválida.
     * Detalle: valida longitud y patrón, interpreta el número de versión y devuelve 0 si no puede leerse.
     * Observación: no lanza excepción; el cero obliga al llamador a fallar cerrado.
     */
    static int wrapperVersion(String wrapped) {
        if (wrapped == null || wrapped.length() < 89 || wrapped.length() > 98) return 0;
        var matcher = WRAPPER.matcher(wrapped);
        if (!matcher.matches()) return 0;
        try {
            return Integer.parseInt(matcher.group(1));
        } catch (NumberFormatException ex) {
            return 0;
        }
    }

    /**
     * Propósito: entregar el nonce sin exponer el arreglo interno del sobre.
     * Detalle: clona los 12 bytes almacenados y devuelve la copia.
     * Observación: mutar la copia no altera el payload; el llamador no recibe la referencia original.
     */
    @Override public byte[] nonce() { return nonce.clone(); }

    /**
     * Propósito: entregar el ciphertext autenticado sin exponer el arreglo interno del sobre.
     * Detalle: clona los bytes almacenados y devuelve la copia.
     * Observación: mutar la copia no altera el payload persistido en memoria.
     */
    @Override public byte[] ciphertext() { return ciphertext.clone(); }

    /**
     * Propósito: describir el sobre sin incluir nonce, ciphertext ni envoltura de la DEK.
     * Detalle: arma un texto con formato y versión de KEK únicamente.
     * Observación: omite alias, nonce, ciphertext y la envoltura de la DEK.
     */
    @Override public String toString() { return "TransitPayload[format=" + format + ", kekVersion=" + kekVersion + "]"; }
}
