package cl.unijud.poc.shareds.audit;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.security.SecureRandom;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.KeyStore;
import java.security.Signature;
import java.sql.SQLException;
import java.time.Duration;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.Base64;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Executors;
import java.util.concurrent.Callable;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import javax.net.ssl.SSLContext;
import javax.net.ssl.TrustManagerFactory;

import cl.unijud.poc.shareds.security.SyntheticTotp;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.config.BeanPostProcessor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.ApplicationContext;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.authentication.InternalAuthenticationServiceException;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import cl.unijud.poc.shareds.cryptography.LargeDocumentFixture;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {"server.ssl.enabled=false", "poc.content.max-requests=8", "poc.crypto.seed-fixtures=true", "poc.crypto.rotate-keys=false",
                "poc.crypto.ephemeral-kek=false", "spring.datasource.url=jdbc:h2:mem:audit-http",
                "spring.datasource.username=sa", "spring.datasource.password="})
@Import({AuditIntegrationTest.TimeConfiguration.class, PerformanceMeasurements.Configuration.class})
class AuditIntegrationTest {
    private static final Map<String, KeyPair> DEVICES = Map.of("lector-civil", deviceKey(),
            "consulta-demo", deviceKey(), "soporte-demo", deviceKey());
    private final Map<String, KeyPair> sessionDevices = new HashMap<>();
    private HttpClient benchmarkClient;
    private final boolean largeAttachment = "true".equals(System.getenv("UNIJUD_B08_LARGE_ATTACHMENT"));
    private static final String CONTENT = "/api/v1/causas/reservadas/contenido?rit=C-310-2026";
    private static final String VERIFICATION = "/api/v1/causas/reservadas/contenido/verificacion?rit=C-310-2026";
    private static final String SEARCH = "/api/v1/auditoria/eventos";
    private static final String DELEGATIONS = "/api/v1/delegaciones";
    private static final String EXCEPTION = "/api/v1/simulacion/excepcional/contenido?rit=";
    private static final String EXCEPTION_GRANTS = "/api/v1/simulacion/grants";
    private static final String ADMIN_PASSWORD = UUID.randomUUID().toString();
    private static final String SUPPORT_PASSWORD = UUID.randomUUID().toString();
    private static final String CIVIL_CASE = "C-310-2026";
    private static final String RESERVED_CASE = "/api/v1/causas/reservadas?rit=";
    private static final String BASIC_PASSWORD = UUID.randomUUID().toString();
    private static final String AUDITOR_PASSWORD = UUID.randomUUID().toString();
    private static final String CIVIL_PASSWORD = UUID.randomUUID().toString();
    private static final String LABOR_PASSWORD = UUID.randomUUID().toString();
    private static final String SEGURIDAD_PASSWORD = UUID.randomUUID().toString();
    private static final String TRIBUNAL_PASSWORD = UUID.randomUUID().toString();
    private static final String INGRESADOR_PASSWORD = UUID.randomUUID().toString();
    private static final String TRAMITADOR_PASSWORD = UUID.randomUUID().toString();
    private static final String OWNER_PASSWORD = UUID.randomUUID().toString();
    private static final String WRITER_PASSWORD = UUID.randomUUID().toString();
    private static final String READER_PASSWORD = UUID.randomUUID().toString();

    @TempDir
    static Path workingDirectory;

    @LocalServerPort
    int port;

    @Autowired
    AtomicReference<Instant> fixtureNow;

    @Autowired
    JdbcClient judicial;

    @Autowired
    ApplicationContext application;

    @Autowired
    AuditStorage auditStorage;

    @Autowired
    IdentityOutage identityOutage;

    private final SyntheticTotp totp = new SyntheticTotp();

    @BeforeEach
    void advanceToAnIndependentWindow() {
        fixtureNow.updateAndGet(now -> now.plus(Duration.ofHours(2)));
    }

    @DynamicPropertySource
    static void isolatedAudit(DynamicPropertyRegistry properties) throws SQLException {
        boolean benchmark = System.getenv("UNIJUD_B08_RESULTS") != null;
        if (!benchmark) {
            AuditProvisioning.provision("", databasePath(), OWNER_PASSWORD, WRITER_PASSWORD, READER_PASSWORD);
        }
        properties.add("POC_AUDIT_DB_PATH", AuditIntegrationTest::databasePath);
        properties.add("POC_AUDIT_VERIFY_ON_STARTUP", () -> true);
        properties.add("POC_AUDIT_DB_WRITER_PASSWORD", () -> benchmark
                ? secretoLaboratorio("bd/POC_AUDIT_DB_WRITER_PASSWORD") : WRITER_PASSWORD);
        properties.add("POC_AUDIT_DB_READER_PASSWORD", () -> benchmark
                ? secretoLaboratorio("bd/POC_AUDIT_DB_READER_PASSWORD") : READER_PASSWORD);
        properties.add("POC_LOGIN_PASSWORD", () -> BASIC_PASSWORD);
        properties.add("POC_AUDITOR_PASSWORD", () -> AUDITOR_PASSWORD);
        properties.add("POC_ADMIN_PASSWORD", () -> ADMIN_PASSWORD);
        properties.add("POC_SOPORTE_PASSWORD", () -> SUPPORT_PASSWORD);
        properties.add("POC_LOGIN_TOTP_SECRET", () -> cl.unijud.poc.shareds.security.SyntheticTotp.LOGIN);
        properties.add("POC_AUDITOR_TOTP_SECRET", () -> cl.unijud.poc.shareds.security.SyntheticTotp.AUDITOR);
        properties.add("POC_ADMIN_TOTP_SECRET", () -> cl.unijud.poc.shareds.security.SyntheticTotp.ADMIN);
        properties.add("POC_SOPORTE_TOTP_SECRET", () -> cl.unijud.poc.shareds.security.SyntheticTotp.SUPPORT);
        DEVICES.forEach((user, pair) -> properties.add("POC_POSSESSION_" + user.toUpperCase(java.util.Locale.ROOT).replace('-', '_'),
                () -> Base64.getEncoder().encodeToString(pair.getPublic().getEncoded())));
        properties.add("POC_RESERVED_CIVIL_PASSWORD", () -> CIVIL_PASSWORD);
        properties.add("POC_RESERVED_CIVIL_TOTP_SECRET", () -> cl.unijud.poc.shareds.security.SyntheticTotp.CIVIL);
        properties.add("POC_RESERVED_LABOR_PASSWORD", () -> LABOR_PASSWORD);
        properties.add("POC_RESERVED_LABOR_TOTP_SECRET", () -> cl.unijud.poc.shareds.security.SyntheticTotp.LABOR);
        properties.add("POC_SEGURIDAD_PASSWORD", () -> SEGURIDAD_PASSWORD);
        properties.add("POC_TRIBUNAL_PASSWORD", () -> TRIBUNAL_PASSWORD);
        properties.add("POC_INGRESADOR_PASSWORD", () -> INGRESADOR_PASSWORD);
        properties.add("POC_TRAMITADOR_PASSWORD", () -> TRAMITADOR_PASSWORD);
        properties.add("POC_SEGURIDAD_TOTP_SECRET", () -> cl.unijud.poc.shareds.security.SyntheticTotp.SEGURIDAD);
        properties.add("POC_TRIBUNAL_TOTP_SECRET", () -> cl.unijud.poc.shareds.security.SyntheticTotp.TRIBUNAL);
        properties.add("POC_INGRESADOR_TOTP_SECRET", () -> cl.unijud.poc.shareds.security.SyntheticTotp.INGRESADOR);
        properties.add("POC_TRAMITADOR_TOTP_SECRET", () -> cl.unijud.poc.shareds.security.SyntheticTotp.TRAMITADOR);
        properties.add("POC_ACTIVE_KEK_VERSION", () -> "V1");
        properties.add("POC_KEK_V1", () -> fixtureKey);
        if (System.getenv("UNIJUD_B08_RESULTS") != null) {
            properties.add("server.ssl.enabled", () -> "true");
            properties.add("server.ssl.key-store", () -> Path.of(System.getenv("UNIJUD_B08_TLS_STORE")).toUri().toString());
            properties.add("server.ssl.key-store-password", () -> System.getenv("UNIJUD_B08_TLS_PASSWORD"));
            properties.add("poc.content.max-requests", () -> "60");
            properties.add("poc.session.idle", () -> "PT3H");
            properties.add("spring.profiles.active", () -> "oracle");
            properties.add("spring.flyway.enabled", () -> "false");
            properties.add("spring.datasource.url", () -> "jdbc:oracle:thin:@//127.0.0.1:1521/UNIJUDPDB");
            properties.add("spring.datasource.username", () -> "UNIJUD_APP");
            properties.add("spring.datasource.password", () -> secretoLaboratorio("bd/ORACLE_JUDICIAL_PASSWORD"));
            properties.add("POC_AUDIT_JDBC_URL", () -> "jdbc:oracle:thin:@//127.0.0.1:1521/UNIJUDPDB");
            properties.add("POC_AUDIT_DB_OWNER_PASSWORD", () -> secretoLaboratorio("bd/POC_AUDIT_DB_OWNER_PASSWORD"));
        }
    }

