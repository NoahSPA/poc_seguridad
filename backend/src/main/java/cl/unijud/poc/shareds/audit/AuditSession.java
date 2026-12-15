package cl.unijud.poc.shareds.audit;

import java.util.UUID;

import jakarta.servlet.http.HttpSession;

public final class AuditSession {
    static final String REFERENCE = AuditSession.class.getName() + ".reference";

    private AuditSession() {}

    public static void initialize(HttpSession session) {
        session.setAttribute(REFERENCE, UUID.randomUUID());
    }
}
