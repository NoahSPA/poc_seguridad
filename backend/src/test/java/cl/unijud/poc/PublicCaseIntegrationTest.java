package cl.unijud.poc;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.Arrays;
import java.util.Base64;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;

import org.json.JSONObject;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.skyscreamer.jsonassert.JSONAssert.assertEquals;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {"server.ssl.enabled=false", "poc.login.max-attempts=3", "poc.crypto.seed-fixtures=true",
                "poc.crypto.rotate-keys=false", "poc.crypto.ephemeral-kek=false",
                "spring.datasource.url=jdbc:h2:mem:unijud", "spring.datasource.username=sa", "spring.datasource.password="})
@Import(PublicCaseIntegrationTest.TimeConfiguration.class)
class PublicCaseIntegrationTest {
    private static final String LOOKUP = "/api/v1/causas/publicas";
    private static final String RESTRICTED = "/api/v1/causas/reservadas?rit=";
    private static final String VERIFY_DOCUMENT = "/api/v1/causas/reservadas/contenido/verificacion?rit=";
    private static final String CIVIL_CASE = "C-310-2026";
    private static final String LABOR_CASE = "O-410-2026";
    private static final String SESSION = "/api/v1/sesion";
    private static final String PASSWORD = UUID.randomUUID().toString();
    private static final String ADMIN_PASSWORD = UUID.randomUUID().toString();
    private static final String CIVIL_PASSWORD = UUID.randomUUID().toString();
    private static final String LABOR_PASSWORD = UUID.randomUUID().toString();
    private static final AtomicReference<String> FIXTURE_KEK = new AtomicReference<>(fixtureKey());

    @LocalServerPort
    int port;

    @Autowired
    AtomicReference<Instant> fixtureNow;

    @Autowired
    JdbcClient jdbc;

    @DynamicPropertySource
    static void fixtureIdentity(DynamicPropertyRegistry registry) {
        registry.add("POC_LOGIN_PASSWORD", () -> PASSWORD);
        registry.add("POC_RESERVED_CIVIL_PASSWORD", () -> CIVIL_PASSWORD);
        registry.add("POC_RESERVED_LABOR_PASSWORD", () -> LABOR_PASSWORD);
        registry.add("POC_ADMIN_PASSWORD", () -> ADMIN_PASSWORD);
        registry.add("POC_ACTIVE_KEK_VERSION", () -> "V1");
        registry.add("POC_KEK_V1", FIXTURE_KEK::get);
    }

    @BeforeEach
    void startFreshLoginWindow() {
        advance(Duration.ofDays(1));
    }

    @Test
    void sec001RejectsPublicLookupWithoutSession() throws Exception {
        assertEmptyResponse(get(LOOKUP + "?rit=C-100-2026", null), 401);
        assertEmptyResponse(get(SESSION, null), 401);
    }

    @Test
    void sec002ReturnsOnlyPublicFieldsForAuthenticatedRitLookup() throws Exception {
        String session = signIn();
        for (String rit : new String[] {"C-100-2026", "%20c-100-2026%20"}) {
            var response = get(LOOKUP + "?rit=" + rit, session);
            assertThat(response.statusCode()).isEqualTo(200);
            assertThat(response.headers().firstValue("Content-Security-Policy"))
                    .hasValueSatisfying(policy -> assertThat(policy).contains("default-src 'none'"));
            assertEquals("""
                    {"rit":"C-100-2026","tipoProcedimiento":"Civil",
                     "tribunal":"Tribunal civil de prueba","estado":"En tramitación"}
                    """, response.body(), true);
        }
    }

    @Test
    void sec003DeniesSameCourtWithoutRequiredRoleAndConcealsAbsence() throws Exception {
        String consultation = signIn();
        var denied = get(RESTRICTED + CIVIL_CASE, consultation);
        var absent = get(RESTRICTED + "C-999-2026", consultation);
        assertEmptyResponse(denied, 403);
        assertEmptyResponse(absent, 403);
        assertThat(denied.headers().firstValue("Cache-Control")).hasValue("no-store");
        assertThat(absent.headers().firstValue("Cache-Control")).isEqualTo(denied.headers().firstValue("Cache-Control"));
    }

