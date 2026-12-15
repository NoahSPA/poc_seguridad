package cl.unijud.poc.features.causa.registro.controllers;

import java.util.Map;
import java.util.Set;

import cl.unijud.poc.features.causa.PublicCase;
import cl.unijud.poc.features.causa.registro.RitOccupiedException;
import cl.unijud.poc.features.causa.registro.usecases.CaseRegistration;
import cl.unijud.poc.shareds.causa.Rit;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.dao.DataAccessException;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.transaction.TransactionException;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
class CaseRegistrationController {
    private static final Set<String> PUBLIC_FIELDS = Set.of("rit", "estado");
    private static final Set<String> RESERVED_FIELDS = Set.of("rit");
    private static final Set<String> STATES = Set.of("En tramitación", "Terminada");
    private final CaseRegistration registration;

    CaseRegistrationController(CaseRegistration registration) {
        this.registration = registration;
    }

    @PostMapping("/api/v1/causas/publicas")
    ResponseEntity<PublicCase> createPublic(@RequestBody Map<String, Object> body,
            Authentication authentication, HttpServletRequest request) {
        if (body == null || !PUBLIC_FIELDS.equals(body.keySet())) {
            return empty(HttpStatus.BAD_REQUEST);
        }
        var rit = Rit.normalize(body.get("rit") instanceof String value ? value : "");
        String estado = body.get("estado") instanceof String value ? value.strip() : "";
        if (rit.isEmpty() || !STATES.contains(estado)) {
            return empty(HttpStatus.BAD_REQUEST);
        }
        try {
            var created = registration.createPublic(request, authentication, rit.orElseThrow(), estado);
            return ResponseEntity.status(HttpStatus.CREATED).cacheControl(CacheControl.noStore()).body(created);
        } catch (RitOccupiedException occupied) {
            return empty(HttpStatus.CONFLICT);
        } catch (AccessDeniedException denied) {
            return empty(HttpStatus.FORBIDDEN);
        } catch (DataAccessException | TransactionException unavailable) {
            return empty(HttpStatus.SERVICE_UNAVAILABLE);
        }
    }

    @PostMapping("/api/v1/causas/reservadas")
    ResponseEntity<CaseRegistration.ReservedCase> createReserved(@RequestBody Map<String, Object> body,
            Authentication authentication, HttpServletRequest request) {
        if (body == null || !RESERVED_FIELDS.equals(body.keySet())) {
            return empty(HttpStatus.BAD_REQUEST);
        }
        var rit = Rit.normalize(body.get("rit") instanceof String value ? value : "");
        if (rit.isEmpty()) {
            return empty(HttpStatus.BAD_REQUEST);
        }
        try {
            var created = registration.createReserved(request, authentication, rit.orElseThrow());
            return ResponseEntity.status(HttpStatus.CREATED).cacheControl(CacheControl.noStore()).body(created);
        } catch (RitOccupiedException occupied) {
            return empty(HttpStatus.CONFLICT);
        } catch (AccessDeniedException denied) {
            return empty(HttpStatus.FORBIDDEN);
        } catch (DataAccessException | TransactionException unavailable) {
            return empty(HttpStatus.SERVICE_UNAVAILABLE);
        }
    }

    private static <T> ResponseEntity<T> empty(HttpStatus status) {
        return ResponseEntity.status(status).cacheControl(CacheControl.noStore()).build();
    }
}
