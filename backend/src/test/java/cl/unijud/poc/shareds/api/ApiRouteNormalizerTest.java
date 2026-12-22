package cl.unijud.poc.shareds.api;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class ApiRouteNormalizerTest {
    /**
     * Propósito: comprobar que la clave de ruta queda canónica para el inventario.
     * Detalle: normaliza método, barras, query y parámetro de plantilla, y deja la raíz como barra única.
     * Observación: no valida permisos ni existencia de la ruta en el runtime.
     */
    @Test
    void canonicalizaMetodoBarrasQueryYParametro() {
        assertThat(ApiRouteNormalizer.key("get", "/api/v1/modelo/documentos/{id}/contenido/?rit=C-1"))
                .isEqualTo("GET|/api/v1/modelo/documentos/{id}/contenido");
        assertThat(ApiRouteNormalizer.key("POST", "//api//v1//sesion/"))
                .isEqualTo("POST|/api/v1/sesion");
        assertThat(ApiRouteNormalizer.path("/")).isEqualTo("/");
    }
}