    @Test
    void sec004AuthorizesReadersInTheirCourtWithOnlyAConfirmation() throws Exception {
        String civilReader = signIn("lector-civil", CIVIL_PASSWORD);
        String laborReader = signIn("lector-laboral", LABOR_PASSWORD);
        assertAuthorized(get(RESTRICTED + CIVIL_CASE, civilReader));
        assertAuthorized(get(RESTRICTED + LABOR_CASE, laborReader));
        assertEmptyResponse(get(RESTRICTED + "C-999-2026", civilReader), 403);
    }

    @Test
    void sec005DeniesReadersInAnotherCourt() throws Exception {
        String civilReader = signIn("lector-civil", CIVIL_PASSWORD);
        String laborReader = signIn("lector-laboral", LABOR_PASSWORD);
        assertEmptyResponse(get(RESTRICTED + LABOR_CASE, civilReader), 403);
        assertEmptyResponse(get(RESTRICTED + CIVIL_CASE, laborReader), 403);
    }

    @Test
    void sec029ReevaluatesRoleChangeOnTheSameSession() throws Exception {
        String civilReader = signIn("lector-civil", CIVIL_PASSWORD);
        assertAuthorized(get(RESTRICTED + CIVIL_CASE, civilReader));
        try {
            setCivilReaderRole("ADMIN_PERMISOS");
            assertEmptyResponse(get(RESTRICTED + CIVIL_CASE, civilReader), 403);
            assertEmptyResponse(get(SESSION, civilReader), 204);
        } finally {
            setCivilReaderRole("LECTOR_RESERVADO");
        }
        assertAuthorized(get(RESTRICTED + CIVIL_CASE, civilReader));
    }

    @Test
    void sec030DeniesAdminRoleWithoutReservedReadPermission() throws Exception {
        String civilReader = signIn("lector-civil", CIVIL_PASSWORD);
        try {
            setCivilReaderRole("ADMIN_PERMISOS");
            assertEmptyResponse(get(RESTRICTED + CIVIL_CASE, civilReader), 403);
            assertEmptyResponse(get("/api/v1/causas/reservadas/contenido?rit=" + CIVIL_CASE, civilReader), 403);
        } finally {
            setCivilReaderRole("LECTOR_RESERVADO");
        }
    }

    @Test
    void sec013ExpiresIdleSessionsAndInvalidatesLogoutAndAdministrativeRevocation() throws Exception {
        String idle = signIn();
        advance(Duration.ofMinutes(15).minusSeconds(1));
        assertEmptyResponse(get(SESSION, idle), 204);
        advance(Duration.ofMinutes(15));
        assertEmptyResponse(get(SESSION, idle), 401);

        String active = signIn();
        Csrf authenticated = csrf(active);
        assertEmptyResponse(post(SESSION + "/logout", "", active, authenticated), 204);
        assertEmptyResponse(get(LOOKUP + "?rit=C-100-2026", active), 401);

        advance(Duration.ofMinutes(1));
        String target = signIn();
        String admin = signIn("admin-demo", ADMIN_PASSWORD);
        String reader = signIn("lector-civil", CIVIL_PASSWORD);
        assertEmptyResponse(json(SESSION + "/revocacion", "{\"usuario\":\"consulta-demo\"}", reader), 403);
        assertEmptyResponse(get(SESSION, target), 204);
        assertEmptyResponse(json(SESSION + "/revocacion", "{\"usuario\":\"consulta-demo\",\"rol\":\"ADMIN_PERMISOS\"}", admin), 400);
        assertEmptyResponse(json(SESSION + "/revocacion", "{\"usuario\":\"consulta-demo\"}", admin), 204);
        assertEmptyResponse(get(SESSION, target), 401);
        assertEmptyResponse(get(SESSION, admin), 204);
    }

    @Test
    void sec016IgnoresClientSuppliedIdentityRoleAndCourt() throws Exception {
        String consultation = signIn();
        var denied = send(request(RESTRICTED + CIVIL_CASE + "&usuario=lector-civil&rol=LECTOR_RESERVADO&tribunal=CIVIL-01", consultation)
                .header("X-Usuario", "lector-civil").header("X-Rol", "LECTOR_RESERVADO").header("X-Tribunal", "CIVIL-01")
                .GET().build());
        assertEmptyResponse(denied, 403);
        assertThat(denied.body()).doesNotContain(CIVIL_CASE);
    }

