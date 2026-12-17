package cl.unijud.poc.shareds.authorization;

import java.time.Clock;
import java.util.UUID;

import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.authentication.AuthenticationTrustResolver;
import org.springframework.security.authentication.AuthenticationTrustResolverImpl;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;

@Service
public class ReservedCaseAuthorization implements AuthorizationPep {
    static final String POLICY_VERSION = "UC-06-v1";
    private final AuthenticationTrustResolver trustResolver = new AuthenticationTrustResolverImpl();
    private final JdbcClient jdbc;
    private final DelegationStore delegations;
    private final Clock clock;

    /**
     * Propósito: preparar el evaluador de autorización de causas reservadas.
     * Detalle: recibe acceso SQL, grants y reloj UTC para reevaluar cada solicitud con contexto actual.
     * Observación: no cachea decisiones ni perfiles.
     */
    ReservedCaseAuthorization(JdbcClient jdbc, DelegationStore delegations, Clock clock) {
        this.jdbc = jdbc;
        this.delegations = delegations;
        this.clock = clock;
    }

    /**
     * Propósito: decidir si una identidad puede ejecutar una acción sobre un RIT reservado.
     * Detalle: valida sesión, carga rol, tribunal y clasificación, evalúa denegaciones y grants vigentes y devuelve razón y decisión.
     * Observación: una falla de base se convierte en POLICY_UNAVAILABLE y nunca en permiso.
     */
    public Decision evaluate(Authentication context, Action action, String rit) {
        if (action == Action.SIMULATE_EXCEPTIONAL_CONTENT && trustResolver.isAuthenticated(context)) {
            try {
                for (String grantor : delegations.activeGrantors(context.getName(), rit, clock.instant(), true)) {
                    if (canGrantException(grantor, context.getName(), rit)) {
                        return decision(Reason.DELEGATED);
                    }
                }
                return decision(Reason.ROLE_DENIED);
            } catch (DataAccessException unavailable) {
                return decision(Reason.POLICY_UNAVAILABLE);
            }
        }
        if (!trustResolver.isAuthenticated(context)
                || (action != Action.READ_RESTRICTED_CASE && action != Action.VERIFY_RESTRICTED_DOCUMENT
                        && action != Action.READ_RESTRICTED_DOCUMENT)) {
            return decision(Reason.INVALID_CONTEXT);
        }

        try {
            var attributes = jdbc.sql("""
                            SELECT p.rol, p.tribunal_id AS tribunal_usuario,
                                   c.tribunal_id AS tribunal_causa, c.clasificacion
                            FROM perfil_judicial p CROSS JOIN causa_restringida c
                            WHERE p.usuario = :usuario AND c.rit = :rit
                            """)
                    .param("usuario", context.getName())
                    .param("rit", rit)
                    .query((row, index) -> new Attributes(row.getString("rol"), row.getString("tribunal_usuario"),
                            row.getString("tribunal_causa"), row.getString("clasificacion")))
                    .optional();
            if (attributes.isEmpty()) {
                return decision(Reason.SCOPE_UNRESOLVED);
            }
            var current = attributes.orElseThrow();
            var base = evaluateAttributes(current);
            if (base != Reason.ROLE_DENIED || !"CONSULTA".equals(current.role())) {
                return decision(base);
            }
            var grantors = delegations.activeGrantors(context.getName(), rit, clock.instant(), false);
            if (grantors.isEmpty()) {
                return decision(base);
            }
            boolean valid = jdbc.sql("""
                            SELECT COUNT(*) FROM perfil_judicial p JOIN causa_restringida c ON p.tribunal_id = c.tribunal_id
                                JOIN perfil_judicial b ON b.tribunal_id = c.tribunal_id
                                WHERE c.rit = :rit AND c.clasificacion IN ('RESERVADA', 'SENSIBLE')
                                  AND p.rol = 'LECTOR_RESERVADO' AND p.usuario IN (:grantors)
                                  AND b.usuario = :beneficiary AND b.rol = 'CONSULTA'
                            """).param("rit", rit).param("grantors", grantors).param("beneficiary", context.getName())
                    .query(Long.class).single() > 0;
            return decision(valid ? Reason.DELEGATED : base);
        } catch (DataAccessException unavailable) {
            return decision(Reason.POLICY_UNAVAILABLE);
        }
    }

    /**
     * Adapta el PEP común al evaluador de causas reservadas.
     *
     * @param subject sujeto de la solicitud
     * @param action código de acción del endpoint
     * @param resource RIT normalizado por el controlador
     * @param context contexto derivado; se conserva para trazabilidad futura
     * @return decisión uniforme del evaluador reservado
     */
    @Override
    public PepDecision decide(Authentication subject, String action, String resource,
            java.util.Map<String, String> context) {
        Action requested;
        try {
            requested = Action.valueOf(action);
        } catch (IllegalArgumentException | NullPointerException invalidAction) {
            return new PepDecision(false, Reason.INVALID_CONTEXT.name(), POLICY_VERSION, UUID.randomUUID());
        }
        Decision decision = evaluate(subject, requested, resource);
        return new PepDecision(decision.allowed(), decision.reasonCode().name(), decision.policyVersion(), decision.decisionId());
    }

