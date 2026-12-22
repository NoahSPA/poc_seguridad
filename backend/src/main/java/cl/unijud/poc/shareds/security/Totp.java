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

    /**
     * Propósito: impedir instancias de una utilidad TOTP estática.
     * Detalle: mantiene el constructor inaccesible.
     * Observación: la clase no mantiene estado.
     */
    private Totp() {
    }

    /**
     * Propósito: convertir una semilla Base32 sintética en bytes usables por TOTP.
     * Detalle: recorta, quita relleno, exige alfabeto válido y longitud decodificada entre 16 y 64 bytes.
     * Observación: una entrada nula, vacía, demasiado larga o con símbolos ajenos devuelve nulo y no lanza.
     */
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

    /**
     * Propósito: calcular el código TOTP de seis dígitos para un instante dado.
     * Detalle: deriva el paso de 30 segundos y delega el cálculo HMAC.
     * Observación: no borra la semilla; el llamador conserva esa responsabilidad.
     */
    static String code(byte[] secret, Instant instant) {
        return code(secret, Math.floorDiv(instant.getEpochSecond(), PERIOD_SECONDS), DIGITS);
    }

    /**
     * Propósito: calcular el código de un solo uso para un paso y una cantidad de dígitos.
     * Detalle: rechaza dígitos fuera de 6 a 8 o un paso negativo, aplica HMAC-SHA1 al contador y trunca el resultado.
     * Observación: un fallo criptográfico cierra con error de estado; no devuelve un código de relleno.
     */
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

    /**
     * Propósito: comparar el código presentado con el esperado para un paso, sin atajos de tiempo.
     * Detalle: calcula el código de seis dígitos y, si la longitud coincide, usa comparación de tiempo constante.
     * Observación: una longitud distinta o un valor nulo cierra en falso sin comparar bytes.
     */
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
