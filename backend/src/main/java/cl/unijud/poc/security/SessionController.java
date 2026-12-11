package cl.unijud.poc.security;

import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

import org.springframework.dao.DataAccessException;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.core.Authentication;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import static cl.unijud.poc.security.SecurityConfiguration.CSRF;
import static cl.unijud.poc.security.SecurityConfiguration.SESSION;

@RestController
class SessionController {
    private static final Pattern USERNAME = Pattern.compile("[a-z0-9][a-z0-9-]{0,63}");
    private final AccountSessions sessions;
    private final JdbcClient jdbc;

    SessionController(AccountSessions sessions, JdbcClient jdbc) {
        this.sessions = sessions;
        this.jdbc = jdbc;
    }

    @GetMapping(CSRF)
    Token csrf(CsrfToken csrfToken) {
        return new Token(csrfToken.getHeaderName(), csrfToken.getToken());
    }

    @GetMapping(SESSION)
    ResponseEntity<Void> session() {
        return ResponseEntity.noContent().build();
    }

    @PostMapping(SESSION + "/revocacion")
    ResponseEntity<Void> revoke(@RequestBody Map<String, Object> body, Authentication authentication) {
        if (body == null || !Set.of("usuario").containsAll(body.keySet()) || !(body.get("usuario") instanceof String username)
                || !USERNAME.matcher(username).matches()) {
            return empty(HttpStatus.BAD_REQUEST);
        }
        try {
            boolean admin = jdbc.sql("""
                    SELECT EXISTS (SELECT 1 FROM perfil_simulacion WHERE usuario = :usuario AND rol = 'ADMIN_PERMISOS')
                    """).param("usuario", authentication.getName()).query(Boolean.class).single();
            if (!admin) {
                return empty(HttpStatus.FORBIDDEN);
            }
        } catch (DataAccessException unavailable) {
            return empty(HttpStatus.SERVICE_UNAVAILABLE);
        }
        sessions.revoke(username);
        return empty(HttpStatus.NO_CONTENT);
    }

    private static ResponseEntity<Void> empty(HttpStatus status) {
        return ResponseEntity.status(status).cacheControl(CacheControl.noStore()).build();
    }

    record Token(String headerName, String token) {}
}
