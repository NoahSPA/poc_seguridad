package cl.unijud.poc.shareds.audit;

import java.nio.charset.StandardCharsets;
import java.util.UUID;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * Auditoría transversal de operaciones del modelo. Los flujos que entregan
 * bytes reservados mantienen su auditoría previa a la respuesta y no pasan
 * por este registro para evitar duplicados.
 */
@Configuration
class AuditWebConfig implements WebMvcConfigurer {
    private final AuditTrail audit;

    /**
     * Propósito: conectar la auditoría transversal con el registro de la bitácora.
     * Detalle: guarda el servicio de auditoría que usará el interceptor.
     * Observación: no registra rutas por sí mismo; eso ocurre al añadir interceptores.
     */
    AuditWebConfig(AuditTrail audit) {
        this.audit = audit;
    }

    /**
     * Propósito: auditar al terminar las operaciones del modelo y la revocación de sesión.
     * Detalle: registra un interceptor que, tras completar la respuesta, clasifica la acción y el resultado HTTP y pide el asiento si hay autenticación.
     * Observación: omite la pesquisa, el contenido reservado y las rutas de autorización que ya auditan por su cuenta, para no duplicar el evento.
     */
    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(new HandlerInterceptor() {
            /**
             * Propósito: asentar el resultado de la operación cuando la respuesta ya salió.
             * Detalle: si la ruta tiene acción y no está excluida, y hay autenticación, traduce el código HTTP a resultado y registra el evento con un UUID derivado de la URI.
             * Observación: una petición anónima o una ruta sin acción no genera fila; el identificador de recurso no es el RIT.
             */
            @Override
            public void afterCompletion(HttpServletRequest request, HttpServletResponse response,
                    Object handler, Exception exception) {
                AuditTrail.Action action = action(request);
                if (action == null || request.getRequestURI().equals("/api/v1/auditoria/eventos")
                        || request.getRequestURI().contains("/contenido")
                        || request.getRequestURI().equals("/api/v1/modelo/autorizaciones")
                        || request.getRequestURI().endsWith("/autorizaciones/revocacion")) {
                    return;
                }
                Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
                if (authentication == null || !authentication.isAuthenticated()) {
                    return;
                }
                AuditTrail.Outcome outcome = response.getStatus() >= 500
                        ? AuditTrail.Outcome.UNAVAILABLE
                        : response.getStatus() >= 400
                                ? AuditTrail.Outcome.DENIED
                                : AuditTrail.Outcome.COMPLETED;
                UUID resource = UUID.nameUUIDFromBytes(request.getRequestURI()
                        .getBytes(StandardCharsets.UTF_8));
                audit.record(request, authentication, action, resource.toString(), outcome, resource,
                        "modelo-1.0-web");
            }
        }).addPathPatterns("/api/v1/modelo/**", "/api/v1/sesion/revocacion");
    }

    /**
     * Propósito: traducir la ruta y el verbo HTTP a la acción de bitácora del modelo.
     * Detalle: compara la URI y, cuando hace falta, el método o un parámetro de consulta, y devuelve la acción correspondiente.
     * Observación: una ruta no reconocida devuelve nulo y el interceptor no registra el evento.
     */
    private static AuditTrail.Action action(HttpServletRequest request) {
        String path = request.getRequestURI();
        if (path.equals("/api/v1/modelo/causas")) {
            return request.getMethod().equals("GET")
                    ? (request.getParameter("rit") == null ? AuditTrail.Action.MODEL_CAUSA_LISTADA
                            : AuditTrail.Action.MODEL_CAUSA_CONSULTADA)
                    : AuditTrail.Action.MODEL_CAUSA_CREADA;
        }
        if (path.equals("/api/v1/modelo/causas/modificacion")) return AuditTrail.Action.MODEL_CAUSA_MODIFICADA;
        if (path.equals("/api/v1/modelo/documentos")) {
            return request.getMethod().equals("GET") ? AuditTrail.Action.MODEL_DOCUMENTO_LISTADO
                    : AuditTrail.Action.MODEL_DOCUMENTO_CREADO;
        }
        if (path.endsWith("/modificacion") && path.contains("/documentos/")) return AuditTrail.Action.MODEL_DOCUMENTO_MODIFICADO;
        if (path.equals("/api/v1/modelo/reservas")) return AuditTrail.Action.MODEL_RESERVA_CREADA;
        if (path.endsWith("/reservas/levantamiento")) return AuditTrail.Action.MODEL_RESERVA_LEVANTADA;
        if (path.equals("/api/v1/modelo/autorizaciones")) return AuditTrail.Action.GRANT_CREATED;
        if (path.endsWith("/autorizaciones/revocacion")) return AuditTrail.Action.GRANT_REVOKED;
        if (path.equals("/api/v1/modelo/simulacion")) return AuditTrail.Action.SIMULATION_ACCESS;
        if (path.equals("/api/v1/modelo/reglas")) return AuditTrail.Action.MODEL_REGLAS_CONSULTADAS;
        if (path.equals("/api/v1/modelo/usuarios")) return AuditTrail.Action.MODEL_USUARIO_CREADO;
        if (path.endsWith("/usuarios/baja")) return AuditTrail.Action.MODEL_USUARIO_CERRADO;
        if (path.equals("/api/v1/modelo/roles")) return AuditTrail.Action.MODEL_ROL_ASIGNADO;
        if (path.endsWith("/roles/cierre")) return AuditTrail.Action.MODEL_ROL_CERRADO;
        if (path.endsWith("/roles/definicion")) return AuditTrail.Action.MODEL_ROL_CREADO;
        if (path.equals("/api/v1/modelo/permisos")) return AuditTrail.Action.MODEL_PERMISO_ASIGNADO;
        if (path.endsWith("/politicas/borrador")) return AuditTrail.Action.MODEL_POLITICA_MODIFICADA;
        if (path.equals("/api/v1/sesion/revocacion")) return AuditTrail.Action.MODEL_SESION_REVOCADA;
        return null;
    }
}
