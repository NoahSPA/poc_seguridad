package cl.unijud.poc.shareds.api;

import java.util.Locale;

/**
 * Propósito: comparar rutas de OpenAPI, del registro MVC y del inventario con la misma clave.
 * Detalle: unifica el método en mayúsculas y la plantilla sin query, barras repetidas ni barra final.
 * Observación: no interpreta el cuerpo ni los permisos; solo la identidad de la ruta.
 */
public final class ApiRouteNormalizer {
    /**
     * Propósito: impedir instancias de un normalizador estático de rutas.
     * Detalle: mantiene el constructor inaccesible para que solo se usen key, method y path.
     * Observación: la clase no mantiene estado.
     */
    private ApiRouteNormalizer() {
    }

    /**
     * Propósito: construir la clave canónica de un endpoint.
     * Detalle: concatena el método normalizado, una barra vertical y la plantilla normalizada.
     * Observación: dos media types de la misma plantilla comparten esta clave.
     */
    public static String key(String method, String template) {
        return method(method) + "|" + path(template);
    }

    /**
     * Propósito: fijar el verbo HTTP antes de contrastar inventarios.
     * Detalle: recorta espacios y pasa el verbo a mayúsculas invariantes.
     * Observación: un verbo vacío queda vacío y el comparador lo trata como hallazgo.
     */
    public static String method(String method) {
        if (method == null) {
            return "";
        }
        return method.trim().toUpperCase(Locale.ROOT);
    }

    /**
     * Propósito: dejar la plantilla comparable entre Spring, OpenAPI y el inventario.
     * Detalle: quita la query, colapsa barras, conserva `{parametro}` y elimina la barra final salvo la raíz.
     * Observación: no reescribe el nombre del parámetro ni decodifica valores.
     */
    public static String path(String template) {
        if (template == null || template.isBlank()) {
            return "/";
        }
        String value = template.trim();
        int query = value.indexOf('?');
        if (query >= 0) {
            value = value.substring(0, query);
        }
        StringBuilder builder = new StringBuilder();
        boolean slash = false;
        for (int i = 0; i < value.length(); i++) {
            char current = value.charAt(i);
            if (current == '/') {
                if (!slash) {
                    builder.append('/');
                }
                slash = true;
            } else {
                builder.append(current);
                slash = false;
            }
        }
        if (builder.isEmpty()) {
            return "/";
        }
        if (builder.charAt(0) != '/') {
            builder.insert(0, '/');
        }
        if (builder.length() > 1 && builder.charAt(builder.length() - 1) == '/') {
            builder.setLength(builder.length() - 1);
        }
        return builder.toString();
    }
}
