package cl.unijud.poc.shareds.api;

import java.util.List;

/**
 * Propósito: representar una fila del inventario aprobado que el verificador puede contrastar.
 * Detalle: concentra identidad, permiso, alcance, sensibilidad, pruebas y estado de vigencia.
 * Observación: el Markdown sigue siendo la narración; este registro es la fuente normativa del comando de contraste.
 */
public record ApprovedEndpoint(String id, String metodo, String ruta, String nombre, String feature, String operacion,
        String permiso, List<String> roles, String alcance, String recurso, String sensibilidad, boolean sesion,
        boolean csrf, boolean posesion, boolean permiteContenido, boolean bfla, boolean bola, boolean aislamiento,
        boolean reserva, String pruebaPositiva, List<String> pruebasNegativas, String estado, String fuente,
        String aprobado, String matriz, boolean critico) {
}
