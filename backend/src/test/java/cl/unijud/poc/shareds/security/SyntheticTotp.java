package cl.unijud.poc.shareds.security;

import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;

public final class SyntheticTotp {
    public static final String LOGIN = "AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA";
    public static final String CIVIL = "AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAB";
    public static final String LABOR = "AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAC";
    public static final String ADMIN = "AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAD";
    public static final String AUDITOR = "AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAE";
    public static final String SUPPORT = "AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAF";
    public static final String SEGURIDAD = "BBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBB";
    public static final String TRIBUNAL = "CCCCCCCCCCCCCCCCCCCCCCCCCCCCCCCC";
    public static final String INGRESADOR = "DDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDD";
    public static final String TRAMITADOR = "EEEEEEEEEEEEEEEEEEEEEEEEEEEEEEEE";
    public static final String MULTI_TRIBUNAL = "FFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFF";

    private final Map<String, Long> issued = new HashMap<>();

    /**
     * Propósito: emitir un TOTP de prueba distinto para cada cuenta sintética.
     * Detalle: elige el secreto de la cuenta, avanza el paso si ese secreto ya se usó y devuelve el código del reloj de la prueba.
     * Observación: no guarda el secreto fuera de la prueba y no reutiliza un paso ya emitido para la misma semilla.
     */
    public String codeFor(String username, AtomicReference<Instant> clock) {
        String encoded = switch (username) {
            case "consulta-demo" -> LOGIN;
            case "lector-civil" -> CIVIL;
            case "lector-laboral" -> LABOR;
            case "admin-demo" -> ADMIN;
            case "auditor-demo" -> AUDITOR;
            case "soporte-demo" -> SUPPORT;
            case "seguridad-demo" -> SEGURIDAD;
            case "tribunal-demo" -> TRIBUNAL;
            case "ingresador-demo" -> INGRESADOR;
            case "tramitador-demo" -> TRAMITADOR;
            case "multi-tribunal-demo" -> MULTI_TRIBUNAL;
            default -> throw new IllegalArgumentException("Cuenta sintética desconocida.");
        };
        byte[] secret = Totp.decodeBase32(encoded);
        if (secret == null) {
            throw new IllegalStateException("El secreto TOTP de prueba no es válido.");
        }
        Instant now = clock.get();
        long step = Math.floorDiv(now.getEpochSecond(), Totp.PERIOD_SECONDS);
        long previous = issued.getOrDefault(encoded, Long.MIN_VALUE);
        if (previous >= step) {
            step = previous + 1;
            now = Instant.ofEpochSecond(step * Totp.PERIOD_SECONDS);
            clock.set(now);
        }
        issued.put(encoded, step);
        return Totp.code(secret, now);
    }

    /**
     * Propósito: calcular un TOTP de prueba a partir de una semilla ya provisionada.
     * Detalle: decodifica la semilla Base32, evita repetir el mismo paso y usa el reloj entregado.
     * Observación: no imprime la semilla ni la persiste.
     */
    public String codeForSecret(String encoded, AtomicReference<Instant> clock) {
        byte[] secret = Totp.decodeBase32(encoded);
        if (secret == null) {
            throw new IllegalStateException("El secreto TOTP de prueba no es válido.");
        }
        Instant now = clock.get();
        long step = Math.floorDiv(now.getEpochSecond(), Totp.PERIOD_SECONDS);
        long previous = issued.getOrDefault(encoded, Long.MIN_VALUE);
        if (previous >= step) {
            step = previous + 1;
            now = Instant.ofEpochSecond(step * Totp.PERIOD_SECONDS);
            clock.set(now);
        }
        issued.put(encoded, step);
        return Totp.code(secret, now);
    }
}