    /**
     * Propósito: comprobar si una sesión puede usar la simulación sintética.
     * Detalle: exige autenticación y consulta el rol SOPORTE del perfil de simulación.
     * Observación: la simulación no concede lectura de contenido real.
     */
    public boolean canSimulate(Authentication context) {
        return trustResolver.isAuthenticated(context) && jdbc.sql("""
                SELECT EXISTS (SELECT 1 FROM perfil_simulacion WHERE usuario = :user AND rol = 'SOPORTE')
                """).param("user", context.getName()).query(Boolean.class).single();
    }

    /**
     * Propósito: validar la autoridad administrativa para un acceso excepcional.
     * Detalle: rechaza autoasignación y exige tribunal, clasificación, rol ADMIN_PERMISOS y beneficiario SOPORTE compatibles.
     * Observación: la decisión se consulta nuevamente al crear el grant.
     */
    boolean canGrantException(String actor, String beneficiary, String rit) {
        return !actor.equals(beneficiary) && jdbc.sql("""
                SELECT EXISTS (SELECT 1 FROM causa_restringida c
                    JOIN perfil_simulacion a ON a.tribunal_id = c.tribunal_id
                    JOIN perfil_simulacion b ON b.tribunal_id = c.tribunal_id
                    WHERE c.rit = :rit AND c.clasificacion IN ('RESERVADA', 'SENSIBLE')
                      AND a.usuario = :actor AND a.rol = 'ADMIN_PERMISOS'
                      AND b.usuario = :beneficiary AND b.rol = 'SOPORTE')
                """).param("rit", rit).param("actor", actor).param("beneficiary", beneficiary).query(Boolean.class).single();
    }

    /**
     * Propósito: validar una delegación ordinaria de lectura reservada.
     * Detalle: rechaza autoasignación y exige lector reservado, beneficiario consulta y mismo tribunal para una causa protegida.
     * Observación: no crea el grant ni sustituye la reevaluación durante la lectura.
     */
    boolean canDelegate(String grantor, String beneficiary, String rit) {
        if (grantor.equals(beneficiary)) {
            return false;
        }
        return jdbc.sql("""
                        SELECT EXISTS (SELECT 1 FROM causa_restringida c
                            JOIN perfil_judicial p ON p.tribunal_id = c.tribunal_id
                            JOIN perfil_judicial b ON b.tribunal_id = c.tribunal_id
                            WHERE c.rit = :rit AND c.clasificacion IN ('RESERVADA', 'SENSIBLE')
                              AND p.usuario = :grantor AND p.rol = 'LECTOR_RESERVADO'
                              AND b.usuario = :beneficiary AND b.rol = 'CONSULTA')
                        """).param("rit", rit).param("grantor", grantor).param("beneficiary", beneficiary)
                .query(Boolean.class).single();
    }

    /**
     * Propósito: evaluar los atributos base de una causa y su actor.
     * Detalle: valida clasificación, coincidencia de tribunal y rol, devolviendo la primera razón de denegación aplicable.
     * Observación: no considera grants; estos se evalúan en el método principal.
     */
    private static Reason evaluateAttributes(Attributes attributes) {
        if (!"RESERVADA".equals(attributes.classification()) && !"SENSIBLE".equals(attributes.classification())) {
            return Reason.SCOPE_UNRESOLVED;
        }
        if (!attributes.userCourt().equals(attributes.caseCourt())) {
            return Reason.COURT_MISMATCH;
        }
        if (!"LECTOR_RESERVADO".equals(attributes.role())) {
            return Reason.ROLE_DENIED;
        }
        return Reason.ALLOWED;
    }

    /**
     * Propósito: construir una decisión uniforme a partir de su razón.
     * Detalle: marca permitido solo ALLOWED o DELEGATED y genera versión de política e identificador único.
     * Observación: cada evaluación recibe un decisionId nuevo para correlación forense.
     */
    private static Decision decision(Reason reason) {
        return new Decision(reason == Reason.ALLOWED || reason == Reason.DELEGATED, reason, POLICY_VERSION, UUID.randomUUID());
    }

    public enum Action { READ_RESTRICTED_CASE, VERIFY_RESTRICTED_DOCUMENT, READ_RESTRICTED_DOCUMENT, SIMULATE_EXCEPTIONAL_CONTENT }

    public enum Reason { ALLOWED, DELEGATED, INVALID_CONTEXT, SCOPE_UNRESOLVED, COURT_MISMATCH, ROLE_DENIED, POLICY_UNAVAILABLE }

    public record Decision(boolean allowed, Reason reasonCode, String policyVersion, UUID decisionId) {}

    private record Attributes(String role, String userCourt, String caseCourt, String classification) {}
}
