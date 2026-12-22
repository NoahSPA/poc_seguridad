package cl.unijud.poc.shareds.audit;

import java.util.UUID;

import jakarta.servlet.http.HttpSession;

public final class AuditSession {
    static final String REFERENCE = AuditSession.class.getName() + ".reference";

    /**
     * Propósito: impedir instancias de una utilidad de referencia de sesión.
     * Detalle: mantiene el constructor inaccesible para que solo se use initialize.
     * Observación: la clase no mantiene estado propio.
     */
    private AuditSession() {}

    /**
     * Propósito: asociar a la sesión HTTP una referencia opaca para la bitácora.
     * Detalle: genera un UUID nuevo y lo guarda como atributo de la sesión.
     * Observación: no persiste la referencia fuera de la sesión; una sesión nula provoca fallo inmediato.
     */
    public static void initialize(HttpSession session) {
        session.setAttribute(REFERENCE, UUID.randomUUID());
    }
}
