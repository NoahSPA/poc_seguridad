package cl.unijud.poc.shareds.cryptography.transit;

import java.util.regex.Pattern;

public record TransitPayload(int format, String alias, int kekVersion, String wrappedDek, byte[] nonce, byte[] ciphertext) {
    public static final int LIMIT = 10 * 1024 * 1024;
    public static final String ALIAS = "unijud-reservados";
    // 12 bytes de nonce + 32 de DEK cifrada + 16 de tag, sin padding base64.
    private static final Pattern WRAPPER = Pattern.compile("vault:v([1-9][0-9]{0,9}):[A-Za-z0-9+/]{80}");

    public TransitPayload {
        if (format != 1 || !ALIAS.equals(alias) || !validWrapper(wrappedDek, kekVersion)
                || nonce == null || nonce.length != 12 || ciphertext == null
                || ciphertext.length < 16 || ciphertext.length > LIMIT + 16) {
            throw new IllegalArgumentException("Sobre Transit inválido.");
        }
        nonce = nonce.clone();
        ciphertext = ciphertext.clone();
    }

    static boolean validWrapper(String wrapped, int version) {
        return version > 0 && wrapperVersion(wrapped) == version;
    }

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

    @Override public byte[] nonce() { return nonce.clone(); }
    @Override public byte[] ciphertext() { return ciphertext.clone(); }
    @Override public String toString() { return "TransitPayload[format=" + format + ", kekVersion=" + kekVersion + "]"; }
}