    /**
     * Propósito: leer una clave sintética del laboratorio aislado sin dejarla en el código.
     * Detalle: toma el archivo bajo .poc/docker-secrets y recorta el texto.
     * Observación: no escribe la clave en logs ni en el informe.
     */
    private static String secretoLaboratorio(String relativo) {
        try {
            return java.nio.file.Files.readString(Path.of("..", ".poc", "docker-secrets", relativo)).trim();
        } catch (java.io.IOException fallo) {
            throw new IllegalStateException("Falta el secreto de laboratorio " + relativo);
        }
    }

    private static final String fixtureKey = randomKey();

    @Test
    void g6BlocksNewProtectedSessionsDuringIdentityOutage() throws Exception {
        String reader = login("lector-civil", CIVIL_PASSWORD);
        assertThat(get(CONTENT, reader).statusCode()).isEqualTo(200);
        var csrf = get("/api/v1/csrf", null);
        String pending = sessionCookie(csrf);

        identityOutage.unavailable = true;
        try {
            var rejected = submitCredentials("lector-civil", CIVIL_PASSWORD, csrf);
            assertEmpty(rejected, 401);
            assertThat(rejected.headers().allValues("Set-Cookie")).isEmpty();
            assertEmpty(get("/api/v1/sesion", pending), 401);
            assertEmpty(get("/api/v1/sesion", reader), 204);
            var blocked = get(CONTENT, pending);
            assertNoAttachment(blocked, 401);
            assertThat(eventCount(requestId(blocked), "RESERVED_CONTENT_ACCESS", "RELEASE_AUTHORIZED")).isZero();
        } finally {
            identityOutage.unavailable = false;
        }

        String restored = login("lector-civil", CIVIL_PASSWORD);
        var delivery = get(CONTENT, restored);
        assertThat(delivery.statusCode()).isEqualTo(200);
        assertThat(eventCount(requestId(delivery), "RESERVED_CONTENT_ACCESS", "RELEASE_AUTHORIZED")).isEqualTo(1);
    }

    @Test
    void g6WithholdsAttachmentsDuringDocumentRepositoryOutage() throws Exception {
        String reader = login("lector-civil", CIVIL_PASSWORD);
        assertThat(get(CONTENT, reader).statusCode()).isEqualTo(200);
        String admin = login("admin-demo", ADMIN_PASSWORD);
        String support = login("soporte-demo", SUPPORT_PASSWORD);
        receipt(mutation(EXCEPTION_GRANTS, admin, grantInput(CIVIL_CASE, "soporte-demo", 30)));
        assertThat(get(EXCEPTION + CIVIL_CASE, support).statusCode()).isEqualTo(200);

        judicial.sql("ALTER TABLE documento_reservado RENAME TO documento_reservado_no_disponible").update();
        try {
            assertThat(get(RESERVED_CASE + CIVIL_CASE, reader).statusCode()).isEqualTo(200);
            assertNoAttachment(get(VERIFICATION, reader), 503);
            assertUnavailableDelivery(get(CONTENT, reader), "RESERVED_CONTENT_ACCESS");
            assertUnavailableDelivery(get(EXCEPTION + CIVIL_CASE, support), "SIMULATION_ACCESS");
        } finally {
            judicial.sql("ALTER TABLE documento_reservado_no_disponible RENAME TO documento_reservado").update();
        }

        assertEmpty(get(VERIFICATION, reader), 204);
        var ordinary = get(CONTENT, reader);
        var exceptional = get(EXCEPTION + CIVIL_CASE, support);
        assertThat(ordinary.statusCode()).isEqualTo(200);
        assertThat(exceptional.statusCode()).isEqualTo(200);
        assertThat(eventCount(requestId(ordinary), "RESERVED_CONTENT_ACCESS", "RELEASE_AUTHORIZED")).isEqualTo(1);
        assertThat(eventCount(requestId(exceptional), "SIMULATION_ACCESS", "RELEASE_AUTHORIZED")).isEqualTo(1);
    }

    @Test
    void startupReadinessRejectsMismatchedCredentialsAndMissingWritePermission() {
        var wrongPassword = UUID.randomUUID().toString();
        assertThatThrownBy(() -> new AuditStorage("", databasePath(), wrongPassword, READER_PASSWORD, true))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("bitácora al iniciar");
        assertThatThrownBy(() -> new AuditStorage("", databasePath(), WRITER_PASSWORD, wrongPassword, true))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("bitácora al iniciar");

        var owner = database(AuditDatabase.OWNER, OWNER_PASSWORD);
        owner.sql("REVOKE INSERT ON auditoria_seguridad FROM AUDIT_WRITER").update();
        try {
            assertThatThrownBy(() -> new AuditStorage("", databasePath(), WRITER_PASSWORD, READER_PASSWORD, true))
                    .isInstanceOf(IllegalStateException.class).hasMessageContaining("bitácora al iniciar");
        } finally {
            owner.sql("GRANT INSERT ON auditoria_seguridad TO AUDIT_WRITER").update();
        }
    }

    @Test
    void sec035WithholdsContentWhenThePolicyRepositoryIsUnavailable() throws Exception {
        String reader = login("lector-civil", CIVIL_PASSWORD);
        assertThat(get(CONTENT, reader).statusCode()).isEqualTo(200);
        judicial.sql("ALTER TABLE perfil_judicial RENAME TO perfil_judicial_no_disponible").update();
        try {
            assertPolicyUnavailable(get(CONTENT, reader));
        } finally {
            judicial.sql("ALTER TABLE perfil_judicial_no_disponible RENAME TO perfil_judicial").update();
        }
        assertThat(get(CONTENT, reader).statusCode()).isEqualTo(200);
    }

    @Test
    void sec035WithholdsContentWhenAnActiveGrantCannotBeRead() throws Exception {
        String beneficiary = login("consulta-demo", BASIC_PASSWORD);
        String grantor = login("lector-civil", CIVIL_PASSWORD);
        receipt(create(grantor, CIVIL_CASE, "consulta-demo", 30));
        assertThat(get(CONTENT, beneficiary).statusCode()).isEqualTo(200);
        var owner = database(AuditDatabase.OWNER, OWNER_PASSWORD);
        owner.sql("REVOKE SELECT ON delegacion_causa FROM AUDIT_WRITER").update();
        try {
            assertPolicyUnavailable(get(CONTENT, beneficiary));
        } finally {
            owner.sql("GRANT SELECT ON delegacion_causa TO AUDIT_WRITER").update();
        }
        assertThat(get(CONTENT, beneficiary).statusCode()).isEqualTo(200);
    }

    private void assertPolicyUnavailable(HttpResponse<String> response) {
        assertUnavailableDelivery(response, "RESERVED_CONTENT_ACCESS");
    }

    private void assertUnavailableDelivery(HttpResponse<String> response, String action) {
        assertNoAttachment(response, 503);
        assertThat(eventCount(requestId(response), action, "UNAVAILABLE")).isEqualTo(1);
        assertThat(eventCount(requestId(response), action, "RELEASE_AUTHORIZED")).isZero();
    }

