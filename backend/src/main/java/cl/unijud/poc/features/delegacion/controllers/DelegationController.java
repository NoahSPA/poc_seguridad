package cl.unijud.poc.features.delegacion.controllers;

import java.time.Duration;

import cl.unijud.poc.shareds.causa.Rit;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Pattern;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.dao.DataAccessException;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.transaction.TransactionException;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import cl.unijud.poc.shareds.authorization.DelegationService;

@RestController
class DelegationController {
    private static final Pattern USERNAME = Pattern.compile("[a-z0-9][a-z0-9-]{0,63}");
    private static final Set<String> FIELDS = Set.of("rit", "beneficiario", "duracionMinutos", "motivo", "ticket");
    private static final int MAX_MINUTES = 30;
    private final DelegationService delegations;

    DelegationController(DelegationService delegations) {
        this.delegations = delegations;
    }

    @PostMapping("/api/v1/delegaciones")
    ResponseEntity<DelegationService.Receipt> create(@RequestBody Map<String, Object> body, Authentication authentication,
            HttpServletRequest request) {
        return create(body, authentication, request, false);
    }

    @PostMapping("/api/v1/simulacion/grants")
    ResponseEntity<DelegationService.Receipt> createExceptional(@RequestBody Map<String, Object> body, Authentication authentication,
            HttpServletRequest request) {
        return create(body, authentication, request, true);
    }

    private ResponseEntity<DelegationService.Receipt> create(Map<String, Object> body, Authentication authentication,
            HttpServletRequest request, boolean exceptional) {
        if (body == null || !FIELDS.containsAll(body.keySet())) {
            return empty(HttpStatus.BAD_REQUEST);
        }
        String ritInput = body.get("rit") instanceof String value ? value : "";
        String beneficiary = body.get("beneficiario") instanceof String value ? value : null;
        Integer minutes = wholeMinutes(body.get("duracionMinutos"));
        String reason = body.get("motivo") instanceof String value ? value : null;
        String ticket = body.get("ticket") instanceof String value ? value : null;
        var rit = Rit.normalize(ritInput);
        if (rit.isEmpty() || beneficiary == null || !USERNAME.matcher(beneficiary).matches()
                || minutes == null || minutes < 1 || minutes > MAX_MINUTES
                || !validText(reason, 200) || ((exceptional || ticket != null) && !validText(ticket, 64))) {
            return empty(HttpStatus.BAD_REQUEST);
        }
        try {
            var receipt = delegations.create(request, authentication, rit.orElseThrow(), beneficiary,
                    Duration.ofMinutes(minutes), reason.strip(),
                    ticket == null ? null : ticket.strip(), exceptional);
            return ResponseEntity.status(HttpStatus.CREATED).cacheControl(CacheControl.noStore()).body(receipt);
        } catch (AccessDeniedException denied) {
            return empty(HttpStatus.FORBIDDEN);
        } catch (DataAccessException | TransactionException unavailable) {
            return empty(HttpStatus.SERVICE_UNAVAILABLE);
        }
    }

    @PostMapping("/api/v1/delegaciones/{id}/revocacion")
    ResponseEntity<Void> revoke(@PathVariable UUID id, Authentication authentication, HttpServletRequest request) {
        try {
            delegations.revoke(request, authentication, id);
            return empty(HttpStatus.NO_CONTENT);
        } catch (AccessDeniedException denied) {
            return empty(HttpStatus.FORBIDDEN);
        } catch (DataAccessException | TransactionException unavailable) {
            return empty(HttpStatus.SERVICE_UNAVAILABLE);
        }
    }

    private static Integer wholeMinutes(Object value) {
        if (!(value instanceof Number number) || number.doubleValue() != number.intValue()) {
            return null;
        }
        return number.intValue();
    }

    private static boolean validText(String value, int maxLength) {
        return value != null && value.length() <= maxLength && !value.isBlank()
                && value.codePoints().noneMatch(Character::isISOControl);
    }

    private static <T> ResponseEntity<T> empty(HttpStatus status) {
        return ResponseEntity.status(status).cacheControl(CacheControl.noStore()).build();
    }

}
