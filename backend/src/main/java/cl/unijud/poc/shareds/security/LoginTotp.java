package cl.unijud.poc.shareds.security;

import java.time.Instant;
import java.util.Arrays;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

final class LoginTotp {
    private final SecretSource secrets;
    private final Map<String, Long> acceptedStep = new ConcurrentHashMap<>();
    private final Map<String, Object> locks = new ConcurrentHashMap<>();

    /**
     * Propósito: verificar el TOTP de una sola cuenta en el momento del ingreso.
     * Detalle: pide la semilla de ese subject y no conserva el catálogo de cuentas.
     * Observación: la semilla se borra de la copia local al terminar la comprobación.
     */
    LoginTotp(SecretSource secrets) {
        this.secrets = secrets;
    }

    boolean consume(String username, String presented, Instant now) {
        byte[] loaded = secrets.secret(username);
        if (loaded == null || !sixDigits(presented)) {
            if (loaded != null) {
                Arrays.fill(loaded, (byte) 0);
            }
            return false;
        }
        byte[] secret = loaded.clone();
        Arrays.fill(loaded, (byte) 0);
        try {
            long step = Math.floorDiv(now.getEpochSecond(), Totp.PERIOD_SECONDS);
            synchronized (locks.computeIfAbsent(username, ignored -> new Object())) {
                Long accepted = acceptedStep.get(username);
                long matched = -1;
                for (int delta = -1; delta <= 1; delta++) {
                    long candidate = step + delta;
                    boolean fresh = candidate >= 0 && (accepted == null || candidate > accepted);
                    if (candidate >= 0 && Totp.matches(secret, presented, candidate) && fresh && matched < 0) {
                        matched = candidate;
                    }
                }
                if (matched < 0) {
                    return false;
                }
                acceptedStep.put(username, matched);
                return true;
            }
        } finally {
            Arrays.fill(secret, (byte) 0);
        }
    }

    /**
     * Propósito: entregar la semilla de una cuenta justo cuando se comprueba el código.
     * Detalle: devuelve los bytes de esa cuenta o vacío si no hay ingreso activo.
     * Observación: el llamador borra el arreglo después de usarlo.
     */
    interface SecretSource {
        byte[] secret(String username);
    }

    private static boolean sixDigits(String presented) {
        if (presented == null || presented.length() != Totp.DIGITS) {
            return false;
        }
        for (int index = 0; index < presented.length(); index++) {
            char character = presented.charAt(index);
            if (character < '0' || character > '9') {
                return false;
            }
        }
        return true;
    }
}
