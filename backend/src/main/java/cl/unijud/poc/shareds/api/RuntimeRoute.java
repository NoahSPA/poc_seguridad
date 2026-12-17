package cl.unijud.poc.shareds.api;

/**
 * Propósito: conservar un endpoint tal como lo registra el mecanismo de mapeo, no una búsqueda de texto.
 * Detalle: guarda verbo, plantilla, controlador, método Java y tipos de medio declarados.
 * Observación: el permiso y la prueba viven en el inventario aprobado y se unen después por la clave canónica.
 */
public record RuntimeRoute(String method, String path, String controller, String javaMethod, String consumes,
        String produces, String source) {
}
