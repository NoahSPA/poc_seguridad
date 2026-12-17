package cl.unijud.poc.features.auditoria.controllers;

import java.time.Instant;
import java.time.DateTimeException;
import java.util.List;

import cl.unijud.poc.shareds.audit.AuditTrail;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.dao.DataAccessException;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import static cl.unijud.poc.shareds.audit.AuditTrail.Action.AUDIT_QUERY_EXECUTED;

@RestController
class AuditSearchController {
    private static final String POLICY = "UC-07-v1";
    private final AuditTrail audit;

    AuditSearchController(AuditTrail audit) {
        this.audit = audit;
    }

    @GetMapping("/api/v1/auditoria/eventos")
    ResponseEntity<List<AuditTrail.Event>> search(Authentication authentication, HttpServletRequest request,
            @RequestParam(name = "usuario", required = false) String user,
            @RequestParam(name = "desde", required = false) String from,
            @RequestParam(name = "hasta", required = false) String until,
            @RequestParam(name = "ip", required = false) String ip,
            @RequestParam(name = "dispositivo", required = false) String device,
            @RequestParam(name = "accion", required = false) String action,
            @RequestParam(name = "resultado", required = false) String outcome,
            @RequestParam(name = "offset", defaultValue = "0") String offsetValue,
            @RequestParam(name = "limite", defaultValue = "25") String limitValue) {
        try {
            if (!audit.maySearch(authentication.getName())) {
                audit.record(request, authentication, AUDIT_QUERY_EXECUTED, null, AuditTrail.Outcome.DENIED, null, POLICY);
                return empty(HttpStatus.FORBIDDEN);
            }

            int offset = Integer.parseInt(offsetValue);
            int limit = Integer.parseInt(limitValue);
            var filter = new AuditTrail.Filter(checked(user), instant(from), instant(until), checked(ip), checked(device),
                    action == null ? null : AuditTrail.Action.valueOf(action).name(),
                    outcome == null ? null : AuditTrail.Outcome.valueOf(outcome).name(), offset, limit);
            if (limit < 1 || limit > 100 || offset < 0 || offset > 10_000
                    || (filter.from() != null && filter.until() != null && !filter.from().isBefore(filter.until()))) {
                return empty(HttpStatus.BAD_REQUEST);
            }
            List<AuditTrail.Event> result;
            try {
                result = audit.search(filter);
            } catch (DataAccessException | IllegalStateException unavailable) {
                audit.record(request, authentication, AUDIT_QUERY_EXECUTED, null, AuditTrail.Outcome.UNAVAILABLE, null, POLICY);
                return empty(HttpStatus.SERVICE_UNAVAILABLE);
            }
            if (!audit.record(request, authentication, AUDIT_QUERY_EXECUTED, null, AuditTrail.Outcome.COMPLETED, null, POLICY)) {
                return empty(HttpStatus.SERVICE_UNAVAILABLE);
            }
            return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(result);
        } catch (IllegalArgumentException | DateTimeException invalid) {
            return empty(HttpStatus.BAD_REQUEST);
        } catch (DataAccessException | IllegalStateException unavailable) {
            return empty(HttpStatus.SERVICE_UNAVAILABLE);
        }
    }

    /**
     * Propósito: normalizar un filtro textual de la pesquisa.
     * Detalle: acepta el valor ausente y rechaza valores vacíos o mayores que el límite del endpoint.
     * Observación: no transforma el contenido ni consulta la bitácora.
     */
    private static String checked(String value) {
        if (value != null && (value.isBlank() || value.length() > 64)) {
            throw new IllegalArgumentException("Filtro inválido");
        }
        return value;
    }

    private static Instant instant(String value) {
        return value == null ? null : Instant.parse(value);
    }

    private static ResponseEntity<List<AuditTrail.Event>> empty(HttpStatus status) {
        return ResponseEntity.status(status).cacheControl(CacheControl.noStore()).build();
    }
}
