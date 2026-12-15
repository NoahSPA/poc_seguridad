package cl.unijud.poc.shareds.authorization;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;

import cl.unijud.poc.shareds.audit.AuditStorage;
import cl.unijud.poc.shareds.audit.AuditTrail;

@Service
public class DelegationService {
    private final ReservedCaseAuthorization authorization;
    private final AuditStorage storage;
    private final AuditTrail audit;
    private final DelegationStore delegates;
    private final Clock clock;

    DelegationService(ReservedCaseAuthorization authorization, AuditStorage storage, AuditTrail audit,
            DelegationStore delegates, Clock clock) {
        this.authorization = authorization;
        this.storage = storage;
        this.audit = audit;
        this.delegates = delegates;
        this.clock = clock;
    }

    public Receipt create(HttpServletRequest request, Authentication authentication, String rit, String beneficiary,
            Duration duration, String reason, String ticket, boolean exceptional) {
        String actor = authentication.getName();
        if (exceptional ? ticket == null || ticket.isBlank() || !authorization.canGrantException(actor, beneficiary, rit)
                : !authorization.canDelegate(actor, beneficiary, rit)) {
            throw denied();
        }
        return storage.atomically(() -> {
            Instant now = clock.instant();
            var grant = new DelegationStore.Grant(UUID.randomUUID(), actor, beneficiary, rit, now, now.plus(duration), reason, ticket, exceptional);
            delegates.insert(grant);
            record(request, authentication, grant, exceptional ? AuditTrail.Action.EXCEPTIONAL_ACCESS_GRANTED : AuditTrail.Action.GRANT_CREATED);
            return new Receipt(grant.id(), grant.rit(), grant.beneficiary(), grant.startsAt(), grant.expiresAt());
        });
    }

    public void revoke(HttpServletRequest request, Authentication authentication, UUID id) {
        String actor = authentication.getName();
        try {
            storage.atomically(() -> {
                var grant = delegates.findOwned(id, actor).orElseThrow(DelegationService::denied);
                if (!delegates.revoked(id)) {
                    delegates.revoke(id, actor, clock.instant());
                    record(request, authentication, grant, AuditTrail.Action.GRANT_REVOKED);
                }
                return null;
            });
        } catch (DuplicateKeyException concurrentRevocation) {
            if (delegates.findOwned(id, actor).isEmpty() || !delegates.revoked(id)) {
                throw concurrentRevocation;
            }
        }
    }

    private void record(HttpServletRequest request, Authentication authentication, DelegationStore.Grant grant, AuditTrail.Action action) {
        if (!audit.record(request, authentication, action, grant.rit(), AuditTrail.Outcome.COMPLETED, UUID.randomUUID(),
                ReservedCaseAuthorization.POLICY_VERSION, grant.id())) {
            throw new DataAccessResourceFailureException("No se pudo confirmar el evento de la delegación.");
        }
    }

    private static AccessDeniedException denied() {
        return new AccessDeniedException("Operación de delegación denegada.");
    }

    public record Receipt(UUID id, String rit, String beneficiario, Instant inicio, Instant expira) {}
}
