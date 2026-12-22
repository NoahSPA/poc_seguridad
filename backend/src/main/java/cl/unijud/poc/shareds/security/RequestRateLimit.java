package cl.unijud.poc.shareds.security;

import java.io.IOException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.web.filter.OncePerRequestFilter;

final class RequestRateLimit extends OncePerRequestFilter {
    private static final Duration WINDOW = Duration.ofMinutes(1);
    private final Clock clock;
    private final int maxAttempts;
    private final String method;
    private final String path;
    private final Deque<Instant> attempts = new ArrayDeque<>();

    /**
     * Propósito: limitar intentos sobre un método y una ruta concretos.
     * Detalle: rechaza un máximo menor que uno y guarda reloj, tope, método y ruta.
     * Observación: el contador es por instancia de filtro, no por cuenta ni por IP.
     */
    RequestRateLimit(Clock clock, int maxAttempts, String method, String path) {
        if (maxAttempts < 1) {
            throw new IllegalArgumentException("El límite de intentos debe ser positivo.");
        }
        this.clock = clock;
        this.maxAttempts = maxAttempts;
        this.method = method;
        this.path = path;
    }

    /**
     * Propósito: aplicar el límite solo a la combinación de método y ruta configurada.
     * Detalle: omite el filtro cuando el método o la ruta de servlet no coinciden.
     * Observación: no interpreta parámetros de consulta ni el cuerpo.
     */
    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return !method.equals(request.getMethod()) || !path.equals(request.getServletPath());
    }

    /**
     * Propósito: cortar la petición cuando se agotó el cupo de la ventana.
     * Detalle: si admit rechaza, responde 429 con Retry-After de un minuto y no continúa; si admite, sigue la cadena.
     * Observación: el rechazo no autentica ni audita; solo limita la tasa.
     */
    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        if (!admit()) {
            response.setHeader(HttpHeaders.RETRY_AFTER, Long.toString(WINDOW.toSeconds()));
            response.setStatus(HttpStatus.TOO_MANY_REQUESTS.value());
            return;
        }
        chain.doFilter(request, response);
    }

    /**
     * Propósito: decidir si cabe un intento más dentro de la ventana de un minuto.
     * Detalle: descarta marcas vencidas y, si el cupo no está lleno, registra el instante actual y admite.
     * Observación: el conteo es global a esta instancia; no distingue clientes.
     */
    private synchronized boolean admit() {
        Instant now = clock.instant();
        Instant cutoff = now.minus(WINDOW);
        while (!attempts.isEmpty() && !attempts.peekFirst().isAfter(cutoff)) {
            attempts.removeFirst();
        }
        if (attempts.size() >= maxAttempts) {
            return false;
        }
        attempts.addLast(now);
        return true;
    }
}
