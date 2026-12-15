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

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return !"GET".equals(request.getMethod()) || !EXPORTS.contains(request.getServletPath());
    }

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

    private static boolean sameOriginFetch(HttpServletRequest request) {
        String mode = request.getHeader("Sec-Fetch-Mode");
        return "same-origin".equals(request.getHeader("Sec-Fetch-Site"))
                && ("cors".equals(mode) || "same-origin".equals(mode))
                && "empty".equals(request.getHeader("Sec-Fetch-Dest"));
    }
}
