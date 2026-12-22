package cl.unijud.poc.shareds.api;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.Test;

class ApiContractComparatorTest {
    /**
     * Propósito: exigir que toda ruta del runtime figure en el inventario aprobado.
     * Detalle: compara una ruta nueva ausente del inventario y espera el hallazgo de error correspondiente.
     * Observación: no escribe evidencia ni consulta el servidor.
     */
    @Test
    void marcaErrorSiLaRutaRuntimeNoEstaInventariada() {
        var runtime = List.of(new RuntimeRoute("GET", "/api/v1/nueva", "C", "m", "", "", "RequestMappingHandlerMapping"));
        var report = new ApiContractComparator().compare(runtime, List.of("GET|/api/v1/nueva"), List.of());
        assertThat(report.findings()).anyMatch(finding -> finding.code().equals("RUTA_RUNTIME_NO_INVENTARIADA"));
        assertThat(report.count("ERROR")).isGreaterThan(0);
    }

    /**
     * Propósito: tratar una ruta histórica ausente como información y no como bloqueo.
     * Detalle: compara un inventario vacío con un endpoint histórico y cuenta errores e informaciones.
     * Observación: no exige que la ruta histórica siga viva en el runtime.
     */
    @Test
    void noBloqueaUnaRutaHistoricaAusente() {
        var approved = List.of(endpoint("HISTORICO", false, false, false, "", List.of()));
        var report = new ApiContractComparator().compare(List.of(), List.of(), approved);
        assertThat(report.count("ERROR")).isZero();
        assertThat(report.count("INFO")).isEqualTo(1);
    }

    /**
     * Propósito: exigir matriz, prueba negativa y cobertura BFLA y BOLA en un endpoint vigente.
     * Detalle: compara una ruta con un inventario incompleto y busca los cuatro códigos de hallazgo.
     * Observación: no ejecuta las pruebas de autorización; solo contrasta el inventario.
     */
    @Test
    void exigePermisoPruebaBflaYBola() {
        var route = new RuntimeRoute("POST", "/api/v1/modelo/roles", "C", "m", "", "", "RequestMappingHandlerMapping");
        var approved = List.of(endpoint("VIGENTE", true, true, true, "ROL_ASIGNAR", List.of()));
        var report = new ApiContractComparator().compare(List.of(route), List.of("POST|/api/v1/modelo/roles"), approved);
        assertThat(report.findings()).extracting(ApiContractComparator.Finding::code)
                .contains("SIN_MATRIZ", "SIN_PRUEBA", "SIN_BFLA", "SIN_BOLA");
    }

    /**
     * Propósito: armar un endpoint de inventario sintético para el comparador.
     * Detalle: fija método, ruta, permiso y banderas de sesión, BFLA y BOLA según los argumentos.
     * Observación: no lee el archivo aprobado ni el runtime.
     */
    private static ApprovedEndpoint endpoint(String estado, boolean sesion, boolean bfla, boolean bola, String permiso,
            List<String> negativas) {
        return new ApprovedEndpoint("ID", "POST", "/api/v1/modelo/roles", "roles", "modelo", "asignar", permiso,
                List.of(), "ajeno", "rol", "permiso", sesion, true, false, false, bfla, bola, false, false, "",
                negativas, estado, "test", "2026-12-17", "", true);
    }
}
