package cl.unijud.poc.shareds.security;

import java.io.IOException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.logout.SecurityContextLogoutHandler;
import org.springframework.web.filter.OncePerRequestFilter;

final class SessionLifetime extends OncePerRequestFilter {
    private static final String DEADLINE = SessionLifetime.class.getName() + ".deadline";
    private static final String LAST_SEEN = SessionLifetime.class.getName() + ".seen";

    private final Clock clock;
    private final Duration maxAge;
    private final Duration idle;
    private final SecurityContextLogoutHandler logout = new SecurityContextLogoutHandler();

    /**
     * Propósito: fijar los plazos absolutos y de inactividad de la sesión autenticada.
     * Detalle: rechaza duraciones nulas o negativas y guarda el reloj y ambos plazos.
     * Observación: no inicia ninguna sesión; eso ocurre en begin.
     */
    SessionLifetime(Clock clock, Duration maxAge, Duration idle) {
        if (maxAge.isNegative() || maxAge.isZero() || idle.isNegative() || idle.isZero()) {
            throw new IllegalArgumentException("La duración de sesión debe ser positiva.");
        }
        this.clock = clock;
        this.maxAge = maxAge;
        this.idle = idle;
    }

    /**
     * Propósito: marcar el inicio de vigencia cuando la autenticación crea o renueva la sesión.
     * Detalle: guarda el vencimiento absoluto y el instante de última actividad con el reloj actual.
     * Observación: no comprueba plazos previos; una sesión nula falla de inmediato.
     */
    void begin(HttpSession session) {
        Instant now = clock.instant();
        session.setAttribute(DEADLINE, now.plus(maxAge));
        session.setAttribute(LAST_SEEN, now);
    }

    /**
     * Propósito: cerrar la autenticación cuando la sesión venció por plazo o inactividad.
     * Detalle: si hay autenticación y la sesión no está vigente, intenta el cierre de sesión y, si ya estaba invalidada, limpia el contexto; después continúa la cadena.
     * Observación: no crea sesión nueva. El resto de la petición sigue aunque el cierre haya ocurrido.
     */
    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        var authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication != null && !withinDeadline(request.getSession(false))) {
            try {
                logout.logout(request, response, authentication);
            } catch (IllegalStateException alreadyInvalidated) {
                SecurityContextHolder.clearContext();
            }
        }
        chain.doFilter(request, response);
    }

    /**
     * Propósito: decidir si la sesión sigue dentro del plazo absoluto y del de inactividad.
     * Detalle: exige sesión, vencimiento futuro y última actividad dentro del idle; si ambos plazos se cumplen, actualiza la última actividad.
     * Observación: una sesión nula, sin marcas o ya invalidada cierra en falso y no renueva nada.
     */
    private boolean withinDeadline(HttpSession session) {
        if (session == null) {
            return false;
        }
        try {
            Instant now = clock.instant();
            if (!(session.getAttribute(DEADLINE) instanceof Instant deadline) || !now.isBefore(deadline)) {
                return false;
            }
            if (!(session.getAttribute(LAST_SEEN) instanceof Instant seen) || !now.isBefore(seen.plus(idle))) {
                return false;
            }
            session.setAttribute(LAST_SEEN, now);
            return true;
        } catch (IllegalStateException alreadyInvalidated) {
            return false;
        }
    }
}
