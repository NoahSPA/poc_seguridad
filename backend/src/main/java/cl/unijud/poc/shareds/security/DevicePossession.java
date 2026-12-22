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

    /**
     * Propósito: reunir el reloj y el entorno de las claves públicas de posesión.
     * Detalle: guarda el reloj y el entorno para emitir y verificar desafíos.
     * Observación: no carga las claves al construir; las lee al emitir o consumir.
     */
    DevicePossession(Clock clock, Environment environment) {
        this.clock = clock;
        this.environment = environment;
    }

    /**
     * Propósito: preparar el estado de posesión al autenticar la sesión.
     * Detalle: guarda un estado vacío en el atributo de la sesión.
     * Observación: no emite desafío; una sesión nula falla de inmediato.
     */
    static void initialize(HttpSession session) {
        session.setAttribute(ATTRIBUTE, new State());
    }

    /**
     * Propósito: saber si esta cuenta tiene una clave pública de posesión provisionada.
     * Detalle: lee la propiedad de la cuenta y acepta solo el largo de una clave Ed25519 en Base64.
     * Observación: sin esa clave la descarga no exige firma. No devuelve el material.
     */
    public boolean required(String username) {
        String encoded = key(username);
        return encoded != null && encoded.length() == 60;
    }

    /**
     * Propósito: emitir un desafío de posesión ligado a la cuenta, la operación y el RIT.
     * Detalle: si hay estado de sesión y clave pública, genera un nonce, arma el mensaje con vencimiento de 60 segundos y lo deja pendiente.
     * Observación: sin sesión inicializada o sin clave configurada devuelve vacío. Un desafío nuevo reemplaza el pendiente.
     */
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

    /**
     * Propósito: aceptar una prueba de posesión solo si coincide con el desafío pendiente.
     * Detalle: exige estado, prueba de longitud fija, desafío vigente y mismos usuario, operación y RIT; verifica la firma Ed25519 y, si es válida, borra el pendiente.
     * Observación: cualquier desajuste, clave mal formada o firma inválida cierra en falso. El desafío se consume solo tras una firma correcta.
     */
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

    /**
     * Propósito: leer la clave pública de posesión configurada para la cuenta.
     * Detalle: arma el nombre de propiedad a partir del usuario en mayúsculas y consulta el entorno.
     * Observación: no registra el valor de la clave; si falta, el llamador trata el resultado como ausencia.
     */
    private String key(String username) {
        return environment.getProperty("POC_POSSESSION_" + username.toUpperCase(Locale.ROOT).replace('-', '_'));
    }

    /**
     * Propósito: recuperar el estado de posesión de la sesión sin crear una nueva.
     * Detalle: si la sesión es nula o ya invalidada devuelve nulo; si no, lee el atributo de estado.
     * Observación: no inicializa el estado; eso ocurre al autenticar.
     */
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
