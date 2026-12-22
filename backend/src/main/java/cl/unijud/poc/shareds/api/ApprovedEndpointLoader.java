package cl.unijud.poc.shareds.api;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Propósito: cargar el inventario aprobado sin interpretar políticas a partir de comentarios.
 * Detalle: lee el JSON normativo y copia cada campo al registro de contraste.
 * Observación: un archivo ausente o mal formado aborta la carga; no se inventa una fila.
 */
public final class ApprovedEndpointLoader {
    private static final JsonMapper MAPPER = JsonMapper.builder().build();

    /**
     * Propósito: impedir instancias de un cargador estático del inventario.
     * Detalle: mantiene el constructor inaccesible para que solo se use load.
     * Observación: la clase no cachea el archivo leído.
     */
    private ApprovedEndpointLoader() {
    }

    /**
     * Propósito: materializar el catálogo aprobado desde disco.
     * Detalle: recorre el arreglo JSON y exige identificador, método y ruta en cada elemento.
     * Observación: no acepta secretos ni ejemplos de contenido; el archivo no debe traerlos.
     */
    public static List<ApprovedEndpoint> load(Path file) throws IOException {
        JsonNode root = MAPPER.readTree(Files.readAllBytes(file));
        if (!root.isArray()) {
            throw new IOException("El inventario aprobado debe ser un arreglo JSON");
        }
        List<ApprovedEndpoint> endpoints = new ArrayList<>();
        for (JsonNode node : root) {
            endpoints.add(new ApprovedEndpoint(required(node, "id"), required(node, "metodo"), required(node, "ruta"),
                    text(node, "nombre"), text(node, "feature"), text(node, "operacion"), text(node, "permiso"),
                    texts(node, "roles"), text(node, "alcance"), text(node, "recurso"), text(node, "sensibilidad"),
                    node.path("sesion").asBoolean(false), node.path("csrf").asBoolean(false),
                    node.path("posesion").asBoolean(false), node.path("permiteContenido").asBoolean(false),
                    node.path("bfla").asBoolean(false), node.path("bola").asBoolean(false),
                    node.path("aislamiento").asBoolean(false), node.path("reserva").asBoolean(false),
                    text(node, "pruebaPositiva"), texts(node, "pruebasNegativas"), text(node, "estado"),
                    text(node, "fuente"), text(node, "aprobado"), text(node, "matriz"),
                    node.path("critico").asBoolean(false)));
        }
        return List.copyOf(endpoints);
    }

    /**
     * Propósito: rechazar una fila aprobada sin identidad de ruta.
     * Detalle: lee el texto y falla si viene vacío.
     * Observación: no sustituye el valor por uno deducido del controlador.
     */
    private static String required(JsonNode node, String field) {
        String value = text(node, field);
        if (value.isBlank()) {
            throw new IllegalArgumentException("Falta " + field + " en el inventario aprobado");
        }
        return value;
    }

    /**
     * Propósito: leer un texto opcional del catálogo.
     * Detalle: devuelve cadena vacía cuando el campo no está.
     * Observación: no recorta comillas ni interpreta expresiones.
     */
    private static String text(JsonNode node, String field) {
        JsonNode value = node.get(field);
        if (value == null || value.isNull()) {
            return "";
        }
        return value.asString();
    }

    /**
     * Propósito: leer la lista de roles o de pruebas negativas.
     * Detalle: acepta un arreglo de textos y ignora el campo si no es arreglo.
     * Observación: una lista vacía deja la prueba como ausente para el comparador.
     */
    private static List<String> texts(JsonNode node, String field) {
        JsonNode value = node.get(field);
        if (value == null || !value.isArray()) {
            return List.of();
        }
        List<String> items = new ArrayList<>();
        for (JsonNode item : value) {
            items.add(item.asString());
        }
        return List.copyOf(items);
    }
}
