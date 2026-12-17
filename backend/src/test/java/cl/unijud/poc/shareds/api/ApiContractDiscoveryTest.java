package cl.unijud.poc.shareds.api;

import static org.assertj.core.api.Assertions.assertThat;

import java.lang.reflect.Constructor;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

class ApiContractDiscoveryTest {
    private static final List<String> CONTROLLERS = List.of(
            "cl.unijud.poc.features.modelo.ModeloController",
            "cl.unijud.poc.features.causa.registro.controllers.CaseRegistrationController",
            "cl.unijud.poc.features.auditoria.controllers.AuditSearchController",
            "cl.unijud.poc.features.documento.controllers.TransitDocumentController",
            "cl.unijud.poc.features.causa.publica.controllers.PublicCaseController",
            "cl.unijud.poc.features.delegacion.controllers.DelegationController",
            "cl.unijud.poc.features.causa.reservada.controllers.ReservedCaseController",
            "cl.unijud.poc.features.perfil.controllers.ProfileController",
            "cl.unijud.poc.features.sesion.controllers.SessionController");

    @Test
    void exportaRuntimeYContrastaElInventarioAprobado() throws Exception {
        List<Object> handlers = new ArrayList<>();
        for (String name : CONTROLLERS) {
            handlers.add(instantiate(name));
        }
        List<RuntimeRoute> routes = new ArrayList<>(new RuntimeRouteExporter().export(handlers));
        routes.addAll(SecurityRouteSupplement.routes());
        byte[] openApi = OpenApiDocumentWriter.write(routes);
        List<String> openApiKeys = openApiKeys(openApi);
        Path root = repoRoot();
        Path approvedFile = root.resolve("docs/api/endpoints.approved.json");
        List<ApprovedEndpoint> approved = ApprovedEndpointLoader.load(approvedFile);
        var report = new ApiContractComparator().compare(routes, openApiKeys, approved);
        Path evidence = root.resolve("evidence/api-security");
        Files.createDirectories(evidence);
        Files.write(evidence.resolve("openapi.json"), openApi);
        Files.writeString(evidence.resolve("runtime.json"), jsonRoutes(routes));
        Files.writeString(evidence.resolve("contract-report.json"), jsonReport(report));
        assertThat(routes).hasSizeGreaterThan(20);
        assertThat(openApiKeys).isNotEmpty();
        if (Boolean.getBoolean("unijud.api.contract.fail")) {
            assertThat(report.count("ERROR")).as(summary(report)).isZero();
        }
    }

    private static Object instantiate(String name) throws Exception {
        Class<?> type = Class.forName(name);
        Constructor<?> constructor = type.getDeclaredConstructors()[0];
        constructor.setAccessible(true);
        Object[] args = new Object[constructor.getParameterCount()];
        return constructor.newInstance(args);
    }

    private static List<String> openApiKeys(byte[] document) {
        JsonNode paths = JsonMapper.builder().build().readTree(document).path("paths");
        List<String> keys = new ArrayList<>();
        paths.propertyNames().forEach(path -> paths.path(path).propertyNames()
                .forEach(method -> keys.add(ApiRouteNormalizer.key(method, path))));
        return keys;
    }

    private static Path repoRoot() {
        Path cursor = Path.of("").toAbsolutePath();
        while (cursor != null && !Files.exists(cursor.resolve("docs/api/endpoints.approved.json"))) {
            cursor = cursor.getParent();
        }
        if (cursor == null) {
            throw new IllegalStateException("No está docs/api/endpoints.approved.json");
        }
        return cursor;
    }

    private static String jsonRoutes(List<RuntimeRoute> routes) {
        StringBuilder builder = new StringBuilder("[");
        for (int i = 0; i < routes.size(); i++) {
            RuntimeRoute route = routes.get(i);
            if (i > 0) {
                builder.append(',');
            }
            builder.append("{\"method\":\"").append(route.method()).append("\",\"path\":\"").append(route.path())
                    .append("\",\"controller\":\"").append(route.controller()).append("\",\"javaMethod\":\"")
                    .append(route.javaMethod()).append("\",\"source\":\"").append(route.source()).append("\"}");
        }
        return builder.append(']').toString();
    }

    private static String jsonReport(ApiContractComparator.Report report) {
        StringBuilder builder = new StringBuilder();
        builder.append("{\"openApi\":").append(report.openApiRoutes()).append(",\"runtime\":")
                .append(report.runtimeRoutes()).append(",\"approved\":").append(report.approvedRoutes())
                .append(",\"error\":").append(report.count("ERROR")).append(",\"warning\":")
                .append(report.count("WARNING")).append(",\"info\":").append(report.count("INFO"))
                .append(",\"pendiente\":").append(report.count("PENDIENTE")).append(",\"bloqueado\":")
                .append(report.count("BLOQUEADO")).append(",\"findings\":[");
        for (int i = 0; i < report.findings().size(); i++) {
            var finding = report.findings().get(i);
            if (i > 0) {
                builder.append(',');
            }
            builder.append("{\"severity\":\"").append(finding.severity()).append("\",\"code\":\"").append(finding.code())
                    .append("\",\"key\":\"").append(finding.key()).append("\",\"message\":\"")
                    .append(finding.message().replace("\"", "'")).append("\"}");
        }
        return builder.append("]}").toString();
    }

    private static String summary(ApiContractComparator.Report report) {
        return report.findings().stream().filter(finding -> finding.severity().equals("ERROR"))
                .map(finding -> finding.code() + " " + finding.key()).reduce((left, right) -> left + "; " + right)
                .orElse("sin errores");
    }
}
