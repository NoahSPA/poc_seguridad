package cl.unijud.poc.shareds.api;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Collectors;

import org.springframework.web.context.support.StaticWebApplicationContext;
import org.springframework.web.servlet.mvc.method.RequestMappingInfo;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;

/**
 * Propósito: leer las rutas que Spring MVC registra de verdad sobre los controladores entregados.
 * Detalle: crea un RequestMappingHandlerMapping, detecta los métodos anotados y emite una fila por verbo y plantilla.
 * Observación: no arranca el servidor ni consulta Oracle; un controlador condicional solo aparece si se le pasa la instancia.
 */
public final class RuntimeRouteExporter {
    /**
     * Propósito: exportar el registro MVC de los manejadores ya construidos.
     * Detalle: inicializa el mapping, detecta cada manejador y ordena las claves canónicas.
     * Observación: no invoca los métodos; los servicios pueden ser nulos porque solo se leen anotaciones.
     */
    public List<RuntimeRoute> export(List<Object> handlers) {
        ExposedMapping mapping = new ExposedMapping();
        mapping.setApplicationContext(new StaticWebApplicationContext());
        mapping.afterPropertiesSet();
        for (Object handler : handlers) {
            mapping.register(handler);
        }
        List<RuntimeRoute> routes = new ArrayList<>();
        mapping.getHandlerMethods().forEach((info, handlerMethod) -> routes.addAll(expand(info, handlerMethod.getBeanType().getSimpleName(),
                handlerMethod.getMethod().getName())));
        routes.sort(Comparator.comparing(route -> ApiRouteNormalizer.key(route.method(), route.path())));
        return List.copyOf(routes);
    }

    /**
     * Propósito: poder registrar manejadores fuera del ciclo de contexto completo.
     * Detalle: publica el método protegido que lee las anotaciones y llena el mapa interno.
     * Observación: no cambia el algoritmo de Spring; solo lo hace invocable desde el exportador.
     */
    static final class ExposedMapping extends RequestMappingHandlerMapping {
        /**
         * Propósito: incorporar un controlador al registro real.
         * Detalle: delega en detectHandlerMethods.
         * Observación: no ejecuta el método del controlador.
         */
        void register(Object handler) {
            detectHandlerMethods(handler);
        }
    }

    /**
     * Propósito: desplegar un RequestMappingInfo en filas de verbo y plantilla.
     * Detalle: toma cada patrón y cada método HTTP, y concatena consumes y produces.
     * Observación: si el mapping no declara verbo, la fila usa método vacío para que el comparador lo marque.
     */
    private static List<RuntimeRoute> expand(RequestMappingInfo info, String controller, String javaMethod) {
        var patterns = info.getPathPatternsCondition() == null
                ? List.<String>of()
                : info.getPathPatternsCondition().getPatterns().stream().map(Object::toString).toList();
        var methods = info.getMethodsCondition().getMethods().stream().map(Enum::name).toList();
        if (methods.isEmpty()) {
            methods = List.of("");
        }
        String consumes = info.getConsumesCondition().getConsumableMediaTypes().stream().map(Object::toString)
                .sorted().collect(Collectors.joining(","));
        String produces = info.getProducesCondition().getProducibleMediaTypes().stream().map(Object::toString)
                .sorted().collect(Collectors.joining(","));
        List<RuntimeRoute> routes = new ArrayList<>();
        for (String pattern : patterns) {
            for (String method : methods) {
                routes.add(new RuntimeRoute(method, ApiRouteNormalizer.path(pattern), controller, javaMethod, consumes,
                        produces, "RequestMappingHandlerMapping"));
            }
        }
        return routes;
    }
}
