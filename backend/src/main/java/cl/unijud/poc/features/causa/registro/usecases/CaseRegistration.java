package cl.unijud.poc.features.causa.registro.usecases;

import java.util.Map;
import java.util.UUID;

import cl.unijud.poc.features.causa.PublicCase;
import cl.unijud.poc.features.causa.registro.RitOccupiedException;
import cl.unijud.poc.features.causa.registro.repositories.CaseRegistrationRepository;
import cl.unijud.poc.features.causa.registro.repositories.CaseRegistrationRepository.Assignment;
import cl.unijud.poc.shareds.audit.AuditTrail;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

@Service
public class CaseRegistration {
    static final String PUBLIC_POLICY = "UC-08-v1";
    static final String RESERVED_POLICY = "UC-09-v1";
    private static final Map<String, Court> COURTS = Map.of(
            "CIVIL-01", new Court("CIVIL-01", "Civil", "Tribunal civil de prueba"),
            "LABORAL-01", new Court("LABORAL-01", "Laboral", "Tribunal laboral de prueba"));

    private final CaseRegistrationRepository cases;
    private final AuditTrail audit;
    private final TransactionTemplate transactions;

    public CaseRegistration(CaseRegistrationRepository cases, AuditTrail audit, PlatformTransactionManager manager) {
        this.cases = cases;
        this.audit = audit;
        this.transactions = new TransactionTemplate(manager);
    }

    public PublicCase createPublic(HttpServletRequest request, Authentication authentication, String rit, String estado) {
        return transactions.execute(status -> {
            Court court = courtOf(authentication.getName(), "CONSULTA");
            occupy(rit);
            cases.insertPublic(rit, court.procedure(), court.name(), estado);
            confirm(request, authentication, AuditTrail.Action.PUBLIC_CASE_CREATED, rit, PUBLIC_POLICY);
            return new PublicCase(rit, court.procedure(), court.name(), estado);
        });
    }

    public ReservedCase createReserved(HttpServletRequest request, Authentication authentication, String rit) {
        return transactions.execute(status -> {
            Court court = courtOf(authentication.getName(), "LECTOR_RESERVADO");
            occupy(rit);
            cases.insertReserved(rit, court.id());
            confirm(request, authentication, AuditTrail.Action.RESERVED_CASE_CREATED, rit, RESERVED_POLICY);
            return new ReservedCase(rit, "RESERVADA");
        });
    }

    private Court courtOf(String username, String role) {
        Assignment assignment = cases.assignment(username).orElse(null);
        if (assignment == null || !role.equals(assignment.role())) {
            throw denied();
        }
        Court court = COURTS.get(assignment.tribunal());
        if (court == null) {
            throw new DataAccessResourceFailureException("Tribunal de la cuenta sin catálogo de alta.");
        }
        return court;
    }

    private void occupy(String rit) {
        try {
            if (cases.countRit(rit) > 0) {
                throw new RitOccupiedException();
            }
            cases.insertRit(rit);
        } catch (DuplicateKeyException occupied) {
            throw new RitOccupiedException();
        }
    }

    private void confirm(HttpServletRequest request, Authentication authentication, AuditTrail.Action action, String rit,
            String policy) {
        if (!audit.record(request, authentication, action, rit, AuditTrail.Outcome.COMPLETED, UUID.randomUUID(), policy)) {
            throw new DataAccessResourceFailureException("No se pudo confirmar el alta de la causa.");
        }
    }

    private static AccessDeniedException denied() {
        return new AccessDeniedException("Alta de causa denegada.");
    }

    public record ReservedCase(String rit, String clasificacion) {}

    private record Court(String id, String procedure, String name) {}
}
