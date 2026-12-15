package cl.unijud.poc.features.documento.controllers;

import java.io.IOException;

import cl.unijud.poc.shareds.causa.Rit;
import java.util.Arrays;
import java.util.UUID;

import cl.unijud.poc.shareds.audit.AuditTrail;
import cl.unijud.poc.shareds.authorization.ReservedCaseAuthorization;
import cl.unijud.poc.shareds.cryptography.transit.TransitDocumentStore;
import cl.unijud.poc.shareds.security.DevicePossession;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.dao.DataAccessException;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.TransactionException;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@ConditionalOnProperty(name = "unijud.transit.enabled", havingValue = "true")
class TransitDocumentController {
    static final String ROUTE = "/api/v1/causas/reservadas/version-documental";
    private final ReservedCaseAuthorization policy;
    private final DevicePossession possession;
    private final TransitDocumentStore store;
    private final AuditTrail audit;

    TransitDocumentController(ReservedCaseAuthorization policy, DevicePossession possession,
            TransitDocumentStore store, AuditTrail audit) {
        this.policy = policy;
        this.possession = possession;
        this.store = store;
        this.audit = audit;
    }

    @GetMapping(ROUTE)
    ResponseEntity<byte[]> read(Authentication actor, HttpServletRequest request, @RequestParam String rit,
            @RequestParam int version) {
        return access(actor, request, rit, version, null);
    }

    @PostMapping(value = ROUTE, consumes = MediaType.APPLICATION_OCTET_STREAM_VALUE)
    ResponseEntity<byte[]> write(Authentication actor, HttpServletRequest request, @RequestParam String rit,
            @RequestParam int version, @RequestHeader("Idempotency-Key") UUID key) {
        return access(actor, request, rit, version, key);
    }

    private ResponseEntity<byte[]> access(Authentication actor, HttpServletRequest request, String input, int version, UUID key) {
        var normalized = Rit.normalize(input);
        if (normalized.isEmpty() || version < 1) return status(400);
        String rit = normalized.get();
        boolean write = key != null;
        var operation = write ? DevicePossession.Operation.ESCRITURA_TRANSIT : DevicePossession.Operation.LECTURA_TRANSIT;
        var action = write ? AuditTrail.Action.RESERVED_CONTENT_WRITE : AuditTrail.Action.RESERVED_CONTENT_ACCESS;
        byte[] plain = null;
        try {
            var decision = policy.evaluate(actor, ReservedCaseAuthorization.Action.READ_RESTRICTED_DOCUMENT, rit);
            boolean permitted = decision.allowed() && (!write || decision.reasonCode() == ReservedCaseAuthorization.Reason.ALLOWED);
            if (!permitted || !possession.consume(request.getSession(false), actor.getName(), operation, rit,
                    request.getHeader("X-Device-Proof"))) {
                return denied(request, actor, action, rit, decision);
            }
            var binding = store.binding(rit);
            if (binding.isEmpty()) return status(404);
            var document = binding.get();
            if (write) {
                if (!actor.getName().equals(document.writer())) return denied(request, actor, action, rit, decision);
                if (request.getContentLengthLong() > TransitDocumentStore.MAX_BYTES) return status(413);
                plain = request.getInputStream().readNBytes(TransitDocumentStore.MAX_BYTES + 1);
                if (plain.length > TransitDocumentStore.MAX_BYTES) return status(413);
                if (plain.length == 0) return status(400);
                decision = policy.evaluate(actor, ReservedCaseAuthorization.Action.READ_RESTRICTED_DOCUMENT, rit);
                if (decision.reasonCode() != ReservedCaseAuthorization.Reason.ALLOWED) {
                    return denied(request, actor, action, rit, decision);
                }
                if (!audit.record(request, actor, action, rit, AuditTrail.Outcome.WRITE_AUTHORIZED,
                        decision.decisionId(), decision.policyVersion())) return status(503);
                boolean created = store.write(document.documentId(), version, key, decision.decisionId(), plain);
                return status(created ? 201 : 204);
            }
            var result = store.read(document.documentId(), version);
            if (result.isEmpty()) return status(404);
            plain = result.get();
            decision = policy.evaluate(actor, ReservedCaseAuthorization.Action.READ_RESTRICTED_DOCUMENT, rit);
            if (!decision.allowed()) return denied(request, actor, action, rit, decision);
            if (!audit.record(request, actor, action, rit, AuditTrail.Outcome.RELEASE_AUTHORIZED,
                    decision.decisionId(), decision.policyVersion())) return status(503);
            var response = ResponseEntity.ok().cacheControl(CacheControl.noStore())
                    .contentType(MediaType.APPLICATION_OCTET_STREAM).body(plain);
            plain = null;
            return response;
        } catch (TransitDocumentStore.Conflict conflict) {
            return status(409);
        } catch (DataAccessException | TransactionException | IllegalArgumentException | IllegalStateException | IOException unavailable) {
            return status(503);
        } finally {
            if (plain != null) Arrays.fill(plain, (byte) 0);
        }
    }

    private ResponseEntity<byte[]> denied(HttpServletRequest request, Authentication actor, AuditTrail.Action action,
            String rit, ReservedCaseAuthorization.Decision decision) {
        boolean unavailable = decision.reasonCode() == ReservedCaseAuthorization.Reason.POLICY_UNAVAILABLE;
        audit.record(request, actor, action, rit, unavailable ? AuditTrail.Outcome.UNAVAILABLE : AuditTrail.Outcome.DENIED,
                decision.decisionId(), decision.policyVersion());
        return status(unavailable ? 503 : 403);
    }

    private ResponseEntity<byte[]> status(int code) {
        return ResponseEntity.status(code).cacheControl(CacheControl.noStore()).build();
    }
}
