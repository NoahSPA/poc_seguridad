package cl.unijud.poc.shareds.audit;

import cl.unijud.poc.UnijudApplication;
import cl.unijud.poc.shareds.cryptography.transit.OpenBaoTransit;
import cl.unijud.poc.shareds.cryptography.transit.TransitProbeAccess;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyPairGenerator;
import java.security.KeyStore;
import java.security.Signature;
import java.sql.DriverManager;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import javax.net.ssl.SSLContext;
import javax.net.ssl.TrustManagerFactory;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.web.server.servlet.context.ServletWebServerApplicationContext;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

public final class AgentOracleProbe {
    private static final Path SINK = Path.of("/agent-sink");
    private static final Path CONTROL = Path.of("/control");
    private static final String JDBC = "jdbc:oracle:thin:@//127.0.0.1:1521/CRYPTOPDB";
    private static final String ROUTE = "/api/v1/causas/reservadas/version-documental?rit=C-310-2026&version=1";
    private static final JsonMapper JSON = new JsonMapper();

    public static void main(String[] args) {
        try {
            run();
        } catch (Exception failure) {
            for (Throwable cause = failure; cause != null; cause = cause.getCause()) {
                System.err.println("PROBE-FAILED " + cause.getClass().getSimpleName()
                        + (cause instanceof java.sql.SQLException sql ? " ORA-" + sql.getErrorCode() : ""));
                if (cause instanceof ProbeFailure) System.err.println(cause.getMessage());
            }
            System.exit(1);
        }
    }

