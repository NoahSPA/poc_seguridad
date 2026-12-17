package cl.unijud.poc.shareds.api;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.Test;

class ApiContractComparatorTest {
    @Test
    void marcaErrorSiLaRutaRuntimeNoEstaInventariada() {
        var runtime = List.of(new RuntimeRoute("GET", "/api/v1/nueva", "C", "m", "", "", "RequestMappingHandlerMapping"));
        var report = new ApiContractComparator().compare(runtime, List.of("GET|/api/v1/nueva"), List.of());
        assertThat(report.findings()).anyMatch(finding -> finding.code().equals("RUTA_RUNTIME_NO_INVENTARIADA"));
        assertThat(report.count("ERROR")).isGreaterThan(0);
    }

    @Test
    void noBloqueaUnaRutaHistoricaAusente() {
        var approved = List.of(endpoint("HISTORICO", false, false, false, "", List.of()));
        var report = new ApiContractComparator().compare(List.of(), List.of(), approved);
        assertThat(report.count("ERROR")).isZero();
        assertThat(report.count("INFO")).isEqualTo(1);
    }

    @Test
    void exigePermisoPruebaBflaYBola() {
        var route = new RuntimeRoute("POST", "/api/v1/modelo/roles", "C", "m", "", "", "RequestMappingHandlerMapping");
        var approved = List.of(endpoint("VIGENTE", true, true, true, "ROL_ASIGNAR", List.of()));
        var report = new ApiContractComparator().compare(List.of(route), List.of("POST|/api/v1/modelo/roles"), approved);
        assertThat(report.findings()).extracting(ApiContractComparator.Finding::code)
                .contains("SIN_MATRIZ", "SIN_PRUEBA", "SIN_BFLA", "SIN_BOLA");
    }

    private static ApprovedEndpoint endpoint(String estado, boolean sesion, boolean bfla, boolean bola, String permiso,
            List<String> negativas) {
        return new ApprovedEndpoint("ID", "POST", "/api/v1/modelo/roles", "roles", "modelo", "asignar", permiso,
                List.of(), "ajeno", "rol", "permiso", sesion, true, false, false, bfla, bola, false, false, "",
                negativas, estado, "test", "2026-12-17", "", true);
    }
}
