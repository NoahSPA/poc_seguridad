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

    private final Map<String, Long> issued = new HashMap<>();

    public String codeFor(String username, AtomicReference<Instant> clock) {
        String encoded = switch (username) {
            case "consulta-demo" -> LOGIN;
            case "lector-civil" -> CIVIL;
            case "lector-laboral" -> LABOR;
            case "admin-demo" -> ADMIN;
            case "auditor-demo" -> AUDITOR;
            case "soporte-demo" -> SUPPORT;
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
}