    private static void run() throws Exception {
        var generator = KeyPairGenerator.getInstance("Ed25519");
        var device = generator.generateKeyPair();
        Files.write(CONTROL.resolve("unapproved-signer.der"), generator.generateKeyPair().getPublic().getEncoded());
        var params = new HashMap<String, Object>();
        params.put("spring.main.banner-mode", "off");
        params.put("logging.level.root", "WARN");
        params.put("SPRING_DATASOURCE_URL", JDBC);
        params.put("SPRING_DATASOURCE_PASSWORD", read(Path.of("/runtime-sql/UNIJUD_APP")));
        params.put("POC_TLS_KEYSTORE", "/webtls/app.p12");
        params.put("POC_TLS_PASSWORD", read(Path.of("/webtls/password")));
        params.put("POC_AUDIT_VERIFY_ON_STARTUP", "true");
        params.put("POC_AUDIT_JDBC_URL", JDBC);
        params.put("POC_AUDIT_DB_WRITER_PASSWORD", read(Path.of("/runtime-sql/AUDIT_WRITER")));
        params.put("POC_AUDIT_DB_READER_PASSWORD", read(Path.of("/runtime-sql/AUDIT_READER")));
        params.put("POC_LOGIN_PASSWORD", UUID.randomUUID().toString());
        params.put("POC_LOGIN_TOTP_SECRET", "KRUGS4ZANFZSAYJAOR2XI33QMV2GC4TF");
        String password = UUID.randomUUID().toString();
        params.put("POC_RESERVED_CIVIL_PASSWORD", password);
        params.put("POC_RESERVED_CIVIL_TOTP_SECRET", "GEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQ");
        params.put("POC_POSSESSION_LECTOR_CIVIL", Base64.getEncoder().encodeToString(device.getPublic().getEncoded()));
        params.put("unijud.transit.enabled", "true");
        params.put("unijud.transit.origin", "https://localhost:18200");
        params.put("unijud.transit.ca", SINK.resolve("ca.pem").toString());
        params.put("unijud.transit.token", SINK.resolve("token").toString());
        params.put("unijud.transit.manifest", CONTROL.resolve("absent-approval.json").toString());
        params.put("unijud.transit.public-key", CONTROL.resolve("unapproved-signer.der").toString());
        params.put("unijud.transit.environment", "crypto-lab");
        params.put("unijud.transit.manager-id", "disposable-agent-integration");
        params.put("unijud.transit.cluster-id", "00000000-0000-0000-0000-000000000001");
        params.put("unijud.transit.signer-id", "unapproved-fixture");
        params.put("unijud.transit.seal-generation", "GEN-000");
        params.put("unijud.transit.snapshot-id", "unapproved-fixture");
        params.put("unijud.transit.snapshot-sha256", "0".repeat(64));

        var boot = new SpringApplication(UnijudApplication.class);
        boot.setDefaultProperties(params);
        try (var context = (ServletWebServerApplicationContext) boot.run("--spring.profiles.active=oracle,crypto-lab", "--server.port=0")) {
            require(java.util.Arrays.equals(context.getEnvironment().getActiveProfiles(), new String[]{"oracle", "crypto-lab"}),
                    "ACTIVE-PROFILES");
            var jdbc = context.getBean(org.springframework.jdbc.core.simple.JdbcClient.class);
            String identity = jdbc.sql("""
                    SELECT SYS_CONTEXT('USERENV','SESSION_USER') || ';' ||
                           SYS_CONTEXT('USERENV','CURRENT_SCHEMA') || ';' || SYS_CONTEXT('USERENV','CON_NAME') FROM dual
                    """).query(String.class).single();
            require("UNIJUD_APP;JUDICIAL_OWNER;CRYPTOPDB".equals(identity), "SPRING-ORACLE-IDENTITY");
            var https = new Browser(client(), "https://localhost:" + context.getWebServer().getPort());
            https.require(https.get(ROUTE), 401, true);
            https.login(password);
            https.require(https.get(ROUTE), 403, true);
            https.require(https.signed(ROUTE, "LECTURA_TRANSIT", device, false), 404, true);
            var closed = https.signed(ROUTE, "ESCRITURA_TRANSIT", device, true);
            https.require(closed, 503, true);
            require(auditWrites(closed) == 1, "AUDIT-BASELINE-DURABILITY");
            System.out.println("HTTP-TLS-SESSION-PDP-POSSESSION-ORACLE-AND-CLOSED-WRITE-PASS");

            context.getBean(AuditStorage.class).closeWriter();
            var blocked = https.signed(ROUTE, "ESCRITURA_TRANSIT", device, true);
            https.require(blocked, 503, true);
            require(auditWrites(blocked) == 0, "AUDIT-FAILED-WRITE-WAS-RECORDED");
            System.out.println("HTTP-AUDIT-WRITER-UNAVAILABLE-FAIL-CLOSED-PASS");

            var keys = context.getBean(OpenBaoTransit.class);
            Files.createFile(CONTROL.resolve("start-identity"));
            Path tokenPath = SINK.resolve("token");
            waitUntil(() -> Files.isRegularFile(tokenPath), 35, "AGENT-TOKEN-MISSING");
            String initial = read(tokenPath);
            require(keys.latest() == 1 && !keys.clusterId().isBlank(), "INITIAL-IDENTITY");
            require(TransitProbeAccess.roundTrip(keys), "ISOLATED-DEK-ROUNDTRIP");
            System.out.println("SPRING-INJECTED-TRANSIT-APPROLE-DATAKEY-UNWRAP-PASS");
            Thread.sleep(Duration.ofSeconds(23));
            require(initial.equals(read(tokenPath)) && keys.latest() == 1, "RENEWAL-BEYOND-INITIAL-TTL");
            System.out.println("SPRING-AGENT-RENEWAL-BEYOND-INITIAL-TTL-PASS");
            waitUntil(() -> TransitProbeAccess.identityRejected(keys), 65, "EXPIRED-IDENTITY-STILL-ACCEPTED");
            require(initial.equals(read(tokenPath)) && !Files.exists(CONTROL.resolve("replace-identity")),
                    "IDENTITY-REPLACED-BEFORE-EXPIRED-PROBE");
            System.out.println("SPRING-EXPIRED-IDENTITY-FAIL-CLOSED-PASS");
            Files.createFile(CONTROL.resolve("replace-identity"));
            waitUntil(() -> Files.exists(CONTROL.resolve("replacement-issued")), 15, "REPLACEMENT-ISSUANCE-FAILED");
            waitUntil(() -> Files.isRegularFile(tokenPath) && !initial.equals(read(tokenPath)), 55, "REAUTH-TOKEN-NOT-REPLACED");
            waitUntil(() -> {
                try { return keys.latest() == 1; }
                catch (IllegalStateException unavailable) { return false; }
            }, 15, "REPLACEMENT-IDENTITY-UNAVAILABLE");
            System.out.println("SPRING-AGENT-REAUTH-SAME-JVM-PASS");
        } finally {
            Files.createFile(CONTROL.resolve("probe-finished"));
        }
    }

    private static long auditWrites(HttpResponse<String> response) throws Exception {
        String requestId = UUID.fromString(response.headers().firstValue("X-Request-ID").orElseThrow()).toString();
        try (var db = DriverManager.getConnection(JDBC, "AUDIT_READER", read(Path.of("/runtime-sql/AUDIT_READER")));
                var sql = db.prepareStatement("""
                SELECT COUNT(*) FROM evento_auditoria
                WHERE solicitud_id=? AND accion='RESERVED_CONTENT_WRITE' AND resultado='WRITE_AUTHORIZED'
                """)) {
            sql.setString(1, requestId);
            try (var row = sql.executeQuery()) {
                row.next();
                return row.getLong(1);
            }
        }
    }

