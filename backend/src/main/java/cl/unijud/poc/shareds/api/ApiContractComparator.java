package cl.unijud.poc.shareds.api;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Propósito: contrastar OpenAPI, runtime, inventario aprobado y la cobertura de pruebas declarada.
 * Detalle: clasifica cada diferencia como ERROR, WARNING, INFO, PENDIENTE o BLOQUEADO.
 * Observación: un ERROR es bloqueante para el script; no convierte una prueba ausente en éxito.
 */
public final class ApiContractComparator {
    /**
     * Propósito: guardar un hallazgo del contraste.
     * Detalle: incluye severidad, código, clave de ruta y mensaje.
     * Observación: el mensaje no debe contener cuerpos de causa ni secretos.
     */
    public record Finding(String severity, String code, String key, String message) {
    }

    /**
     * Propósito: guardar el resultado machine-readable del contraste.
     * Detalle: cuenta rutas y hallazgos por severidad.
     * Observación: errors mayor que cero implica salida distinta de cero en el script.
     */
    public record Report(int openApiRoutes, int runtimeRoutes, int approvedRoutes, List<Finding> findings) {
        /**
         * Propósito: contar hallazgos de una severidad.
         * Detalle: recorre la lista y compara el texto de severidad.
         * Observación: no reinterpreta WARNING como ERROR.
         */
        public int count(String severity) {
            int total = 0;
            for (Finding finding : findings) {
                if (finding.severity().equals(severity)) {
                    total++;
                }
            }
            return total;
        }
    }

    /**
     * Propósito: ejecutar las cinco comparaciones pedidas sobre las fuentes ya cargadas.
     * Detalle: une por clave canónica, marca ausencias y exige permiso y pruebas en lo crítico.
     * Observación: HISTORICO y CONDICIONAL no vuelven bloqueante una ausencia de runtime.
     */
    public Report compare(List<RuntimeRoute> runtime, List<String> openApiKeys, List<ApprovedEndpoint> approved) {
        List<Finding> findings = new ArrayList<>();
        Map<String, RuntimeRoute> runtimeByKey = indexRuntime(runtime, findings);
        Map<String, ApprovedEndpoint> approvedByKey = indexApproved(approved, findings);
        for (String key : openApiKeys) {
            if (!runtimeByKey.containsKey(key)) {
                findings.add(new Finding("ERROR", "OPENAPI_SIN_RUNTIME", key, "OpenAPI contiene una ruta que el runtime no registró"));
            }
        }
        for (String key : runtimeByKey.keySet()) {
            if (!openApiKeys.contains(key)) {
                findings.add(new Finding("ERROR", "RUNTIME_SIN_OPENAPI", key, "La ruta runtime no quedó en el OpenAPI generado"));
            }
            if (!approvedByKey.containsKey(key)) {
                findings.add(new Finding("ERROR", "RUTA_RUNTIME_NO_INVENTARIADA", key, "Ruta runtime ausente del inventario aprobado"));
            }
        }
        for (var entry : approvedByKey.entrySet()) {
            ApprovedEndpoint endpoint = entry.getValue();
            if (!runtimeByKey.containsKey(entry.getKey())) {
                if ("HISTORICO".equals(endpoint.estado()) || "CONDICIONAL".equals(endpoint.estado())) {
                    findings.add(new Finding("INFO", "AUSENTE_EXPLICITA", entry.getKey(),
                            "La ruta aprobada no está en este runtime y su estado es " + endpoint.estado()));
                } else {
                    findings.add(new Finding("ERROR", "INVENTARIO_AUSENTE_EN_RUNTIME", entry.getKey(),
                            "Ruta inventariada vigente ausente en runtime"));
                }
                continue;
            }
            reviewPolicy(endpoint, entry.getKey(), findings);
        }
        return new Report(openApiKeys.size(), runtimeByKey.size(), approvedByKey.size(), List.copyOf(findings));
    }

