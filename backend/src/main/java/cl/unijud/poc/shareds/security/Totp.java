package cl.unijud.poc.shareds.security;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.Locale;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

final class Totp {
    static final int PERIOD_SECONDS = 30;
    static final int DIGITS = 6;

    private static final String ALPHABET = "ABCDEFGHIJKLMNOPQRSTUVWXYZ234567";

    private Totp() {
    }

    static byte[] decodeBase32(String raw) {
        if (raw == null) {
            return null;
        }
        String value = raw.trim().replace("=", "").toUpperCase(Locale.ROOT);
        if (value.isEmpty() || value.length() > 128) {
            return null;
        }
        int buffer = 0;
        int bits = 0;
        byte[] decoded = new byte[value.length() * 5 / 8];
        int length = 0;
        for (int index = 0; index < value.length(); index++) {
            int symbol = ALPHABET.indexOf(value.charAt(index));
            if (symbol < 0) {
                return null;
            }
            buffer = (buffer << 5) | symbol;
            bits += 5;
            if (bits >= 8) {
                bits -= 8;
                decoded[length++] = (byte) ((buffer >> bits) & 0xff);
                buffer &= bits == 0 ? 0 : (1 << bits) - 1;
            }
        }
        if (length < 16 || length > 64) {
            return null;
        }
        byte[] secret = new byte[length];
        System.arraycopy(decoded, 0, secret, 0, length);
        return secret;
    }

    static String code(byte[] secret, Instant instant) {
        return code(secret, Math.floorDiv(instant.getEpochSecond(), PERIOD_SECONDS), DIGITS);
    }

    static String code(byte[] secret, long step, int digits) {
        if (digits < 6 || digits > 8 || step < 0) {
            throw new IllegalArgumentException("El código TOTP no admite esos parámetros.");
        }
        byte[] counter = new byte[8];
        long value = step;
        for (int index = counter.length - 1; index >= 0; index--) {
            counter[index] = (byte) (value & 0xff);
            value >>>= 8;
        }
        byte[] hash;
        try {
            Mac mac = Mac.getInstance("HmacSHA1");
            mac.init(new SecretKeySpec(secret, "HmacSHA1"));
            hash = mac.doFinal(counter);
        } catch (GeneralSecurityException failure) {
            throw new IllegalStateException("No se pudo calcular el código de un solo uso.");
        }
        int offset = hash[hash.length - 1] & 0x0f;
        int binary = ((hash[offset] & 0x7f) << 24)
                | ((hash[offset + 1] & 0xff) << 16)
                | ((hash[offset + 2] & 0xff) << 8)
                | (hash[offset + 3] & 0xff);
        int modulus = digits == 6 ? 1_000_000 : 100_000_000;
        return String.format(Locale.ROOT, "%0" + digits + "d", binary % modulus);
    }

    static boolean matches(byte[] secret, String presented, long step) {
        String expected = code(secret, step, DIGITS);
        if (presented == null || presented.length() != expected.length()) {
            return false;
        }
        return MessageDigest.isEqual(
                expected.getBytes(StandardCharsets.US_ASCII),
                presented.getBytes(StandardCharsets.US_ASCII));
    }
}
