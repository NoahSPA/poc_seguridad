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

    SessionLifetime(Clock clock, Duration maxAge, Duration idle) {
        if (maxAge.isNegative() || maxAge.isZero() || idle.isNegative() || idle.isZero()) {
            throw new IllegalArgumentException("La duración de sesión debe ser positiva.");
        }
        this.clock = clock;
        this.maxAge = maxAge;
        this.idle = idle;
    }

    void begin(HttpSession session) {
        Instant now = clock.instant();
        session.setAttribute(DEADLINE, now.plus(maxAge));
        session.setAttribute(LAST_SEEN, now);
    }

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
