package cl.unijud.poc.shareds.security;

import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

final class LoginTotp {
    private final Map<String, byte[]> secrets;
    private final Map<String, Long> acceptedStep = new ConcurrentHashMap<>();
    private final Map<String, Object> locks = new ConcurrentHashMap<>();

    LoginTotp(Map<String, byte[]> secrets) {
        this.secrets = Map.copyOf(secrets);
    }

    boolean consume(String username, String presented, Instant now) {
        byte[] secret = secrets.get(username);
        if (secret == null || !sixDigits(presented)) {
            return false;
        }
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
