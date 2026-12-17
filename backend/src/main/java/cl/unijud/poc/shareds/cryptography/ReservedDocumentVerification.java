package cl.unijud.poc.shareds.cryptography;

import java.security.GeneralSecurityException;
import java.util.Arrays;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.dao.DataAccessException;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;

import cl.unijud.poc.shareds.audit.AuditTrail;
import cl.unijud.poc.shareds.authorization.ReservedCaseAuthorization;
import cl.unijud.poc.shareds.authorization.ReservedCaseAuthorization.Action;

import static cl.unijud.poc.shareds.audit.AuditTrail.Action.RESERVED_CONTENT_ACCESS;
import static cl.unijud.poc.shareds.authorization.ReservedCaseAuthorization.Action.READ_RESTRICTED_DOCUMENT;
import static cl.unijud.poc.shareds.authorization.ReservedCaseAuthorization.Action.VERIFY_RESTRICTED_DOCUMENT;
import static cl.unijud.poc.shareds.authorization.ReservedCaseAuthorization.Reason.POLICY_UNAVAILABLE;

@Service
public class ReservedDocumentVerification {
    private final ReservedCaseAuthorization authorization;
    private final ReservedDocumentStore store;
    private final EnvelopeCrypto crypto;
    private final AuditTrail audit;

    /**
     * Propósito: preparar la verificación y entrega de documentos reservados.
     * Detalle: recibe autorización, persistencia, cifrado y auditoría para ordenar decisión, autenticación y liberación.
     * Observación: el constructor no abre sobres ni consulta contenido.
     */
    ReservedDocumentVerification(ReservedCaseAuthorization authorization, ReservedDocumentStore store, EnvelopeCrypto crypto,
            AuditTrail audit) {
        this.authorization = authorization;
        this.store = store;
        this.crypto = crypto;
        this.audit = audit;
    }

    /**
     * Propósito: comprobar autorización e integridad de un documento sin entregar plaintext.
     * Detalle: abre temporalmente el sobre tras la decisión, limpia los bytes y devuelve solo el resultado funcional.
     * Observación: la verificación puede autenticar contenido, pero no sustituye la auditoría de una entrega.
     */
    public Result verify(Authentication authentication, String rit) {
        var opened = open(authentication, VERIFY_RESTRICTED_DOCUMENT, rit);
        if (opened.plaintext() != null) {
            Arrays.fill(opened.plaintext(), (byte) 0);
        }
        return opened.result();
    }

    /**
     * Propósito: entregar contenido reservado o excepcional únicamente tras autorización y auditoría durable.
     * Detalle: evalúa política, abre el documento, registra el evento antes de devolver bytes y limpia copias temporales.
     * Observación: cualquier fallo de autorización, auditoría, clave o integridad devuelve entrega vacía.
     */
    public Delivery deliver(HttpServletRequest request, Authentication authentication, String rit, boolean exceptional) {
        var opened = open(authentication, exceptional ? Action.SIMULATE_EXCEPTIONAL_CONTENT : READ_RESTRICTED_DOCUMENT, rit);
        var auditAction = exceptional ? AuditTrail.Action.SIMULATION_ACCESS : RESERVED_CONTENT_ACCESS;
        var decision = opened.decision();
        if (opened.result() != Result.VERIFIED) {
            var outcome = opened.result() == Result.DENIED ? AuditTrail.Outcome.DENIED : AuditTrail.Outcome.UNAVAILABLE;
            audit.record(request, authentication, auditAction, rit, outcome, decision.decisionId(), decision.policyVersion());
            return new Delivery(opened.result(), null);
        }

        boolean committed = false;
        try {
            committed = audit.record(request, authentication, auditAction, rit,
                    AuditTrail.Outcome.RELEASE_AUTHORIZED, decision.decisionId(), decision.policyVersion());
            return committed ? new Delivery(Result.VERIFIED, opened.plaintext()) : new Delivery(Result.UNAVAILABLE, null);
        } finally {
            if (!committed) {
                Arrays.fill(opened.plaintext(), (byte) 0);
            }
        }
    }

    private Opened open(Authentication authentication, Action action, String rit) {
        var decision = authorization.evaluate(authentication, action, rit);
        if (!decision.allowed()) {
            var result = decision.reasonCode() == POLICY_UNAVAILABLE ? Result.UNAVAILABLE : Result.DENIED;
            return new Opened(result, decision, null);
        }

        try {
            var document = store.latest(rit);
            if (document.isEmpty()) {
                return new Opened(Result.MISSING, decision, null);
            }
            var stored = document.orElseThrow();
            byte[] plaintext = crypto.decrypt(rit, stored.contentVersion(), stored.envelope());
            return new Opened(Result.VERIFIED, decision, plaintext);
        } catch (DataAccessException | GeneralSecurityException failure) {
            return new Opened(Result.UNAVAILABLE, decision, null);
        }
    }

    public enum Result { VERIFIED, DENIED, MISSING, UNAVAILABLE }

    public record Delivery(Result result, byte[] plaintext) {}

    private record Opened(Result result, ReservedCaseAuthorization.Decision decision, byte[] plaintext) {}
}