    @Test
    void sec026ReturnsUntrustedPublicTextAsJsonAndTheTemplateDoesNotInjectHtml() throws Exception {
        String payload = "<img src=x onerror=alert(1)>";
        jdbc.sql("""
                INSERT INTO causa_publica (rit, tipo_procedimiento, tribunal, estado)
                VALUES ('C-777-2026', 'Civil', :tribunal, 'En tramitación')
                """).param("tribunal", payload).update();
        try {
            var response = get(LOOKUP + "?rit=C-777-2026", signIn());
            assertThat(response.statusCode()).isEqualTo(200);
            assertThat(response.headers().firstValue("Content-Type").orElse("")).contains("application/json");
            assertThat(response.body()).startsWith("{").contains(payload).doesNotContain("<html");
        } finally {
            jdbc.sql("DELETE FROM causa_publica WHERE rit = 'C-777-2026'").update();
        }
        Path template = Path.of("frontend", "src", "app", "app.html");
        if (!Files.exists(template)) {
            template = Path.of("..", "frontend", "src", "app", "app.html");
        }
        String markup = Files.readString(template);
        String source = Files.readString(template.resolveSibling("app.ts"));
        assertThat(markup).contains("{{ cause.tribunal }}");
        assertThat(markup.toLowerCase() + source.toLowerCase()).doesNotContain("innerhtml").doesNotContain("bypasssecuritytrust");
    }

    @Test
    void restrictedLookupFailsClosedIfPolicyDataIsUnavailable() throws Exception {
        String civilReader = signIn("lector-civil", CIVIL_PASSWORD);
        jdbc.sql("ALTER TABLE perfil_judicial RENAME TO perfil_judicial_no_disponible").update();
        try {
            assertEmptyResponse(get(RESTRICTED + CIVIL_CASE, civilReader), 503);
        } finally {
            jdbc.sql("ALTER TABLE perfil_judicial_no_disponible RENAME TO perfil_judicial").update();
        }
    }

    @Test
    void reservedFixturesAreNotVisibleThroughPublicLookup() throws Exception {
        String session = signIn("lector-civil", CIVIL_PASSWORD);
        assertEmptyResponse(get(LOOKUP + "?rit=" + CIVIL_CASE, session), 404);
        assertEmptyResponse(get(RESTRICTED + CIVIL_CASE, null), 401);
        assertEmptyResponse(get(RESTRICTED + "sin-formato", session), 400);

        jdbc.sql("""
                INSERT INTO causa_publica (rit, tipo_procedimiento, tribunal, estado)
                VALUES (:rit, 'Proyección sintética', 'Tribunal de prueba', 'Proyección anterior')
                """).param("rit", CIVIL_CASE).update();
        try {
            assertEmptyResponse(get(LOOKUP + "?rit=" + CIVIL_CASE, session), 404);
            assertAuthorized(get(RESTRICTED + CIVIL_CASE, session));
        } finally {
            jdbc.sql("DELETE FROM causa_publica WHERE rit = :rit").param("rit", CIVIL_CASE).update();
        }
    }

