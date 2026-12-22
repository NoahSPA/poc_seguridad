package cl.unijud.poc.shareds.api;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

/**
 * Propósito: emitir un OpenAPI 3.0 mínimo a partir de las rutas registradas.
 * Detalle: escribe método, plantilla y una operación sin ejemplos, secretos ni cuerpos judiciales.
 * Observación: no publica swagger-ui; el documento se genera fuera de línea y el filtro sigue en deny-by-default.
 */
public final class OpenApiDocumentWriter {
    private static final ObjectMapper MAPPER = JsonMapper.builder().build();

    /**
     * Propósito: impedir instancias de un escritor estático de OpenAPI.
     * Detalle: mantiene el constructor inaccesible para que solo se use write.
     * Observación: la clase no mantiene estado de documento entre llamadas.
     */
    private OpenApiDocumentWriter() {
    }

    /**
     * Propósito: serializar el contrato descubierto.
     * Detalle: agrupa las rutas por plantilla y añade una operación por verbo.
     * Observación: si dos registros comparten verbo y plantilla, permanece la primera operación.
     */
    public static byte[] write(List<RuntimeRoute> routes) {
        Map<String, Object> paths = new LinkedHashMap<>();
        for (RuntimeRoute route : routes) {
            if (route.method().isBlank()) {
                continue;
            }
            @SuppressWarnings("unchecked")
            Map<String, Object> path = (Map<String, Object>) paths.computeIfAbsent(route.path(), key -> new LinkedHashMap<>());
            path.putIfAbsent(route.method().toLowerCase(java.util.Locale.ROOT), operation(route));
        }
        Map<String, Object> document = new LinkedHashMap<>();
        document.put("openapi", "3.0.3");
        document.put("info", Map.of("title", "UNIJUD PoC", "version", "0.1.0-SNAPSHOT",
                "description", "Contrato generado desde el registro MVC y el filtro de seguridad. Sin secretos ni contenido de causa."));
        document.put("paths", paths);
        return MAPPER.writeValueAsBytes(document);
    }

    /**
     * Propósito: describir una operación sin datos de negocio.
     * Detalle: indica el controlador, el origen y una respuesta genérica.
     * Observación: no copia parámetros de consulta ni esquemas de DTO que puedan incluir carátula o contenido.
     */
    private static Map<String, Object> operation(RuntimeRoute route) {
        Map<String, Object> operation = new LinkedHashMap<>();
        operation.put("operationId", route.controller() + "_" + route.javaMethod() + "_" + route.method());
        operation.put("tags", List.of(route.source()));
        operation.put("responses", Map.of("default", Map.of("description", "Respuesta del controlador. El cuerpo sensible no se documenta aquí.")));
        return operation;
    }
}
