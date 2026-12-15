package cl.unijud.poc.features.sesion.controllers;

import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

import cl.unijud.poc.features.sesion.usecases.RevocarSesion;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import static cl.unijud.poc.shareds.security.SecurityConfiguration.CSRF;
import static cl.unijud.poc.shareds.security.SecurityConfiguration.SESSION;

@RestController
class SessionController {
    private static final Pattern USERNAME = Pattern.compile("[a-z0-9][a-z0-9-]{0,63}");
    private final RevocarSesion revocacion;

    SessionController(RevocarSesion revocacion) {
        this.revocacion = revocacion;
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
        return switch (revocacion.execute(authentication.getName(), username)) {
            case FORBIDDEN -> empty(HttpStatus.FORBIDDEN);
            case UNAVAILABLE -> empty(HttpStatus.SERVICE_UNAVAILABLE);
            case REVOKED -> empty(HttpStatus.NO_CONTENT);
        };
    }

    private static ResponseEntity<Void> empty(HttpStatus status) {
        return ResponseEntity.status(status).cacheControl(CacheControl.noStore()).build();
    }

    record Token(String headerName, String token) {}
}
