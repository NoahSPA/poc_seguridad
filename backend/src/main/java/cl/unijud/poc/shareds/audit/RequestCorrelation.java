package cl.unijud.poc.shareds.audit;

import java.io.IOException;
import java.util.UUID;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.MDC;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
class RequestCorrelation extends OncePerRequestFilter {
    static final String REQUEST_ID = RequestCorrelation.class.getName() + ".id";

    /**
     * Propósito: correlacionar cada solicitud con un identificador único de extremo a extremo.
     * Detalle: genera un UUID, lo deja en el atributo de la petición y en la cabecera de respuesta, lo publica en el MDC y continúa la cadena.
     * Observación: el identificador del MDC se retira al salir; no reutiliza un valor enviado por el cliente.
     */
    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        UUID id = UUID.randomUUID();
        request.setAttribute(REQUEST_ID, id);
        response.setHeader("X-Request-ID", id.toString());
        try (var ignored = MDC.putCloseable("requestId", id.toString())) {
            chain.doFilter(request, response);
        }
    }
}
