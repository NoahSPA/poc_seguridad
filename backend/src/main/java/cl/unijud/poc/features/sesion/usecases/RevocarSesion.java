package cl.unijud.poc.features.sesion.usecases;

import cl.unijud.poc.features.sesion.repositories.AdminPermisosRepository;
import cl.unijud.poc.shareds.security.AccountSessions;
import org.springframework.dao.DataAccessException;
import org.springframework.stereotype.Service;

@Service
public class RevocarSesion {
    private final AdminPermisosRepository admins;
    private final AccountSessions sessions;

    public RevocarSesion(AdminPermisosRepository admins, AccountSessions sessions) {
        this.admins = admins;
        this.sessions = sessions;
    }

    public Outcome execute(String actor, String target) {
        try {
            if (!admins.isAdmin(actor)) {
                return Outcome.FORBIDDEN;
            }
        } catch (DataAccessException unavailable) {
            return Outcome.UNAVAILABLE;
        }
        sessions.revoke(target);
        return Outcome.REVOKED;
    }

    public enum Outcome {
        REVOKED, FORBIDDEN, UNAVAILABLE
    }
}
