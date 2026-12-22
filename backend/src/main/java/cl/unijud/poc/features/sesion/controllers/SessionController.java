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

    /**
     * Propósito: exponer el token CSRF, la sesión viva y la revocación administrativa.
     * Detalle: guarda el caso de uso que revoca sesiones.
     * Observación: no revoca nada durante la construcción.
     */
    SessionController(RevocarSesion revocacion) {
        this.revocacion = revocacion;
    }

    /**
     * Propósito: entregar el token CSRF de la sesión actual.
     * Detalle: copia el nombre de cabecera y el valor que Spring ya emitió.
     * Observación: este método no genera el token. El valor viaja en el cuerpo de la respuesta.
     */
    @GetMapping(CSRF)
    Token csrf(CsrfToken csrfToken) {
        return new Token(csrfToken.getHeaderName(), csrfToken.getToken());
    }

    /**
     * Propósito: confirmar que la sesión autenticada sigue aceptada.
     * Detalle: responde 204 sin cuerpo.
     * Observación: no consulta ni renueva la sesión en este método. El filtro de seguridad ya la exigió.
     */
    @GetMapping(SESSION)
    ResponseEntity<Void> session() {
        return ResponseEntity.noContent().build();
    }

    /**
     * Propósito: revocar las sesiones de otra cuenta cuando el actor puede hacerlo.
     * Detalle: exige un cuerpo con solo el campo usuario y un subject válido; luego traduce FORBIDDEN, UNAVAILABLE o REVOKED a 403, 503 o 204.
     * Observación: un cuerpo inválido responde 400. La respuesta no lleva cuerpo.
     */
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

    /**
     * Propósito: responder un estado HTTP sin cuerpo y sin caché.
     * Detalle: arma la respuesta con el estado pedido y Cache-Control no-store.
     * Observación: no agrega un mensaje que distinga el motivo del rechazo.
     */
    private static ResponseEntity<Void> empty(HttpStatus status) {
        return ResponseEntity.status(status).cacheControl(CacheControl.noStore()).build();
    }

    record Token(String headerName, String token) {}
}
