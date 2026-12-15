package cl.unijud.poc.features.causa.reservada.controllers;

import cl.unijud.poc.shareds.causa.Rit;
import jakarta.servlet.http.HttpServletRequest;
import cl.unijud.poc.shareds.authorization.ReservedCaseAuthorization;
import cl.unijud.poc.shareds.cryptography.ReservedDocumentVerification;
import cl.unijud.poc.shareds.security.DevicePossession;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import static cl.unijud.poc.shareds.authorization.ReservedCaseAuthorization.Action.READ_RESTRICTED_CASE;
import static cl.unijud.poc.shareds.authorization.ReservedCaseAuthorization.Reason.POLICY_UNAVAILABLE;

@RestController
class ReservedCaseController {
    private final ReservedCaseAuthorization authorization;
    private final ReservedDocumentVerification documents;
    private final DevicePossession possession;

    ReservedCaseController(ReservedCaseAuthorization authorization, ReservedDocumentVerification documents, DevicePossession possession) {
        this.authorization = authorization;
        this.documents = documents;
        this.possession = possession;
    }

    @PostMapping("/api/v1/posesion/desafio")
    ResponseEntity<DevicePossession.Challenge> challenge(Authentication authentication, HttpServletRequest request,
            @RequestParam(name = "rit", defaultValue = "") String input,
            @RequestParam(name = "operacion") DevicePossession.Operation operation) {
        var rit = Rit.normalize(input);
        if (rit.isEmpty()) {
            return ResponseEntity.badRequest().cacheControl(CacheControl.noStore()).build();
        }
        return possession.issue(request.getSession(false), authentication.getName(), operation, rit.orElseThrow())
                .map(challenge -> ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(challenge))
                .orElseGet(() -> ResponseEntity.status(HttpStatus.FORBIDDEN).cacheControl(CacheControl.noStore()).build());
    }

    @GetMapping("/api/v1/causas/reservadas")
    ResponseEntity<AccessConfirmation> checkAccess(Authentication authentication,
            @RequestParam(name = "rit", defaultValue = "") String input) {
        var rit = Rit.normalize(input);
        if (rit.isEmpty()) {
            return ResponseEntity.badRequest().cacheControl(CacheControl.noStore()).build();
        }

        var decision = authorization.evaluate(authentication, READ_RESTRICTED_CASE, rit.orElseThrow());
        if (decision.allowed()) {
            return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(new AccessConfirmation("AUTORIZADO"));
        }
        HttpStatus status = decision.reasonCode() == POLICY_UNAVAILABLE
                ? HttpStatus.SERVICE_UNAVAILABLE : HttpStatus.FORBIDDEN;
        return ResponseEntity.status(status).cacheControl(CacheControl.noStore()).build();
    }

    @GetMapping("/api/v1/causas/reservadas/contenido/verificacion")
    ResponseEntity<Void> verifyDocument(Authentication authentication,
            @RequestParam(name = "rit", defaultValue = "") String input) {
        var rit = Rit.normalize(input);
        if (rit.isEmpty()) {
            return ResponseEntity.badRequest().cacheControl(CacheControl.noStore()).build();
        }

        HttpStatus status = switch (documents.verify(authentication, rit.orElseThrow())) {
            case VERIFIED -> HttpStatus.NO_CONTENT;
            case DENIED -> HttpStatus.FORBIDDEN;
            case MISSING -> HttpStatus.NOT_FOUND;
            case UNAVAILABLE -> HttpStatus.SERVICE_UNAVAILABLE;
        };
        return ResponseEntity.status(status).cacheControl(CacheControl.noStore()).build();
    }

    @GetMapping("/api/v1/causas/reservadas/contenido")
    ResponseEntity<byte[]> deliverDocument(Authentication authentication, HttpServletRequest request,
            @RequestParam(name = "rit", defaultValue = "") String input) {
        return deliverDocument(authentication, request, input, false);
    }

    @GetMapping("/api/v1/simulacion/excepcional/contenido")
    ResponseEntity<byte[]> deliverExceptional(Authentication authentication, HttpServletRequest request,
            @RequestParam(name = "rit", defaultValue = "") String input) {
        return deliverDocument(authentication, request, input, true);
    }

    @GetMapping("/api/v1/simulacion")
    ResponseEntity<SimulationFixture> simulation(Authentication authentication) {
        try {
            if (!authorization.canSimulate(authentication)) {
                return ResponseEntity.status(HttpStatus.FORBIDDEN).cacheControl(CacheControl.noStore()).build();
            }
            return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                    .body(new SimulationFixture("SINTETICO", "Ejemplo de tramitación para soporte"));
        } catch (org.springframework.dao.DataAccessException unavailable) {
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).cacheControl(CacheControl.noStore()).build();
        }
    }

    private ResponseEntity<byte[]> deliverDocument(Authentication authentication, HttpServletRequest request, String input,
            boolean exceptional) {
        var rit = Rit.normalize(input);
        if (rit.isEmpty()) {
            return ResponseEntity.badRequest().cacheControl(CacheControl.noStore()).build();
        }

        var operation = exceptional ? DevicePossession.Operation.EXCEPCIONAL : DevicePossession.Operation.RESERVADO;
        if (!possession.consume(request.getSession(false), authentication.getName(), operation, rit.orElseThrow(),
                request.getHeader("X-Device-Proof"))) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).cacheControl(CacheControl.noStore()).build();
        }
        var delivery = documents.deliver(request, authentication, rit.orElseThrow(), exceptional);
        var response = ResponseEntity.status(switch (delivery.result()) {
            case VERIFIED -> HttpStatus.OK;
            case DENIED -> HttpStatus.FORBIDDEN;
            case MISSING -> HttpStatus.NOT_FOUND;
            case UNAVAILABLE -> HttpStatus.SERVICE_UNAVAILABLE;
        }).cacheControl(CacheControl.noStore());
        if (delivery.result() != ReservedDocumentVerification.Result.VERIFIED) {
            return response.build();
        }
        return response.contentType(MediaType.APPLICATION_OCTET_STREAM)
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"documento-sintetico.txt\"")
                .body(delivery.plaintext());
    }

    record AccessConfirmation(String resultado) {}
    record SimulationFixture(String modo, String ejemplo) {}
}