    @Test
    void sec017ReadOnlyDatabaseAccountSeesOnlyEncryptedEnvelope() throws Exception {
        String readerPassword = UUID.randomUUID().toString();
        jdbc.sql("CREATE USER LECTOR_CIPHERTEXT PASSWORD :password").param("password", readerPassword).update();
        try {
            jdbc.sql("GRANT SELECT ON documento_reservado TO LECTOR_CIPHERTEXT").update();
            try (var connection = DriverManager.getConnection("jdbc:h2:mem:unijud", "LECTOR_CIPHERTEXT", readerPassword);
                    var statement = connection.createStatement();
                    var rows = statement.executeQuery("SELECT * FROM documento_reservado")) {
                assertThat(rows.getMetaData().getColumnCount()).isEqualTo(7);
                int observed = 0;
                while (rows.next()) {
                    byte[] ciphertext = rows.getBytes("ciphertext");
                    assertThat(ciphertext.length).isGreaterThan(16);
                    assertThat(new String(ciphertext, StandardCharsets.UTF_8).contains("Documento sintético UNIJUD")).isFalse();
                    assertThat(rows.getBytes("dek_envuelta").length).isEqualTo(40);
                    assertThat(rows.getBytes("nonce").length).isEqualTo(12);
                    assertThat(rows.getString("rit")).isIn(CIVIL_CASE, LABOR_CASE);
                    assertThat(rows.getInt("version_contenido")).isEqualTo(1);
                    assertThat(rows.getInt("version_aad")).isEqualTo(1);
                    assertThat(rows.getString("version_kek")).isEqualTo("V1");
                    observed++;
                }
                assertThat(observed).isEqualTo(2);
                assertThatThrownBy(() -> statement.executeUpdate("UPDATE documento_reservado SET version_aad = 2 WHERE 1 = 0"))
                        .isInstanceOf(SQLException.class);
                assertThatThrownBy(() -> statement.executeQuery("SELECT * FROM perfil_judicial"))
                        .isInstanceOf(SQLException.class);
            }
        } finally {
            jdbc.sql("DROP USER LECTOR_CIPHERTEXT").update();
        }
        assertEmptyResponse(get(VERIFY_DOCUMENT + CIVIL_CASE, signIn("lector-civil", CIVIL_PASSWORD)), 204);
    }

    @Test
    void sec018AuthenticatedDecryptionRejectsAnAlteredTagWithoutContent() throws Exception {
        String reader = signIn("lector-civil", CIVIL_PASSWORD);
        var verified = get(VERIFY_DOCUMENT + CIVIL_CASE, reader);
        assertEmptyResponse(verified, 204);
        assertThat(verified.headers().firstValue("Cache-Control")).hasValue("no-store");
        byte[] original = readCivilEnvelope().ciphertext();
        byte[] altered = original.clone();
        altered[altered.length - 1] ^= 1;
        setCiphertext(altered);
        try {
            var result = get(VERIFY_DOCUMENT + CIVIL_CASE, reader);
            assertEmptyResponse(result, 503);
            assertThat(result.headers().firstValue("Cache-Control")).hasValue("no-store");
        } finally {
            setCiphertext(original);
        }
        assertEmptyResponse(get(VERIFY_DOCUMENT + CIVIL_CASE, reader), 204);
    }

    @Test
    void sec019UnavailableKekFailsClosedWithoutChangingTheStoredEnvelope() throws Exception {
        String reader = signIn("lector-civil", CIVIL_PASSWORD);
        String consultation = signIn();
        assertEmptyResponse(get(VERIFY_DOCUMENT + CIVIL_CASE, reader), 204);
        var before = readCivilEnvelope();
        String previous = FIXTURE_KEK.getAndSet("");
        try {
            assertEmptyResponse(get(VERIFY_DOCUMENT + CIVIL_CASE, reader), 503);
            assertEmptyResponse(get(VERIFY_DOCUMENT + CIVIL_CASE, consultation), 403);
            assertEmptyResponse(get(VERIFY_DOCUMENT + CIVIL_CASE, null), 401);
        } finally {
            FIXTURE_KEK.set(previous);
        }
        var after = readCivilEnvelope();
        assertThat(before.aadVersion()).isEqualTo(after.aadVersion());
        assertThat(before.keyVersion()).isEqualTo(after.keyVersion());
        assertThat(Arrays.equals(before.nonce(), after.nonce())).isTrue();
        assertThat(Arrays.equals(before.wrappedDataKey(), after.wrappedDataKey())).isTrue();
        assertThat(Arrays.equals(before.ciphertext(), after.ciphertext())).isTrue();
        assertEmptyResponse(get(VERIFY_DOCUMENT + CIVIL_CASE, reader), 204);
    }

    private EnvelopeSnapshot readCivilEnvelope() {
        return jdbc.sql("""
                        SELECT version_aad, version_kek, nonce, dek_envuelta, ciphertext
                        FROM documento_reservado WHERE rit = :rit AND version_contenido = 1
                        """)
                .param("rit", CIVIL_CASE)
                .query((row, index) -> new EnvelopeSnapshot(row.getInt("version_aad"), row.getString("version_kek"),
                        row.getBytes("nonce"), row.getBytes("dek_envuelta"), row.getBytes("ciphertext")))
                .single();
    }

