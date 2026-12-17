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
     * Evalúa una solicitud completa contra la política vigente.
     *
     * @param subject identidad autenticada de la solicitud
     * @param action acción que se intenta ejecutar
     * @param resource referencia del recurso, normalizada por el servidor
     * @param context atributos derivados del servidor, nunca autoridad del cliente
     * @return decisión con resultado, razón, versión e identificador único
     */
    PepDecision decide(Authentication subject, String action, String resource, Map<String, String> context);

    /** Resultado uniforme de una decisión PEP. */
    record PepDecision(boolean allowed, String reasonCode, String policyVersion, UUID decisionId) {
    }
}