    private static void assertNoAttachment(HttpResponse<String> response, int status) {
        assertEmpty(response, status);
        assertThat(response.headers().firstValue("Cache-Control").orElse("")).contains("no-store");
        assertThat(response.headers().firstValue("Content-Disposition")).isEmpty();
    }

    /**
     * Propósito: medir 1, 10, 25 y 50 sesiones sin apagar autorización, posesión ni auditoría.
     * Detalle: abre 50 sesiones sintéticas, separa el presupuesto de login y de contenido con el reloj de prueba, y escribe los CSV del ensayo.
     * Observación: 25 y 50 no sustituyen el cierre publicado de G7, que sigue siendo 1 y 10. Con 25 y 50 cada sesión mide al menos una operación porque 40 no alcanza para repartir.
     */
    @Test
    @EnabledIfEnvironmentVariable(named = "UNIJUD_B08_RESULTS", matches = ".+")
    void measuresPublicAndDelegatedContentOverHttps() throws Exception {
        try (var client = HttpClient.newBuilder().sslContext(benchmarkTls())
                .version(HttpClient.Version.HTTP_1_1).connectTimeout(Duration.ofSeconds(5)).build()) {
            benchmarkClient = client;
            if (largeAttachment) {
                LargeDocumentFixture.seed(application, CIVIL_CASE);
            }
            String civilPassword = secretoLaboratorio("sistema/POC_RESERVED_CIVIL_PASSWORD");
            String civilTotp = secretoLaboratorio("sistema/POC_RESERVED_CIVIL_TOTP_SECRET");
            String consultaPassword = secretoLaboratorio("sistema/POC_LOGIN_PASSWORD");
            String consultaTotp = secretoLaboratorio("sistema/POC_LOGIN_TOTP_SECRET");
            String grantor = loginConSemilla("lector-civil", civilPassword, civilTotp);
            var alta = create(grantor, CIVIL_CASE, "consulta-demo", 30);
            boolean reservada = alta.statusCode() == 201;
            var users = new ArrayList<String>();
            for (int i = 0; i < 50; i++) {
                if (i > 0 && i % 19 == 0) {
                    fixtureNow.updateAndGet(now -> now.plusSeconds(60));
                }
                users.add(loginConSemilla("consulta-demo", consultaPassword, consultaTotp));
            }
            var output = Path.of(System.getenv("UNIJUD_B08_RESULTS"));
            Files.createDirectories(output);
            var samples = new ArrayList<String>();
            var runs = new ArrayList<String>();
            samples.add("flujo,concurrencia,repeticion,etapa,latencia_ns");
            runs.add("flujo,concurrencia,repeticion,operaciones,errores,eventos_faltantes,duracion_ns,cpu_proceso_ns,heap_antes_bytes,heap_despues_bytes,warmup,respuesta_bytes");
            for (int concurrency : List.of(1, 10, 25, 50)) {
                for (String flow : List.of("publica", "reservada")) {
                    if ("reservada".equals(flow) && !reservada) {
                        runs.add(flow + "," + concurrency + ",0,0,1,0,0,0,0,0,0,0");
                        continue;
                    }
                    var active = users.subList(0, concurrency);
                    try (var workers = Executors.newFixedThreadPool(concurrency)) {
                        for (int repeat = 1; repeat <= 2; repeat++) {
                            fixtureNow.updateAndGet(now -> now.plusSeconds(60));
                            runWave(workers, active, flow, 10);
                            fixtureNow.updateAndGet(now -> now.plusSeconds(60));
                            var runtime = Runtime.getRuntime();
                            long heap = runtime.totalMemory() - runtime.freeMemory();
                            long cpu = processCpu();
                            long start = System.nanoTime();
                            PerformanceMeasurements.begin();
                            List<Measurement> observations;
                            List<String> stages;
                            try {
                                observations = runWave(workers, active, flow, 40);
                            } finally {
                                stages = PerformanceMeasurements.end();
                            }
                            long duration = System.nanoTime() - start;
                            long cpuUsed = processCpu() - cpu;
                            long heapAfter = runtime.totalMemory() - runtime.freeMemory();
                            String prefix = flow + "," + concurrency + "," + repeat + ",";
                            for (var sample : observations) {
                                samples.add(prefix + "extremo_a_extremo," + sample.total());
                                samples.add(prefix + "http_final," + sample.finalRequest());
                            }
                            stages.forEach(stage -> samples.add(prefix + stage));
                            long missing = observations.stream().filter(sample -> sample.auditId() != null
                                    && eventCount(sample.auditId(), "RESERVED_CONTENT_ACCESS", "RELEASE_AUTHORIZED") != 1).count();
                            runs.add(prefix + observations.size() + ",0," + missing + "," + duration + "," + cpuUsed
                                    + "," + heap + "," + heapAfter + ",10," + observations.getFirst().bytes());
                            assertThat(missing).isZero();
                        }
                    }
                }
            }
            Files.write(output.resolve("latencias.csv"), samples);
            Files.write(output.resolve("ejecuciones.csv"), runs);
            var os = (com.sun.management.OperatingSystemMXBean) java.lang.management.ManagementFactory.getOperatingSystemMXBean();
            Files.write(output.resolve("entorno.txt"), List.of("utc=" + Instant.now(),
                    "os=" + os.getName() + " " + os.getVersion() + " " + os.getArch(),
                    "java=" + Runtime.version(), "procesadores=" + os.getAvailableProcessors(),
                    "ram_bytes=" + os.getTotalMemorySize(), "heap_max_bytes=" + Runtime.getRuntime().maxMemory(),
                    "grant_alta=" + alta.statusCode(),
                    "reservada=" + (reservada ? "ejecutada" : "bloqueada")));
        } finally {
            benchmarkClient = null;
        }
    }

    /**
     * Propósito: ejecutar una tanda concurrente sin bajar de una operación por sesión.
     * Detalle: reparte las operaciones entre las sesiones y espera hasta 120 segundos.
     * Observación: con 25 o 50 sesiones la división entera de 40 dejaría la tanda en cero, así que cada sesión hace al menos una.
     */
    private List<Measurement> runWave(java.util.concurrent.ExecutorService workers, List<String> users, String flow,
            int operations) throws Exception {
        var jobs = new ArrayList<Callable<List<Measurement>>>();
        for (String user : users) {
            jobs.add(() -> {
                var observations = new ArrayList<Measurement>();
                int perUser = Math.max(1, operations / users.size());
                for (int i = 0; i < perUser; i++) {
                    long start = System.nanoTime();
                    boolean reserved = flow.equals("reservada");
                    String signature = reserved ? proof(CONTENT, user) : null;
                    long finalStart = System.nanoTime();
                    var response = reserved ? signedGet(CONTENT, user, signature)
                            : get("/api/v1/causas/publicas?rit=C-100-2026", user);
                    long end = System.nanoTime();
                    assertThat(response.statusCode()).isEqualTo(200);
                    if (reserved) {
                        if (largeAttachment) {
                            assertThat(LargeDocumentFixture.matches(response.body())).isTrue();
                        } else {
                            assertThat(response.body()).startsWith("Documento sintético UNIJUD");
                        }
                    } else {
                        assertThat(new JSONObject(response.body()).getString("rit")).isEqualTo("C-100-2026");
                    }
                    observations.add(new Measurement(end - start, end - finalStart,
                            reserved ? requestId(response) : null, response.body().getBytes(StandardCharsets.UTF_8).length));
                }
                return observations;
            });
        }
        var observations = new ArrayList<Measurement>();
        for (var future : workers.invokeAll(jobs, 120, TimeUnit.SECONDS)) {
            observations.addAll(future.get());
        }
        return observations;
    }

    private static long processCpu() {
        return ProcessHandle.current().info().totalCpuDuration().orElseThrow().toNanos();
    }

