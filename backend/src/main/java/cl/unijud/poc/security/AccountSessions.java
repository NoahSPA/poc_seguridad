package cl.unijud.poc.security;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

import jakarta.servlet.http.HttpSession;

final class AccountSessions {
    private final ConcurrentHashMap<String, Set<HttpSession>> sessions = new ConcurrentHashMap<>();

    void register(String username, HttpSession session) {
        sessions.computeIfAbsent(username, key -> ConcurrentHashMap.newKeySet()).add(session);
    }

    void revoke(String username) {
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