    private record EnvelopeSnapshot(int aadVersion, String keyVersion, byte[] nonce, byte[] wrappedDataKey, byte[] ciphertext) {}

    private void setCiphertext(byte[] ciphertext) {
        assertThat(jdbc.sql("""
                        UPDATE documento_reservado SET ciphertext = :ciphertext
                        WHERE rit = :rit AND version_contenido = 1
                        """)
                .param("ciphertext", ciphertext).param("rit", CIVIL_CASE).update()).isEqualTo(1);
    }

    private static String fixtureKey() {
        byte[] bytes = new byte[32];
        new SecureRandom().nextBytes(bytes);
        return Base64.getEncoder().encodeToString(bytes);
    }

    @Test
    void rejectsMissingOrInvalidRitWithoutReturningData() throws Exception {
        String session = signIn();
        assertEmptyResponse(get(LOOKUP, session), 400);
        assertEmptyResponse(get(LOOKUP + "?rit=C-0100-2026", session), 400);
        assertEmptyResponse(get(LOOKUP + "?rit=sin-formato", session), 400);
    }

    @Test
    void unknownPublicRitReturnsNoMetadata() throws Exception {
        assertEmptyResponse(get(LOOKUP + "?rit=C-999-2026", signIn()), 404);
    }

    @Test
    void deniesUnlistedEndpoints() throws Exception {
        assertEmptyResponse(get("/api/v1/causas", null), 401);
        assertEmptyResponse(get("/api/v1/causas", signIn()), 403);
    }

    @Test
    void rotatesSessionIdAndInvalidatesItOnLogout() throws Exception {
        Csrf preLogin = csrf(null);
        assertEmptyResponse(get(LOOKUP + "?rit=C-100-2026", preLogin.cookie()), 401);
        var login = login(preLogin, PASSWORD);
        assertEmptyResponse(login, 204);
        String active = sessionCookie(login);
        assertThat(active.equals(preLogin.cookie())).isFalse();
        assertEmptyResponse(get(SESSION, preLogin.cookie()), 401);
        assertEmptyResponse(get(SESSION, active), 204);

        Csrf authenticated = csrf(active);
        assertEmptyResponse(post(SESSION + "/logout", "", active, authenticated), 204);
        assertEmptyResponse(get(LOOKUP + "?rit=C-100-2026", active), 401);
    }

    @Test
    void requiresCsrfForLoginAndLogout() throws Exception {
        Csrf preLogin = csrf(null);
        assertEmptyResponse(post(SESSION, form(PASSWORD), preLogin.cookie(), null), 403);
        var login = login(preLogin, PASSWORD);
        assertEmptyResponse(login, 204);
        String active = sessionCookie(login);
        assertEmptyResponse(post(SESSION + "/logout", "", active, preLogin), 403);
        assertEmptyResponse(post(SESSION + "/logout", "", active, null), 403);
        assertEmptyResponse(get(SESSION, active), 204);
    }

    @Test
    void absoluteSessionDeadlineRequiresReauthentication() throws Exception {
        String active = signIn();
        Instant deadline = fixtureNow.get().plus(Duration.ofHours(8));
        while (fixtureNow.get().plus(Duration.ofMinutes(14)).isBefore(deadline)) {
            advance(Duration.ofMinutes(14));
            assertEmptyResponse(get(SESSION, active), 204);
        }
        advance(Duration.between(fixtureNow.get(), deadline.minusSeconds(1)));
        assertEmptyResponse(get(SESSION, active), 204);
        advance(Duration.ofSeconds(1));
        assertEmptyResponse(get(SESSION, active), 401);
        advance(Duration.ofMinutes(1));
        assertEmptyResponse(get(SESSION, signIn()), 204);
    }

    @Test
    void loginLimitIsBoundedAndReleasesAfterTheWindow() throws Exception {
        Csrf token = csrf(null);
        for (int attempt = 0; attempt < 3; attempt++) {
            assertEmptyResponse(login(token, UUID.randomUUID().toString()), 401);
        }
        var limited = login(token, PASSWORD);
        assertEmptyResponse(limited, 429);
        assertThat(limited.headers().firstValue("Retry-After")).hasValue("60");
        advance(Duration.ofMinutes(1));
        assertEmptyResponse(login(token, PASSWORD), 204);
    }

