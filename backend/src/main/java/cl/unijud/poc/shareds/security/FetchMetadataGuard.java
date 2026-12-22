package cl.unijud.poc.shareds.security;

import java.io.IOException;
import java.util.Set;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.web.filter.OncePerRequestFilter;

final class FetchMetadataGuard extends OncePerRequestFilter {
    static final Set<String> EXPORTS = Set.of(
            "/api/v1/causas/reservadas/contenido",
            "/api/v1/causas/reservadas/version-documental",
            "/api/v1/simulacion/excepcional/contenido",
            "/api/v1/auditoria/eventos");

    /**
     * Propósito: aplicar la guarda de metadatos solo a las exportaciones GET listadas.
     * Detalle: omite el filtro si el método no es GET o la ruta no está en el conjunto de exportaciones.
     * Observación: las demás rutas no pasan por esta comprobación de origen.
     */
    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return !"GET".equals(request.getMethod()) || !EXPORTS.contains(request.getServletPath());
    }

    /**
     * Propósito: impedir que una exportación salga de un fetch que no sea del mismo origen.
     * Detalle: si sameOriginFetch falla, responde 403 con Cache-Control no-store; si pasa, continúa la cadena.
     * Observación: no autentica; solo exige las cabeceras Fetch Metadata esperadas.
     */
    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        if (!sameOriginFetch(request)) {
            response.setHeader(HttpHeaders.CACHE_CONTROL, "no-store");
            response.setStatus(HttpStatus.FORBIDDEN.value());
            return;
        }
        chain.doFilter(request, response);
    }

    /**
     * Propósito: reconocer un fetch de API del mismo origen.
     * Detalle: exige Sec-Fetch-Site same-origin, modo cors o same-origin, y destino empty.
     * Observación: cabeceras ausentes o distintas cierran en falso.
     */
    private static boolean sameOriginFetch(HttpServletRequest request) {
        String mode = request.getHeader("Sec-Fetch-Mode");
        return "same-origin".equals(request.getHeader("Sec-Fetch-Site"))
                && ("cors".equals(mode) || "same-origin".equals(mode))
                && "empty".equals(request.getHeader("Sec-Fetch-Dest"));
    }
}