    /**
     * Propósito: indexar el runtime y avisar métodos vacíos o claves repetidas.
     * Detalle: normaliza cada fila y conserva la primera ocurrencia.
     * Observación: la repetición queda en WARNING porque puede ser otra variante de media type.
     */
    private static Map<String, RuntimeRoute> indexRuntime(List<RuntimeRoute> runtime, List<Finding> findings) {
        Map<String, RuntimeRoute> indexed = new LinkedHashMap<>();
        for (RuntimeRoute route : runtime) {
            if (route.method().isBlank()) {
                findings.add(new Finding("ERROR", "METODO_INESPERADO", route.path(), "El mapping no declara método HTTP"));
                continue;
            }
            String key = ApiRouteNormalizer.key(route.method(), route.path());
            if (indexed.putIfAbsent(key, route) != null) {
                findings.add(new Finding("WARNING", "RUTA_DUPLICADA", key, "Hay más de un registro para la misma clave"));
            }
        }
        return indexed;
    }

    /**
     * Propósito: indexar el inventario aprobado.
     * Detalle: normaliza método y ruta y rechaza un duplicado como ERROR.
     * Observación: el duplicado aprobado no se fusiona en silencio.
     */
    private static Map<String, ApprovedEndpoint> indexApproved(List<ApprovedEndpoint> approved, List<Finding> findings) {
        Map<String, ApprovedEndpoint> indexed = new LinkedHashMap<>();
        for (ApprovedEndpoint endpoint : approved) {
            String key = ApiRouteNormalizer.key(endpoint.metodo(), endpoint.ruta());
            if (indexed.putIfAbsent(key, endpoint) != null) {
                findings.add(new Finding("ERROR", "INVENTARIO_DUPLICADO", key, "El inventario aprobado repite la clave"));
            }
        }
        return indexed;
    }

    /**
     * Propósito: exigir permiso, matriz y pruebas según el tipo de operación.
     * Detalle: marca ERROR si falta permiso en sesión, matriz administrativa o prueba BFLA, BOLA o crítica.
     * Observación: no ejecuta la prueba; solo comprueba que el inventario la nombre.
     */
    private static void reviewPolicy(ApprovedEndpoint endpoint, String key, List<Finding> findings) {
        if (endpoint.sesion() && endpoint.permiso().isBlank()) {
            findings.add(new Finding("ERROR", "SIN_PERMISO", key, "Endpoint con sesión sin permiso o política"));
        }
        boolean administrativo = endpoint.permiso().startsWith("ROL_") || endpoint.permiso().startsWith("PERMISO_")
                || endpoint.permiso().startsWith("USUARIO_") || endpoint.permiso().startsWith("POLITICA_");
        if (administrativo && endpoint.matriz().isBlank()) {
            findings.add(new Finding("ERROR", "SIN_MATRIZ", key, "Endpoint administrativo sin referencia de matriz"));
        }
        if (endpoint.critico() && (endpoint.pruebaPositiva().isBlank() || endpoint.pruebasNegativas().isEmpty())) {
            findings.add(new Finding("ERROR", "SIN_PRUEBA", key, "Endpoint crítico sin prueba positiva o negativa declarada"));
        }
        if (endpoint.bfla() && endpoint.pruebasNegativas().isEmpty()) {
            findings.add(new Finding("ERROR", "SIN_BFLA", key, "Operación BFLA sin prueba de rol incorrecto"));
        }
        if (endpoint.bola() && !endpoint.aislamiento()) {
            findings.add(new Finding("ERROR", "SIN_BOLA", key, "Operación BOLA sin marca de prueba de aislamiento"));
        }
        if ("PENDIENTE".equals(endpoint.estado())) {
            findings.add(new Finding("PENDIENTE", "ESTADO_PENDIENTE", key, "El inventario deja la ruta pendiente"));
        }
        if ("BLOQUEADO".equals(endpoint.estado())) {
            findings.add(new Finding("BLOQUEADO", "ESTADO_BLOQUEADO", key, "El inventario deja la ruta bloqueada"));
        }
        if (endpoint.metodo() != null && !endpoint.metodo().equals(endpoint.metodo().toUpperCase(Locale.ROOT))) {
            findings.add(new Finding("ERROR", "METODO_INESPERADO", key, "El método del inventario no está en mayúsculas"));
        }
    }
}
