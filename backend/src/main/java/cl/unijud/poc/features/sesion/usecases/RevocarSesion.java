package cl.unijud.poc.features.sesion.usecases;

import cl.unijud.poc.features.sesion.repositories.AdminPermisosRepository;
import cl.unijud.poc.shareds.security.AccountSessions;
import org.springframework.dao.DataAccessException;
import org.springframework.stereotype.Service;

@Service
public class RevocarSesion {
    private final AdminPermisosRepository admins;
    private final AccountSessions sessions;

    /**
     * Propósito: preparar la revocación administrativa de sesiones.
     * Detalle: recibe el repositorio de administradores y el registro local de sesiones activas.
     * Observación: no revoca sesiones durante la construcción.
     */
    public RevocarSesion(AdminPermisosRepository admins, AccountSessions sessions) {
        this.admins = admins;
        this.sessions = sessions;
    }

    /**
     * Propósito: revocar las sesiones activas de una cuenta cuando el actor tiene autoridad.
     * Detalle: comprueba el permiso administrativo, traduce indisponibilidad a estado seguro y revoca el objetivo autorizado.
     * Observación: una cuenta sin autoridad no revela si el objetivo existe.
     */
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