    private String signIn() throws Exception {
        return signIn("consulta-demo", PASSWORD);
    }

    private String signIn(String username, String password) throws Exception {
        var token = csrf(null);
        var login = post(SESSION, form(username, password), token.cookie(), token);
        assertEmptyResponse(login, 204);
        return sessionCookie(login);
    }

    private Csrf csrf(String cookie) throws Exception {
        var response = get("/api/v1/csrf", cookie);
        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(response.headers().firstValue("Cache-Control"))
                .hasValueSatisfying(value -> assertThat(value).contains("no-store"));
        var body = new JSONObject(response.body());
        return new Csrf(body.getString("headerName"), body.getString("token"), cookie == null ? sessionCookie(response) : cookie);
    }

    private String sessionCookie(HttpResponse<String> response) {
        String cookie = response.headers().allValues("Set-Cookie").stream()
                .filter(value -> value.startsWith("__Host-UNIJUD="))
                .findFirst().orElseThrow(() -> new AssertionError("Falta la cookie de sesión"));
        String flags = cookie.toLowerCase(java.util.Locale.ROOT);
        assertThat(flags.contains("; secure") && flags.contains("; httponly")
                && flags.contains("; samesite=strict") && flags.contains("; path=/")
                && !flags.contains("; domain=")).isTrue();
        return cookie.split(";", 2)[0];
    }

    private HttpResponse<String> login(Csrf csrf, String password) throws IOException, InterruptedException {
        return post(SESSION, form(password), csrf.cookie(), csrf);
    }

    private static String form(String password) {
        return form("consulta-demo", password);
    }

    private static String form(String username, String password) {
        return "username=" + URLEncoder.encode(username, StandardCharsets.UTF_8)
                + "&password=" + URLEncoder.encode(password, StandardCharsets.UTF_8);
    }

    private void assertAuthorized(HttpResponse<String> response) throws Exception {
        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(response.headers().firstValue("Cache-Control")).hasValue("no-store");
        assertEquals("{\"resultado\":\"AUTORIZADO\"}", response.body(), true);
    }

    private void setCivilReaderRole(String role) {
        assertThat(jdbc.sql("UPDATE perfil_judicial SET rol = :rol WHERE usuario = 'lector-civil'")
                .param("rol", role).update()).isEqualTo(1);
    }

    private void assertEmptyResponse(HttpResponse<String> response, int status) {
        assertThat(response.statusCode()).isEqualTo(status);
        assertThat(response.body()).isEmpty();
    }

    private HttpResponse<String> get(String path, String cookie) throws IOException, InterruptedException {
        return send(request(path, cookie).GET().build());
    }

    private HttpResponse<String> json(String path, String body, String cookie) throws Exception {
        Csrf csrf = csrf(cookie);
        var request = request(path, cookie).header("Content-Type", "application/json").header(csrf.headerName(), csrf.token());
        return send(request.POST(HttpRequest.BodyPublishers.ofString(body)).build());
    }

    private HttpResponse<String> post(String path, String body, String cookie, Csrf csrf)
            throws IOException, InterruptedException {
        var request = request(path, cookie).header("Content-Type", "application/x-www-form-urlencoded");
        if (csrf != null) request.header(csrf.headerName(), csrf.token());
        return send(request.POST(HttpRequest.BodyPublishers.ofString(body)).build());
    }

    private HttpRequest.Builder request(String path, String cookie) {
        var request = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + path))
                .timeout(Duration.ofSeconds(10));
        // This loopback-only test uses HTTP and sends the otherwise Secure cookie explicitly.
        if (cookie != null) request.header("Cookie", cookie);
        return request;
    }

    private HttpResponse<String> send(HttpRequest request) throws IOException, InterruptedException {
        try (var client = HttpClient.newHttpClient()) {
            return client.send(request, HttpResponse.BodyHandlers.ofString());
        }
    }

    private void advance(Duration duration) {
        fixtureNow.updateAndGet(now -> now.plus(duration));
    }

    private record Csrf(String headerName, String token, String cookie) {}

    @TestConfiguration(proxyBeanMethods = false)
    static class TimeConfiguration {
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
}
