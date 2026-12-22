package cl.unijud.poc.features.modelo;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Map;
import java.util.UUID;

import org.springframework.security.authentication.AuthenticationTrustResolver;
import org.springframework.security.authentication.AuthenticationTrustResolverImpl;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;

import cl.unijud.poc.shareds.authorization.AuthorizationPep;

/** PEP común del modelo: permiso vigente por solicitud; el alcance de objeto queda en el servicio. */
@Service
final class ModeloAuthorizationPep implements AuthorizationPep {
    private static final String POLICY_VERSION = "MODELO-PEP-v1";
    private final ModeloRepositorio repositorio;
    private final Clock reloj;
    private final AuthenticationTrustResolver trust = new AuthenticationTrustResolverImpl();

    /**
     * Propósito: decidir el permiso base del modelo con la identidad vigente.
     * Detalle: guarda el repositorio y el reloj que usará cada decisión.
     * Observación: no cachea permisos. Cada llamada vuelve a leer la identidad.
     */
    ModeloAuthorizationPep(ModeloRepositorio repositorio, Clock reloj) {
        this.repositorio = repositorio;
        this.reloj = reloj;
    }

    /**
     * Propósito: autorizar o negar una acción según el permiso abierto de la cuenta.
     * Detalle: si el sujeto no está autenticado o faltan acción o recurso, niega. Si la identidad existe y contiene el código de la acción, permite. Un fallo de lectura niega.
     * Observación: no evalúa tribunal, DENY ni clasificación. Esos recortes quedan en el servicio.
     */
    @Override
    public PepDecision decide(Authentication subject, String action, String resource, Map<String, String> context) {
        UUID decisionId = UUID.randomUUID();
        if (!trust.isAuthenticated(subject) || action == null || resource == null) {
            return new PepDecision(false, "INVALID_CONTEXT", POLICY_VERSION, decisionId);
        }
        try {
            boolean allowed = repositorio.identidad(subject.getName(), OffsetDateTime.ofInstant(reloj.instant(), ZoneOffset.UTC))
                    .map(identity -> identity.permisos().contains(action)).orElse(false);
            return new PepDecision(allowed, allowed ? "ALLOWED" : "PERMISSION_DENIED", POLICY_VERSION, decisionId);
        } catch (RuntimeException unavailable) {
            return new PepDecision(false, "POLICY_UNAVAILABLE", POLICY_VERSION, decisionId);
        }
    }
}