    private static SSLContext benchmarkTls() throws Exception {
        var store = KeyStore.getInstance("PKCS12");
        try (var input = Files.newInputStream(Path.of(System.getenv("UNIJUD_B08_TLS_STORE")))) {
            store.load(input, System.getenv("UNIJUD_B08_TLS_PASSWORD").toCharArray());
        }
        var trusted = KeyStore.getInstance("PKCS12");
        trusted.load(null, null);
        trusted.setCertificateEntry("benchmark", store.getCertificate("benchmark"));
        var trust = TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm());
        trust.init(trusted);
        var ssl = SSLContext.getInstance("TLS");
        ssl.init(null, trust.getTrustManagers(), null);
        return ssl;
    }

    private record Measurement(long total, long finalRequest, String auditId, int bytes) {}

    @Test
    void sec022DeniesSearchForUnauthenticatedAndNonAuditorSessions() throws Exception {
        assertEmpty(get(SEARCH, null), 401);
        String consultation = login("consulta-demo", BASIC_PASSWORD);
        assertEmpty(get(SEARCH, consultation), 403);
        var malformedSearch = get(SEARCH + "?limite=no-es-numero&accion=INVALUIDA", consultation);
        assertEmpty(malformedSearch, 403);
        assertThat(eventCount(requestId(malformedSearch), "AUDIT_QUERY_EXECUTED", "DENIED")).isEqualTo(1);
        assertEmpty(get(SEARCH, login("lector-civil", CIVIL_PASSWORD)), 403);
        assertEmpty(get(CONTENT, login("auditor-demo", AUDITOR_PASSWORD)), 403);
    }

    @Test
    void sec023FiltersSearchAndCommitsItsOwnCorrelatedEventBeforeReply() throws Exception {
        String reader = login("lector-civil", CIVIL_PASSWORD);
        String auditor = login("auditor-demo", AUDITOR_PASSWORD);
        String from = fixtureNow.get().minusSeconds(30).toString();

        var delivery = get(CONTENT, reader);
        assertThat(delivery.statusCode()).isEqualTo(200);
        assertThat(delivery.body().startsWith("Documento sintético UNIJUD")).isTrue();
        assertThat(delivery.headers().firstValue("Content-Disposition")).hasValue("attachment; filename=\"documento-sintetico.txt\"");

        String filters = "?usuario=lector-civil&desde=" + encode(from) + "&hasta=" + encode(fixtureNow.get().plusSeconds(10).toString())
                + "&accion=RESERVED_CONTENT_ACCESS"
                + "&resultado=RELEASE_AUTHORIZED&limite=1";
        var search = get(SEARCH + filters, auditor);
        assertThat(search.statusCode()).isEqualTo(200);
        assertThat(search.headers().firstValue("Cache-Control")).hasValue("no-store");
        assertThat(search.body().contains(delivery.body()) || search.body().contains(reader)).isFalse();
        var events = new JSONArray(search.body());
        assertThat(events.length()).isEqualTo(1);
        var event = events.getJSONObject(0);
        assertThat(event.getString("solicitudId")).isEqualTo(requestId(delivery));
        assertThat(event.isNull("dispositivoRef")).isTrue();
        assertThat(event.isNull("ip")).isTrue();
        assertThat(event.isNull("agente")).isTrue();
        assertThat(event.isNull("sesionRef")).isTrue();
        assertThat(event.isNull("recurso")).isTrue();
        assertThat(eventCount(requestId(search), "AUDIT_QUERY_EXECUTED", "COMPLETED")).isEqualTo(1);
        assertThat(eventCount(requestId(delivery), "RESERVED_CONTENT_ACCESS", "RELEASE_AUTHORIZED")).isEqualTo(1);

        var missing = get(SEARCH + "?dispositivo=equipo-sin-registro&limite=1&offset=1", auditor);
        assertThat(missing.statusCode()).isEqualTo(200);
        assertThat(new JSONArray(missing.body()).length()).isZero();
        assertEmpty(get(SEARCH + "?limite=101", auditor), 400);
        assertEmpty(get(SEARCH + "?desde=%2B1000000000-01-01T00:00:00Z", auditor), 400);
    }

    @Test
    @ExtendWith(OutputCaptureExtension.class)
    void sec024WithholdsDocumentAndSearchResultsWhenAuditWriteIsUnavailable(CapturedOutput output) throws Exception {
        String reader = login("lector-civil", CIVIL_PASSWORD);
        String auditor = login("auditor-demo", AUDITOR_PASSWORD);
        assertEmpty(get(VERIFICATION, reader), 204);
        var delivered = get(CONTENT, reader);
        assertThat(delivered.statusCode()).isEqualTo(200);
        assertThat(delivered.body()).isNotBlank();

        var administrator = database(AuditDatabase.OWNER, OWNER_PASSWORD);
        administrator.sql("REVOKE INSERT ON auditoria_seguridad FROM AUDIT_WRITER").update();
        try {
            var blocked = get(CONTENT, reader);
            assertEmpty(blocked, 503);
            assertThat(blocked.headers().firstValue("Content-Disposition")).isEmpty();
            assertThat(blocked.headers().firstValue("Cache-Control")).hasValue("no-store");
            assertThat(eventCount(requestId(blocked), "RESERVED_CONTENT_ACCESS", "RELEASE_AUTHORIZED")).isZero();
            var blockedSearch = get(SEARCH, auditor);
            assertEmpty(blockedSearch, 503);
            for (var denied : List.of(blocked, blockedSearch)) {
                String requestMarker = "[solicitud:" + requestId(denied) + "]";
                assertThat(output.getAll().lines().anyMatch(line -> line.contains(requestMarker)
                        && line.contains("No se pudo confirmar el registro de auditoría.")))
                        .as("la advertencia operativa incluye el identificador de la respuesta")
                        .isTrue();
            }
        } finally {
            administrator.sql("GRANT INSERT ON auditoria_seguridad TO AUDIT_WRITER").update();
        }

        var restored = get(CONTENT, reader);
        assertThat(restored.statusCode()).isEqualTo(200);
        assertThat(eventCount(requestId(restored), "RESERVED_CONTENT_ACCESS", "RELEASE_AUTHORIZED")).isEqualTo(1);
        var sensitive = List.of(CIVIL_PASSWORD, AUDITOR_PASSWORD, OWNER_PASSWORD, WRITER_PASSWORD, READER_PASSWORD,
                SyntheticTotp.CIVIL, SyntheticTotp.AUDITOR, fixtureKey,
                reader.substring(reader.indexOf('=') + 1), auditor.substring(auditor.indexOf('=') + 1), delivered.body());
        assertThat(sensitive.stream().noneMatch(output.getAll()::contains))
                .as("los logs operacionales excluyen credenciales, semillas TOTP, KEK, sesiones y el adjunto")
                .isTrue();
    }

    @Test
    void unavailableAuditReaderRecordsItsFailureWithoutReturningEvents() throws Exception {
        String auditor = login("auditor-demo", AUDITOR_PASSWORD);
        var administrator = database(AuditDatabase.OWNER, OWNER_PASSWORD);
        HttpResponse<String> blocked;
        administrator.sql("REVOKE SELECT ON auditoria_seguridad FROM AUDIT_READER").update();
        try {
            blocked = get(SEARCH, auditor);
            assertEmpty(blocked, 503);
        } finally {
            administrator.sql("GRANT SELECT ON auditoria_seguridad TO AUDIT_READER").update();
        }
        assertThat(eventCount(requestId(blocked), "AUDIT_QUERY_EXECUTED", "UNAVAILABLE")).isEqualTo(1);
    }

    @Test
    void deliveryFailsClosedWhenAuditFlushIsDeferred() throws Exception {
        String reader = login("lector-civil", CIVIL_PASSWORD);
        assertThat(get(CONTENT, reader).statusCode()).isEqualTo(200);
        var administrator = database(AuditDatabase.OWNER, OWNER_PASSWORD);
        administrator.sql("SET WRITE_DELAY 500").update();
        try {
            var blocked = get(CONTENT, reader);
            assertEmpty(blocked, 503);
            assertThat(eventCount(requestId(blocked), "RESERVED_CONTENT_ACCESS", "RELEASE_AUTHORIZED")).isZero();
        } finally {
            administrator.sql("SET WRITE_DELAY 0").update();
        }
    }

    @Test
    void auditWriterCannotReadUpdateOrDeleteAndSearchReaderCannotAppend() throws Exception {
        assertThat(database(AuditDatabase.OWNER, OWNER_PASSWORD).sql("""
                        SELECT SETTING_VALUE FROM INFORMATION_SCHEMA.SETTINGS WHERE SETTING_NAME = 'WRITE_DELAY'
                        """).query(String.class).list()).isNotEmpty().containsOnly("0");
        var writer = auditStorage.writer();
        var reader = auditStorage.reader();
        assertThatThrownBy(() -> writer.sql("SELECT COUNT(*) FROM auditoria_seguridad").query(Long.class).single())
                .isInstanceOf(org.springframework.dao.DataAccessException.class);
        assertThatThrownBy(() -> writer.sql("UPDATE auditoria_seguridad SET resultado = 'DENIED' WHERE 1 = 0").update())
                .isInstanceOf(org.springframework.dao.DataAccessException.class);
        assertThatThrownBy(() -> writer.sql("DELETE FROM auditoria_seguridad WHERE 1 = 0").update())
                .isInstanceOf(org.springframework.dao.DataAccessException.class);
        assertThatThrownBy(() -> reader.sql("INSERT INTO auditoria_seguridad SELECT * FROM auditoria_seguridad WHERE 1 = 0").update())
                .isInstanceOf(org.springframework.dao.DataAccessException.class);
    }

    @Test
    void publicCaseCreationStoresServerCourtAndAuditsTheInsert() throws Exception {
        String reader = login("lector-civil", CIVIL_PASSWORD);
        String consultation = login("consulta-demo", BASIC_PASSWORD);
        var input = new JSONObject().put("rit", "C-520-2026").put("estado", "Terminada");
        assertEmpty(mutation("/api/v1/causas/publicas", reader, input), 403);
        var created = mutation("/api/v1/causas/publicas", consultation, input);
        assertThat(created.statusCode()).isEqualTo(201);
        assertThat(created.headers().firstValue("Cache-Control")).hasValue("no-store");
        var body = new JSONObject(created.body());
        assertThat(body.getString("rit")).isEqualTo("C-520-2026");
        assertThat(body.getString("tipoProcedimiento")).isEqualTo("Civil");
        assertThat(body.getString("tribunal")).isEqualTo("Tribunal civil de prueba");
        assertThat(body.getString("estado")).isEqualTo("Terminada");
        assertThat(eventCount(requestId(created), "PUBLIC_CASE_CREATED", "COMPLETED")).isEqualTo(1);
        assertThat(get("/api/v1/causas/publicas?rit=C-520-2026", consultation).statusCode()).isEqualTo(200);
        assertEmpty(mutation("/api/v1/causas/publicas", consultation, input), 409);
        assertEmpty(mutation("/api/v1/causas/publicas", consultation,
                new JSONObject().put("rit", "C-100-2026").put("estado", "En tramitación")), 409);
        assertEmpty(mutation("/api/v1/causas/reservadas", reader, new JSONObject().put("rit", "C-520-2026")), 409);
        assertThat(judicial.sql("SELECT COUNT(*) FROM causa_publica WHERE rit = 'C-520-2026'").query(Long.class).single()).isEqualTo(1);
    }

    @Test
    void reservedCaseCreationStaysHiddenFromPublicLookup() throws Exception {
        String consultation = login("consulta-demo", BASIC_PASSWORD);
        String civil = login("lector-civil", CIVIL_PASSWORD);
        String labor = login("lector-laboral", LABOR_PASSWORD);
        assertEmpty(mutation("/api/v1/causas/reservadas", consultation, new JSONObject().put("rit", "C-521-2026")), 403);
        var created = mutation("/api/v1/causas/reservadas", civil, new JSONObject().put("rit", "C-521-2026"));
        assertThat(created.statusCode()).isEqualTo(201);
        assertThat(created.headers().firstValue("Cache-Control")).hasValue("no-store");
        var body = new JSONObject(created.body());
        assertThat(body.length()).isEqualTo(2);
        assertThat(body.has("tribunal")).isFalse();
        assertThat(body.getString("rit")).isEqualTo("C-521-2026");
        assertThat(body.getString("clasificacion")).isEqualTo("RESERVADA");
        assertThat(eventCount(requestId(created), "RESERVED_CASE_CREATED", "COMPLETED")).isEqualTo(1);
        assertThat(get("/api/v1/causas/reservadas?rit=C-521-2026", civil).statusCode()).isEqualTo(200);
        assertEmpty(get("/api/v1/causas/reservadas?rit=C-521-2026", labor), 403);
        assertEmpty(get("/api/v1/causas/publicas?rit=C-521-2026", consultation), 404);
        assertEmpty(mutation("/api/v1/causas/publicas", consultation,
                new JSONObject().put("rit", "C-310-2026").put("estado", "En tramitación")), 409);
        assertThat(judicial.sql("SELECT COUNT(*) FROM documento_reservado WHERE rit = 'C-521-2026'").query(Long.class).single()).isZero();
        assertThat(judicial.sql("SELECT tribunal_id FROM causa_restringida WHERE rit = 'C-521-2026'").query(String.class).single())
                .isEqualTo("CIVIL-01");
        assertThat(judicial.sql("SELECT clasificacion FROM causa_restringida WHERE rit = 'C-521-2026'").query(String.class).single())
                .isEqualTo("RESERVADA");
    }

    @Test
    void sec008DelegationEnablesOnlyTheGrantedCauseDuringAnExistingSession() throws Exception {
        String beneficiary = login("consulta-demo", BASIC_PASSWORD);
        assertEmpty(get(RESERVED_CASE + CIVIL_CASE, beneficiary), 403);
        String grantor = login("lector-civil", CIVIL_PASSWORD);

        var response = create(grantor, CIVIL_CASE, "consulta-demo", 30);
        var grant = receipt(response);
        assertThat(Instant.parse(grant.getString("expira"))).isEqualTo(fixtureNow.get().plus(Duration.ofMinutes(30)));
        assertThat(eventCount(requestId(response), "GRANT_CREATED", "COMPLETED")).isEqualTo(1);
        assertThat(grantEventCount(grant.getString("id"), "GRANT_CREATED")).isEqualTo(1);
        assertThat(get(RESERVED_CASE + CIVIL_CASE, beneficiary).statusCode()).isEqualTo(200);
        assertEmpty(get(VERIFICATION, beneficiary), 204);
        assertThat(get(CONTENT, beneficiary).statusCode()).isEqualTo(200);
        assertEmpty(get(RESERVED_CASE + "O-410-2026", beneficiary), 403);
        assertEmpty(mutation("/api/v1/sesion/logout", beneficiary, null), 204);
        assertEmpty(send(request(CONTENT, beneficiary).GET().build()), 401);
    }

    @Test
    void sec009DelegationExpiresAtItsBoundaryWithoutChangingTheSession() throws Exception {
        String beneficiary = login("consulta-demo", BASIC_PASSWORD);
        String grantor = login("lector-civil", CIVIL_PASSWORD);
        var grant = receipt(create(grantor, CIVIL_CASE, "consulta-demo", 30));
        Instant expires = Instant.parse(grant.getString("expira"));
        while (Duration.between(fixtureNow.get(), expires).compareTo(Duration.ofMinutes(14)) > 0) {
            fixtureNow.updateAndGet(now -> now.plus(Duration.ofMinutes(14)));
            assertEmpty(get("/api/v1/sesion", beneficiary), 204);
        }
        fixtureNow.set(expires.minusNanos(1));
        assertThat(get(RESERVED_CASE + CIVIL_CASE, beneficiary).statusCode()).isEqualTo(200);

        fixtureNow.set(expires);
        assertEmpty(get("/api/v1/sesion", beneficiary), 204);
        assertEmpty(get(RESERVED_CASE + CIVIL_CASE, beneficiary), 403);
        assertEmpty(get(VERIFICATION, beneficiary), 403);
        assertEmpty(get(CONTENT, beneficiary), 403);
    }

    @Test
    void sec010ConcurrentRevocationsEmitOneEventAndBlockSubsequentRequests() throws Exception {
        String beneficiary = login("consulta-demo", BASIC_PASSWORD);
        String grantor = login("lector-civil", CIVIL_PASSWORD);
        var grant = receipt(create(grantor, CIVIL_CASE, "consulta-demo", 30));
        String path = revocation(grant);
        assertThat(get(RESERVED_CASE + CIVIL_CASE, beneficiary).statusCode()).isEqualTo(200);
        assertEmpty(mutation(path, beneficiary, null), 403);

        try (var workers = Executors.newFixedThreadPool(2)) {
            var first = workers.submit(() -> mutation(path, grantor, null));
            var second = workers.submit(() -> mutation(path, grantor, null));
            assertEmpty(first.get(15, TimeUnit.SECONDS), 204);
            assertEmpty(second.get(15, TimeUnit.SECONDS), 204);
        }
        assertThat(grantEventCount(grant.getString("id"), "GRANT_REVOKED")).isEqualTo(1);
        assertEmpty(get("/api/v1/sesion", beneficiary), 204);
        assertEmpty(get(RESERVED_CASE + CIVIL_CASE, beneficiary), 403);
        assertEmpty(get(VERIFICATION, beneficiary), 403);
        assertEmpty(get(CONTENT, beneficiary), 403);
    }

    @Test
    void sec006DeniesDirectContentLinkWithoutPermission() throws Exception {
        String consultation = login("consulta-demo", BASIC_PASSWORD);
        var denied = send(request(CONTENT, consultation).header("X-Device-Proof", "forjada").GET().build());
        assertEmpty(denied, 403);
        assertThat(denied.headers().firstValue("Content-Disposition")).isEmpty();
        assertThat(denied.body()).doesNotContain("Documento sintético");
    }

    @Test
    void sec007DeniesAdministrativeGrantWithoutAuthority() throws Exception {
        var body = grantInput(CIVIL_CASE, "soporte-demo", 30);
        assertEmpty(mutation(EXCEPTION_GRANTS, login("lector-civil", CIVIL_PASSWORD), body), 403);
        assertEmpty(mutation(EXCEPTION_GRANTS, login("consulta-demo", BASIC_PASSWORD), body), 403);
    }

    @Test
    void sec011DeniesSelfGrant() throws Exception {
        assertEmpty(create(login("lector-civil", CIVIL_PASSWORD), CIVIL_CASE, "lector-civil", 30), 403);
    }

    @Test
    void sec012DeniesDelegationOutsideScopeAndDuration() throws Exception {
        String grantor = login("lector-civil", CIVIL_PASSWORD);
        assertEmpty(create(grantor, "O-410-2026", "consulta-demo", 30), 403);
        assertEmpty(create(grantor, CIVIL_CASE, "consulta-demo", 31), 400);
    }

    @Test
    void sec015RejectsUnknownDelegationFields() throws Exception {
        String grantor = login("lector-civil", CIVIL_PASSWORD);
        var body = grantInput(CIVIL_CASE, "consulta-demo", 30).put("rol", "LECTOR_RESERVADO").put("tribunal", "CIVIL-01");
        assertEmpty(mutation(DELEGATIONS, grantor, body), 400);
        assertEmpty(get(RESERVED_CASE + CIVIL_CASE, login("consulta-demo", BASIC_PASSWORD)), 403);
    }

    @Test
    void delegateCannotSubdelegateAndGrantorCannotExceedScopeOrDuration() throws Exception {
        String beneficiary = login("consulta-demo", BASIC_PASSWORD);
        String grantor = login("lector-civil", CIVIL_PASSWORD);
        assertEmpty(create(grantor, CIVIL_CASE, "lector-civil", 30), 403);
        assertEmpty(create(grantor, "O-410-2026", "consulta-demo", 30), 403);
        assertEmpty(create(grantor, CIVIL_CASE, "consulta-demo", 31), 400);
        assertEmpty(post(DELEGATIONS, grantInput(CIVIL_CASE, "consulta-demo", 20), grantor, null), 403);
        receipt(create(grantor, CIVIL_CASE, "consulta-demo", 30));

        judicial.sql("INSERT INTO perfil_judicial (usuario, rol, tribunal_id) VALUES ('destino-sintetico', 'CONSULTA', 'CIVIL-01')").update();
        try {
            assertEmpty(create(beneficiary, CIVIL_CASE, "destino-sintetico", 15), 403);
        } finally {
            judicial.sql("DELETE FROM perfil_judicial WHERE usuario = 'destino-sintetico'").update();
        }
    }

    @Test
    void delegationIsReevaluatedWhenTheGrantorLosesAuthority() throws Exception {
        String beneficiary = login("consulta-demo", BASIC_PASSWORD);
        String grantor = login("lector-civil", CIVIL_PASSWORD);
        var grant = receipt(create(grantor, CIVIL_CASE, "consulta-demo", 30));
        assertThat(get(RESERVED_CASE + CIVIL_CASE, beneficiary).statusCode()).isEqualTo(200);
        judicial.sql("UPDATE perfil_judicial SET rol = 'ADMIN_PERMISOS' WHERE usuario = 'lector-civil'").update();
        try {
            assertEmpty(get(RESERVED_CASE + CIVIL_CASE, beneficiary), 403);
            assertEmpty(get(CONTENT, beneficiary), 403);
            assertEmpty(create(grantor, CIVIL_CASE, "consulta-demo", 30), 403);
            assertEmpty(mutation(revocation(grant), grantor, null), 204);
        } finally {
            judicial.sql("UPDATE perfil_judicial SET rol = 'LECTOR_RESERVADO' WHERE usuario = 'lector-civil'").update();
        }
        assertEmpty(get(RESERVED_CASE + CIVIL_CASE, beneficiary), 403);
    }

    @Test
    void grantAndRevocationRollBackWhenTheDurableAuditEventCannotBeInserted() throws Exception {
        String beneficiary = login("consulta-demo", BASIC_PASSWORD);
        String grantor = login("lector-civil", CIVIL_PASSWORD);
        var owner = database(AuditDatabase.OWNER, OWNER_PASSWORD);
        long original = owner.sql("SELECT COUNT(*) FROM delegacion_causa").query(Long.class).single();
        owner.sql("REVOKE INSERT ON auditoria_seguridad FROM AUDIT_WRITER").update();
        try {
            assertEmpty(create(grantor, CIVIL_CASE, "consulta-demo", 30), 503);
            assertThat(owner.sql("SELECT COUNT(*) FROM delegacion_causa").query(Long.class).single()).isEqualTo(original);
            assertEmpty(get(RESERVED_CASE + CIVIL_CASE, beneficiary), 403);
        } finally {
            owner.sql("GRANT INSERT ON auditoria_seguridad TO AUDIT_WRITER").update();
        }

        var grant = receipt(create(grantor, CIVIL_CASE, "consulta-demo", 30));
        var id = grant.getString("id");
        owner.sql("REVOKE INSERT ON auditoria_seguridad FROM AUDIT_WRITER").update();
        try {
            assertEmpty(mutation(revocation(grant), grantor, null), 503);
            assertThat(owner.sql("SELECT COUNT(*) FROM revocacion_delegacion WHERE delegacion_id = :id")
                    .param("id", UUID.fromString(id)).query(Long.class).single()).isZero();
            assertThat(get(RESERVED_CASE + CIVIL_CASE, beneficiary).statusCode()).isEqualTo(200);
            assertThat(grantEventCount(id, "GRANT_REVOKED")).isZero();
        } finally {
            owner.sql("GRANT INSERT ON auditoria_seguridad TO AUDIT_WRITER").update();
        }
        assertEmpty(mutation(revocation(grant), grantor, null), 204);
        assertThat(grantEventCount(id, "GRANT_REVOKED")).isEqualTo(1);
        assertEmpty(get(RESERVED_CASE + CIVIL_CASE, beneficiary), 403);
    }

    @Test
    void sec020SupportWithoutGrantGetsOnlyTheDefaultSyntheticFixture() throws Exception {
        String support = login("soporte-demo", SUPPORT_PASSWORD);
        var simulation = get("/api/v1/simulacion", support);
        assertThat(simulation.statusCode()).isEqualTo(200);
        assertThat(new JSONObject(simulation.body()).getString("modo")).isEqualTo("SINTETICO");
        assertEmpty(get(EXCEPTION + CIVIL_CASE, support), 403);
        assertEmpty(get(CONTENT, support), 403);
        assertEmpty(mutation(EXCEPTION_GRANTS, support, grantInput(CIVIL_CASE, "soporte-demo", 10)), 403);
    }

    @Test
    void sec021AdministrativeGrantUnlocksOnlyTheAuditedFixtureWithinItsWindow() throws Exception {
        String admin = login("admin-demo", ADMIN_PASSWORD);
        String support = login("soporte-demo", SUPPORT_PASSWORD);
        var invalid = grantInput(CIVIL_CASE, "soporte-demo", 10);
        invalid.remove("ticket");
        assertEmpty(mutation(EXCEPTION_GRANTS, admin, invalid), 400);
        assertEmpty(mutation(EXCEPTION_GRANTS, admin, grantInput(CIVIL_CASE, "admin-demo", 10)), 403);
        assertEmpty(mutation(EXCEPTION_GRANTS, admin, grantInput("O-410-2026", "soporte-demo", 10)), 403);

        var grant = receipt(mutation(EXCEPTION_GRANTS, admin, grantInput(CIVIL_CASE, "soporte-demo", 10)));
        assertThat(grantEventCount(grant.getString("id"), "EXCEPTIONAL_ACCESS_GRANTED")).isEqualTo(1);
        var served = get(EXCEPTION + CIVIL_CASE, support);
        assertThat(served.statusCode()).isEqualTo(200);
        assertThat(served.body().startsWith("Documento sintético UNIJUD")).isTrue();
        assertThat(eventCount(requestId(served), "SIMULATION_ACCESS", "RELEASE_AUTHORIZED")).isEqualTo(1);
        assertEmpty(get(EXCEPTION + "O-410-2026", support), 403);
        assertEmpty(get(EXCEPTION + CIVIL_CASE, admin), 403);
        assertEmpty(get(CONTENT, support), 403);
        fixtureNow.set(Instant.parse(grant.getString("expira")));
        assertEmpty(get(EXCEPTION + CIVIL_CASE, support), 403);

        var active = receipt(mutation(EXCEPTION_GRANTS, admin, grantInput(CIVIL_CASE, "soporte-demo", 10)));
        assertThat(get(EXCEPTION + CIVIL_CASE, support).statusCode()).isEqualTo(200);
        assertEmpty(mutation(revocation(active), admin, null), 204);
        assertThat(grantEventCount(active.getString("id"), "GRANT_REVOKED")).isEqualTo(1);
        assertEmpty(get(EXCEPTION + CIVIL_CASE, support), 403);
        assertEmpty(get("/api/v1/sesion", support), 204);
    }

    private long grantEventCount(String id, String action) {
        return database(AuditDatabase.READER, READER_PASSWORD).sql("""
                        SELECT COUNT(*) FROM auditoria_seguridad WHERE decision_id = :id AND accion = :action
                        """).param("id", UUID.fromString(id)).param("action", action).query(Long.class).single();
    }

    private HttpResponse<String> create(String cookie, String rit, String beneficiary, int minutes) throws Exception {
        return mutation(DELEGATIONS, cookie, grantInput(rit, beneficiary, minutes));
    }

    private static JSONObject grantInput(String rit, String beneficiary, int minutes) throws org.json.JSONException {
        return new JSONObject().put("rit", rit).put("beneficiario", beneficiary).put("duracionMinutos", minutes)
                .put("motivo", "Revisión de fixture sintético").put("ticket", "POC-006");
    }

    private static JSONObject receipt(HttpResponse<String> response) throws Exception {
        assertThat(response.statusCode()).isEqualTo(201);
        return new JSONObject(response.body());
    }

    private static String revocation(JSONObject receipt) throws Exception {
        return DELEGATIONS + "/" + receipt.getString("id") + "/revocacion";
    }

    private HttpResponse<String> mutation(String path, String cookie, JSONObject body) throws Exception {
        var tokenResponse = get("/api/v1/csrf", cookie);
        assertThat(tokenResponse.statusCode()).isEqualTo(200);
        return post(path, body, cookie, new JSONObject(tokenResponse.body()));
    }

    private HttpResponse<String> post(String path, JSONObject body, String cookie, JSONObject token) throws Exception {
        var builder = request(path, cookie);
        if (body != null) {
            builder.header("Content-Type", "application/json");
        }
        if (token != null) {
            builder.header(token.getString("headerName"), token.getString("token"));
        }
        return send(builder.POST(body == null ? HttpRequest.BodyPublishers.noBody()
                : HttpRequest.BodyPublishers.ofString(body.toString())).build());
    }

    private long eventCount(String requestId, String action, String outcome) {
        String password = System.getenv("UNIJUD_B08_RESULTS") != null
                ? secretoLaboratorio("bd/POC_AUDIT_DB_READER_PASSWORD") : READER_PASSWORD;
        return database(AuditDatabase.READER, password).sql("""
                        SELECT COUNT(*) FROM auditoria_seguridad
                        WHERE correlacion = :request AND accion = :action AND motivo LIKE :outcome
                        """)
                .param("request", UUID.fromString(requestId)).param("action", action).param("outcome", outcome + "%")
                .query(Long.class).single();
    }

    private String oneTimeCode(String user) {
        return totp.codeFor(user, fixtureNow);
    }

    /**
     * Propósito: abrir una sesión del ensayo con la credencial que Oracle ya tiene.
     * Detalle: envía usuario, clave de laboratorio y TOTP de esa semilla, y conserva la cookie.
     * Observación: no registra la clave ni la semilla. Sirve solo al ensayo de capacidad.
     */
    private String loginConSemilla(String user, String password, String totpSecret) throws Exception {
        var csrf = get("/api/v1/csrf", null);
        var token = new JSONObject(csrf.body());
        var response = send(request("/api/v1/sesion", sessionCookie(csrf))
                .header(token.getString("headerName"), token.getString("token"))
                .header("Content-Type", "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString("username=" + encode(user) + "&password=" + encode(password)
                        + "&otp=" + totp.codeForSecret(totpSecret, fixtureNow))).build());
        assertEmpty(response, 204);
        String cookie = sessionCookie(response);
        if (DEVICES.containsKey(user)) {
            sessionDevices.put(cookie, DEVICES.get(user));
        }
        return cookie;
    }

    private String login(String user, String password) throws Exception {
        var csrf = get("/api/v1/csrf", null);
        var response = submitCredentials(user, password, csrf);
        assertEmpty(response, 204);
        String cookie = sessionCookie(response);
        if (DEVICES.containsKey(user)) {
            sessionDevices.put(cookie, DEVICES.get(user));
        }
        return cookie;
    }

    private HttpResponse<String> submitCredentials(String user, String password, HttpResponse<String> csrf) throws Exception {
        var token = new JSONObject(csrf.body());
        return send(request("/api/v1/sesion", sessionCookie(csrf))
                .header(token.getString("headerName"), token.getString("token"))
                .header("Content-Type", "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString("username=" + encode(user) + "&password=" + encode(password)
                        + "&otp=" + oneTimeCode(user))).build());
    }

    private HttpResponse<String> get(String path, String cookie) throws Exception {
        if (sessionDevices.containsKey(cookie) && (path.startsWith(CONTENT.substring(0, CONTENT.indexOf('?')) + "?")
                || path.startsWith(EXCEPTION))) {
            return signedGet(path, cookie, proof(path, cookie));
        }
        return send(request(path, cookie).GET().build());
    }

    private String proof(String path, String cookie) throws Exception {
        String operation = path.startsWith(EXCEPTION) ? "EXCEPCIONAL" : "RESERVADO";
        var response = mutation("/api/v1/posesion/desafio?operacion=" + operation + "&" + path.split("\\?", 2)[1], cookie, null);
        assertThat(response.statusCode()).isEqualTo(200);
        var signer = Signature.getInstance("Ed25519");
        signer.initSign(sessionDevices.get(cookie).getPrivate());
        signer.update(new JSONObject(response.body()).getString("mensaje").getBytes(StandardCharsets.UTF_8));
        return Base64.getUrlEncoder().withoutPadding().encodeToString(signer.sign());
    }

    private HttpResponse<String> signedGet(String path, String cookie, String proof) throws Exception {
        return send(request(path, cookie).header("X-Device-Proof", proof).GET().build());
    }

    @Test
    void exportRejectsCrossSiteFetchMetadataWithoutConsumingTheProof() throws Exception {
        String reader = login("lector-civil", CIVIL_PASSWORD);
        String signed = proof(CONTENT, reader);
        var crossSite = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + CONTENT))
                .timeout(Duration.ofSeconds(10))
                .header("Cookie", reader)
                .header("X-Device-Proof", signed)
                .header("Sec-Fetch-Site", "cross-site")
                .header("Sec-Fetch-Mode", "no-cors")
                .header("Sec-Fetch-Dest", "image")
                .GET().build();
        assertEmpty(send(crossSite), 403);
        assertThat(signedGet(CONTENT, reader, signed).statusCode()).isEqualTo(200);

        String auditor = login("auditor-demo", AUDITOR_PASSWORD);
        var missing = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + SEARCH))
                .timeout(Duration.ofSeconds(10))
                .header("Cookie", auditor)
                .GET().build();
        assertEmpty(send(missing), 403);
        assertThat(get(SEARCH, auditor).statusCode()).isEqualTo(200);
    }

    @Test
    void sec027RejectsProofReuseAndBindsItToSessionActionResourceAndExpiry() throws Exception {
        String reader = login("lector-civil", CIVIL_PASSWORD);
        String otherSession = login("lector-civil", CIVIL_PASSWORD);
        String signed = proof(CONTENT, reader);
        assertEmpty(signedGet(CONTENT, otherSession, signed), 403);
        assertEmpty(signedGet(EXCEPTION + CIVIL_CASE, reader, signed), 403);
        assertEmpty(signedGet(CONTENT.replace(CIVIL_CASE, "O-410-2026"), reader, signed), 403);
        assertThat(signedGet(CONTENT, reader, signed).statusCode()).isEqualTo(200);
        assertEmpty(signedGet(CONTENT, reader, signed), 403);
        String expiring = proof(CONTENT, reader);
        fixtureNow.updateAndGet(now -> now.plusSeconds(60));
        assertEmpty(signedGet(CONTENT, reader, expiring), 403);
    }

    @Test
    void sec025CapsDeliveryAndChallengeRequestsAndResetsAfterTheWindow() throws Exception {
        String reader = login("lector-civil", CIVIL_PASSWORD);
        String challenge = "/api/v1/posesion/desafio?operacion=RESERVADO&rit=" + CIVIL_CASE;
        for (int i = 0; i < 8; i++) {
            assertEmpty(send(request(CONTENT, reader).GET().build()), 403);
            assertEmpty(send(request(EXCEPTION + CIVIL_CASE, reader).GET().build()), 403);
            assertEmpty(get(VERIFICATION, reader), 204);
            assertThat(mutation(challenge, reader, null).statusCode()).isEqualTo(200);
        }
        var blocked = send(request(CONTENT, reader).GET().build());
        assertEmpty(blocked, 429);
        assertThat(blocked.headers().firstValue("Retry-After")).hasValue("60");
        assertEmpty(send(request(EXCEPTION + CIVIL_CASE, reader).GET().build()), 429);
        assertEmpty(get(VERIFICATION, reader), 429);
        assertEmpty(mutation(challenge, reader, null), 429);
        fixtureNow.updateAndGet(now -> now.plusSeconds(60));
        assertThat(get(CONTENT, reader).statusCode()).isEqualTo(200);
    }

    private static KeyPair deviceKey() {
        try {
            return KeyPairGenerator.getInstance("Ed25519").generateKeyPair();
        } catch (java.security.GeneralSecurityException unavailable) {
            throw new IllegalStateException(unavailable);
        }
    }

    private HttpRequest.Builder request(String path, String cookie) {
        String scheme = benchmarkClient == null ? "http" : "https";
        var builder = HttpRequest.newBuilder(URI.create(scheme + "://127.0.0.1:" + port + path)).timeout(Duration.ofSeconds(10))
                .header("User-Agent", "Java/21 synthetic-test-data")
                .header("X-Forwarded-For", "198.51.100.1");
        markSameOriginFetch(builder, path);
        if (cookie != null) {
            builder.header("Cookie", cookie);
        }
        return builder;
    }

    private static void markSameOriginFetch(HttpRequest.Builder builder, String path) {
        String servlet = path.split("\\?", 2)[0];
        if (servlet.equals("/api/v1/causas/reservadas/contenido")
                || servlet.equals("/api/v1/simulacion/excepcional/contenido")
                || servlet.equals("/api/v1/auditoria/eventos")) {
            builder.header("Sec-Fetch-Site", "same-origin");
            builder.header("Sec-Fetch-Mode", "cors");
            builder.header("Sec-Fetch-Dest", "empty");
        }
    }

    private HttpResponse<String> send(HttpRequest request) throws Exception {
        if (benchmarkClient != null) {
            return benchmarkClient.send(request, HttpResponse.BodyHandlers.ofString());
        }
        try (var client = HttpClient.newHttpClient()) {
            return client.send(request, HttpResponse.BodyHandlers.ofString());
        }
    }

    private static String sessionCookie(HttpResponse<?> response) {
        return response.headers().allValues("Set-Cookie").stream().filter(value -> value.startsWith("__Host-UNIJUD="))
                .findFirst().orElseThrow().split(";", 2)[0];
    }

    private static String requestId(HttpResponse<?> response) {
        return response.headers().firstValue("X-Request-ID").orElseThrow();
    }

    private static void assertEmpty(HttpResponse<String> response, int status) {
        assertThat(response.statusCode()).isEqualTo(status);
        assertThat(response.body()).isEmpty();
    }

    private static String encode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }

    private static String databasePath() {
        return workingDirectory.resolve("ledger").toString();
    }

    private static JdbcClient database(String user, String password) {
        return JdbcClient.create(AuditDatabase.connect("", databasePath(), user, password, true));
    }

    private static String randomKey() {
        byte[] bytes = new byte[32];
        new SecureRandom().nextBytes(bytes);
        return Base64.getEncoder().encodeToString(bytes);
    }

    @TestConfiguration(proxyBeanMethods = false)
    static class TimeConfiguration {
        @Bean
        static IdentityOutage identityOutage() {
            return new IdentityOutage();
        }
        @Bean
        AtomicReference<Instant> fixtureNow() {
            return new AtomicReference<>(Instant.now());
        }

        @Bean
        @Primary
        Clock fixtureClock(AtomicReference<Instant> fixtureNow) {
            return new Clock() {
                @Override
                public ZoneId getZone() { return ZoneOffset.UTC; }

                @Override
                public Clock withZone(ZoneId zone) { return Clock.fixed(instant(), zone); }

                @Override
                public Instant instant() { return fixtureNow.get(); }
            };
        }
    }

    static final class IdentityOutage implements BeanPostProcessor {
        private volatile boolean unavailable;

        @Override
        public Object postProcessAfterInitialization(Object bean, String name) {
            if ("demoIdentity".equals(name) && bean instanceof UserDetailsService service) {
                return (UserDetailsService) username -> {
                    if (unavailable) {
                        throw new InternalAuthenticationServiceException("Fallo sintético del proveedor de identidad");
                    }
                    return service.loadUserByUsername(username);
                };
            }
            return bean;
        }
    }
}
