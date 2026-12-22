package cl.unijud.poc.shareds.security;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

import jakarta.servlet.http.HttpSession;

public final class AccountSessions {
    private final ConcurrentHashMap<String, Set<HttpSession>> sessions = new ConcurrentHashMap<>();

    /**
     * Propósito: asociar una sesión recién autenticada con la cuenta que ingresó.
     * Detalle: crea el conjunto de la cuenta si falta y añade la sesión HTTP.
     * Observación: no invalida sesiones previas de la misma cuenta.
     */
    void register(String username, HttpSession session) {
        sessions.computeIfAbsent(username, key -> ConcurrentHashMap.newKeySet()).add(session);
    }

    /**
     * Propósito: cerrar todas las sesiones conocidas de una cuenta.
     * Detalle: retira el conjunto de la cuenta e invalida cada sesión, ignorando las que ya estaban cerradas.
     * Observación: si la cuenta no tenía sesiones registradas no hace nada. El índice vive solo en memoria.
     */
    public void revoke(String username) {
        Set<HttpSession> owned = sessions.remove(username);
        if (owned == null) {
            return;
        }
        for (HttpSession session : owned) {
            try {
                session.invalidate();
            } catch (IllegalStateException alreadyInvalidated) {
                // La sesión ya fue cerrada.
            }
        }
    }
}