    private static HttpClient client() throws Exception {
        var store = KeyStore.getInstance("PKCS12");
        try (var input = Files.newInputStream(Path.of("/webtls/app.p12"))) {
            store.load(input, read(Path.of("/webtls/password")).toCharArray());
        }
        var managers = TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm());
        managers.init(store);
        var tls = SSLContext.getInstance("TLS");
        tls.init(null, managers.getTrustManagers(), null);
        return HttpClient.newBuilder().sslContext(tls).connectTimeout(Duration.ofSeconds(5)).build();
    }

    private static String read(Path path) throws Exception {
        return Files.readString(path).strip();
    }

    @FunctionalInterface
    private interface Probe { boolean check() throws Exception; }

    private static void waitUntil(Probe probe, int seconds, String label) throws Exception {
        var stop = Instant.now().plusSeconds(seconds);
        do {
            if (probe.check()) return;
            Thread.sleep(Duration.ofSeconds(1));
        } while (Instant.now().isBefore(stop));
        throw new ProbeFailure(label);
    }

    private static void require(boolean condition, String label) {
        if (!condition) throw new ProbeFailure(label);
    }

    private static final class ProbeFailure extends RuntimeException {
        ProbeFailure(String label) { super(label); }
    }

    private static final class Browser {
        private final HttpClient client;
        private final String origin;
        private String cookie;

        Browser(HttpClient client, String origin) {
            this.client = client;
            this.origin = origin;
        }

        private HttpRequest.Builder request(String path) {
            var request = HttpRequest.newBuilder(URI.create(origin + path)).timeout(Duration.ofSeconds(12))
                    .header("Sec-Fetch-Site", "same-origin").header("Sec-Fetch-Mode", "cors")
                    .header("Sec-Fetch-Dest", "empty");
            if (cookie != null) request.header("Cookie", cookie);
            return request;
        }

        private HttpResponse<String> send(HttpRequest.Builder request) throws Exception {
            var response = client.send(request.build(), HttpResponse.BodyHandlers.ofString());
            response.headers().allValues("Set-Cookie").stream()
                    .filter(value -> value.startsWith("__Host-UNIJUD=")).findFirst()
                    .ifPresent(value -> cookie = value.split(";", 2)[0]);
            return response;
        }

        HttpResponse<String> get(String path) throws Exception {
            return send(request(path).GET());
        }

        void require(HttpResponse<String> response, int expected, boolean empty) {
            AgentOracleProbe.require(response.statusCode() == expected,
                    "HTTP-EXPECTED-" + expected + "-GOT-" + response.statusCode());
            AgentOracleProbe.require(!empty || response.body().isEmpty(), "UNEXPECTED-ERROR-BODY");
        }

        private JsonNode csrf() throws Exception {
            var response = get("/api/v1/csrf");
            require(response, 200, false);
            return JSON.readTree(response.body());
        }

        void login(String password) throws Exception {
            var token = csrf();
            var otp = Mac.getInstance("HmacSHA1");
            otp.init(new SecretKeySpec("12345678901234567890".getBytes(StandardCharsets.US_ASCII), "HmacSHA1"));
            byte[] hash = otp.doFinal(ByteBuffer.allocate(Long.BYTES).putLong(Instant.now().getEpochSecond() / 30).array());
            int result = ByteBuffer.wrap(hash, hash[hash.length - 1] & 15, 4).getInt() & 0x7fffffff;
            String code = String.format(java.util.Locale.ROOT, "%06d", result % 1000000);
            var response = send(request("/api/v1/sesion").header(token.path("headerName").asString(), token.path("token").asString())
                    .header("Content-Type", "application/x-www-form-urlencoded")
                    .POST(HttpRequest.BodyPublishers.ofString("username=lector-civil&password=" + password + "&otp=" + code)));
            require(response, 204, true);
        }

        HttpResponse<String> signed(String path, String operation, java.security.KeyPair device, boolean write) throws Exception {
            var token = csrf();
            var challenge = send(request("/api/v1/posesion/desafio?operacion=" + operation + "&rit=C-310-2026")
                    .header(token.path("headerName").asString(), token.path("token").asString())
                    .POST(HttpRequest.BodyPublishers.noBody()));
            require(challenge, 200, false);
            var signer = Signature.getInstance("Ed25519");
            signer.initSign(device.getPrivate());
            signer.update(JSON.readTree(challenge.body()).path("mensaje").asString().getBytes(StandardCharsets.UTF_8));
            var call = request(path).header("X-Device-Proof", Base64.getUrlEncoder().withoutPadding().encodeToString(signer.sign()));
            if (write) {
                token = csrf();
                call.header(token.path("headerName").asString(), token.path("token").asString())
                        .header("Idempotency-Key", UUID.randomUUID().toString())
                        .header("Content-Type", "application/octet-stream")
                        .POST(HttpRequest.BodyPublishers.ofString("isolated-synthetic-fixture"));
            } else call.GET();
            return send(call);
        }
    }
}
