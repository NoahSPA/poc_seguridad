package cl.unijud.poc.shareds.security;

import java.util.Locale;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
class PossessionController {
    private final DevicePossession possession;

    /**
     * Propósito: publicar el emisor de desafíos de posesión ya configurado.
     * Detalle: guarda el servicio que emite y consume firmas Ed25519.
     * Observación: no emite un desafío durante la construcción.
     */
    PossessionController(DevicePossession possession) {
        this.possession = possession;
    }

    /**
     * Propósito: entregar un desafío de un solo uso para la descarga reservada.
     * Detalle: exige sesión y operación conocida; si hay clave pública, devuelve el mensaje y su vencimiento.
     * Observación: sin clave provisionada responde 404 vacío. Una operación desconocida responde 400 vacío.
     */
    @PostMapping("/api/v1/posesion/desafio")
    ResponseEntity<Object> issue(Authentication authentication, HttpServletRequest request,
            @RequestParam(name = "operacion", defaultValue = "") String operation,
            @RequestParam(name = "rit", defaultValue = "") String rit) {
        DevicePossession.Operation parsed;
        try {
            parsed = DevicePossession.Operation.valueOf(operation.strip().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException invalid) {
            return ResponseEntity.badRequest().cacheControl(CacheControl.noStore()).build();
        }
        return possession.issue(request.getSession(false), authentication.getName(), parsed, rit)
                .<ResponseEntity<Object>>map(challenge -> ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(challenge))
                .orElseGet(() -> ResponseEntity.notFound().cacheControl(CacheControl.noStore()).build());
    }
}
