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

    /**
     * Propósito: preparar el caso de uso de altas con persistencia, auditoría y transacciones.
     * Detalle: recibe las dependencias y crea el adaptador transaccional que envolverá cada alta.
     * Observación: las operaciones solo se consideran completadas cuando el evento de auditoría confirma.
     */
    public CaseRegistration(CaseRegistrationRepository cases, AuditTrail audit, PlatformTransactionManager manager) {
        this.cases = cases;
        this.audit = audit;
        this.transactions = new TransactionTemplate(manager);
    }

    /**
     * Propósito: crear una causa pública sintética dentro del tribunal del actor.
     * Detalle: verifica el rol y tribunal, ocupa el RIT, inserta la causa, confirma auditoría y devuelve el DTO creado.
     * Observación: cualquier fallo de ocupación, autorización o auditoría revierte la transacción.
     */
    public PublicCase createPublic(HttpServletRequest request, Authentication authentication, String rit, String estado) {
        return transactions.execute(status -> {
            Court court = courtOf(authentication.getName(), "CONSULTA");
            occupy(rit);
            cases.insertPublic(rit, court.procedure(), court.name(), estado);
            confirm(request, authentication, AuditTrail.Action.PUBLIC_CASE_CREATED, rit, PUBLIC_POLICY);
            return new PublicCase(rit, court.procedure(), court.name(), estado);
        });
    }

    /**
     * Propósito: crear una causa reservada sintética para el tribunal autorizado.
     * Detalle: resuelve el perfil LECTOR_RESERVADO, ocupa el RIT, inserta la causa y confirma el evento antes de devolverla.
     * Observación: no permite que el cliente elija tribunal o clasificación.
     */
    public ReservedCase createReserved(HttpServletRequest request, Authentication authentication, String rit) {
        return transactions.execute(status -> {
            Court court = courtOf(authentication.getName(), "LECTOR_RESERVADO");
            occupy(rit);
            cases.insertReserved(rit, court.id());
            confirm(request, authentication, AuditTrail.Action.RESERVED_CASE_CREATED, rit, RESERVED_POLICY);
            return new ReservedCase(rit, "RESERVADA");
        });
    }

    /**
     * Propósito: resolver el tribunal permitido para un alta según usuario y rol.
     * Detalle: consulta la asignación judicial, exige el rol solicitado y traduce el código a un tribunal sintético conocido.
     * Observación: una asignación sin catálogo se trata como indisponibilidad, no como tribunal por defecto.
     */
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

    /**
     * Propósito: reservar un RIT de forma segura frente a altas concurrentes.
     * Detalle: consulta la ocupación, inserta la clave y convierte duplicados de base en RitOccupiedException.
     * Observación: la restricción de base sigue siendo la autoridad final frente a carreras.
     */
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

    /**
     * Propósito: confirmar en la bitácora el alta de una causa antes de cerrar la transacción.
     * Detalle: registra la acción con política y correlación; si no obtiene confirmación lanza una indisponibilidad.
     * Observación: no registra contenido reservado ni credenciales.
     */
    private void confirm(HttpServletRequest request, Authentication authentication, AuditTrail.Action action, String rit,
            String policy) {
        if (!audit.record(request, authentication, action, rit, AuditTrail.Outcome.COMPLETED, UUID.randomUUID(), policy)) {
            throw new DataAccessResourceFailureException("No se pudo confirmar el alta de la causa.");
        }
    }

    /**
     * Propósito: construir la denegación uniforme para perfiles sin autoridad de alta.
     * Detalle: crea una excepción Spring Security con mensaje mínimo para el controlador.
     * Observación: el mensaje no incluye usuario, RIT ni tribunal.
     */
    private static AccessDeniedException denied() {
        return new AccessDeniedException("Alta de causa denegada.");
    }

    public record ReservedCase(String rit, String clasificacion) {}

    private record Court(String id, String procedure, String name) {}
}
