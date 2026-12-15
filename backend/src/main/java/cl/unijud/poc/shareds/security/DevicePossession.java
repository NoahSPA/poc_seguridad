package cl.unijud.poc.shareds.security;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.KeyFactory;
import java.security.SecureRandom;
import java.security.Signature;
import java.security.spec.X509EncodedKeySpec;
import java.time.Clock;
import java.time.Instant;
import java.util.Base64;
import java.util.Locale;
import java.util.Optional;

import jakarta.servlet.http.HttpSession;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Service;

@Service
public class DevicePossession {
    private static final String ATTRIBUTE = DevicePossession.class.getName();
    private final SecureRandom random = new SecureRandom();
    private final Clock clock;
    private final Environment environment;

    DevicePossession(Clock clock, Environment environment) {
        this.clock = clock;
        this.environment = environment;
    }

    static void initialize(HttpSession session) {
        session.setAttribute(ATTRIBUTE, new State());
    }

    public Optional<Challenge> issue(HttpSession session, String username, Operation operation, String rit) {
        var state = state(session);
        if (state == null || key(username) == null) {
            return Optional.empty();
        }
        byte[] nonce = new byte[32];
        random.nextBytes(nonce);
        synchronized (state) {
            Instant expires = clock.instant().plusSeconds(60);
            String message = "UNIJUD-POSSESSION-v1\n" + operation + "\n" + rit + "\n"
                    + Base64.getUrlEncoder().withoutPadding().encodeToString(nonce);
            var challenge = new Challenge(message, expires);
            state.pending = new Pending(username, operation, rit, challenge);
            return Optional.of(challenge);
        }
    }

    public boolean consume(HttpSession session, String username, Operation operation, String rit, String proof) {
        var state = state(session);
        if (state == null || proof == null || proof.length() != 86) {
            return false;
        }
        synchronized (state) {
            var pending = state.pending;
            if (pending == null || !clock.instant().isBefore(pending.challenge().expira())
                    || !username.equals(pending.username()) || operation != pending.operation() || !rit.equals(pending.rit())) {
                return false;
            }
            try {
                String encoded = key(username);
                if (encoded == null || encoded.length() != 60) {
                    return false;
                }
                var publicKey = KeyFactory.getInstance("Ed25519").generatePublic(
                        new X509EncodedKeySpec(Base64.getDecoder().decode(encoded)));
                var verifier = Signature.getInstance("Ed25519");
                verifier.initVerify(publicKey);
                verifier.update(pending.challenge().mensaje().getBytes(StandardCharsets.UTF_8));
                if (!verifier.verify(Base64.getUrlDecoder().decode(proof))) {
                    return false;
                }
                state.pending = null;
                return true;
            } catch (GeneralSecurityException | IllegalArgumentException malformed) {
                return false;
            }
        }
    }

    private String key(String username) {
        return environment.getProperty("POC_POSSESSION_" + username.toUpperCase(Locale.ROOT).replace('-', '_'));
    }

    private static State state(HttpSession session) {
        try {
            return session == null ? null : (State) session.getAttribute(ATTRIBUTE);
        } catch (IllegalStateException invalidated) {
            return null;
        }
    }

    public enum Operation { RESERVADO, EXCEPCIONAL, LECTURA_TRANSIT, ESCRITURA_TRANSIT }

    public record Challenge(String mensaje, Instant expira) {}

    private record Pending(String username, Operation operation, String rit, Challenge challenge) {}

    private static final class State {
        private Pending pending;
    }
}
