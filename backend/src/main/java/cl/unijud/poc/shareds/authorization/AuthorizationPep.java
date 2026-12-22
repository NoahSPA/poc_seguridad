package cl.unijud.poc.shareds.authorization;

import java.util.Map;
import java.util.UUID;

import org.springframework.security.core.Authentication;

/**
 * Punto de aplicación (PEP) común para las decisiones de autorización.
 *
 * <p>El PEP recibe el sujeto de Spring, una acción, un recurso y contexto
 * controlado por el servidor. La implementación debe reevaluar la política
 * vigente y devolver una decisión correlacionable; no debe aceptar permisos
 * enviados por el cliente ni cachear decisiones entre solicitudes.</p>
 */
public interface AuthorizationPep {

    /**
     * Propósito: reevaluar la política vigente antes de permitir una operación sobre un recurso.
     * Detalle: recibe el sujeto autenticado, la acción, el recurso normalizado y el contexto del servidor, y devuelve una decisión correlacionable.
     * Observación: no acepta permisos enviados por el cliente ni cachea la decisión entre solicitudes.
     */
    PepDecision decide(Authentication subject, String action, String resource, Map<String, String> context);

    /** Resultado uniforme de una decisión PEP. */
    record PepDecision(boolean allowed, String reasonCode, String policyVersion, UUID decisionId) {
    }
}
