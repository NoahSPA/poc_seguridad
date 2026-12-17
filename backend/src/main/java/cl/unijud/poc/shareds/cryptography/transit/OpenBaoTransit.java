package cl.unijud.poc.shareds.cryptography.transit;

import java.io.IOException;
import java.lang.management.ManagementFactory;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpTimeoutException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.KeyStore;
import java.security.cert.CertificateFactory;
import java.time.Duration;
import java.util.Arrays;
import java.util.Base64;
import java.util.Map;
import java.util.List;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Flow;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Supplier;
import javax.net.ssl.SSLContext;
import javax.net.ssl.SSLException;
import javax.net.ssl.SSLParameters;
import javax.net.ssl.TrustManagerFactory;
import jdk.jfr.Category;
import jdk.jfr.Event;
import jdk.jfr.Label;
import jdk.jfr.Name;
import jdk.jfr.StackTrace;
import tools.jackson.core.StreamReadFeature;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** Cliente restringido de OpenBao Transit para generar, desenvolver y rotar DEK sin exponer la KEK. */
public final class OpenBaoTransit implements TransitKeys {
    private static final int MAX_TOKEN = 8192;
    private static final Duration REQUEST_TIMEOUT = Duration.ofSeconds(4);
    private static final long BACKOFF_NANOS = Duration.ofSeconds(3).toNanos();
    private static final JsonMapper JSON = JsonMapper.builder()
            .enable(StreamReadFeature.STRICT_DUPLICATE_DETECTION)
            .enable(DeserializationFeature.FAIL_ON_TRAILING_TOKENS)
            .build();
    private final URI origin;
    private final Path tokenFile;
    private final HttpClient http;
    private final Semaphore inFlight = new Semaphore(8);
    private final AtomicLong retryAfter = new AtomicLong(System.nanoTime());

    /** Construye el cliente con TLS privado, CA explícita, sin redirecciones y límites de conexión. */
    public OpenBaoTransit(URI origin, Path caFile, Path tokenFile) throws GeneralSecurityException, IOException {
        requirePrivateHttp();
        if (!"https".equals(origin.getScheme()) || origin.getHost() == null || origin.getUserInfo() != null
                || origin.getQuery() != null || origin.getFragment() != null
                || !(origin.getPath().isEmpty() || origin.getPath().equals("/"))) {
            throw new IllegalArgumentException("Se requiere el origen HTTPS de OpenBao.");
        }
        this.origin = origin;
        this.tokenFile = tokenFile;
        var store = KeyStore.getInstance("PKCS12");
        store.load(null, null);
        try (var ca = Files.newInputStream(caFile)) {
            store.setCertificateEntry("openbao", CertificateFactory.getInstance("X.509").generateCertificate(ca));
        }
        var trust = TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm());
        trust.init(store);
        SSLContext ssl = SSLContext.getInstance("TLS");
        ssl.init(null, trust.getTrustManagers(), null);
        var tls = new SSLParameters();
        tls.setEndpointIdentificationAlgorithm("HTTPS");
        http = HttpClient.newBuilder().sslContext(ssl).sslParameters(tls).followRedirects(HttpClient.Redirect.NEVER)
                .connectTimeout(Duration.ofSeconds(2)).build();
    }

    /** Rechaza diagnósticos HTTP/TLS que podrían registrar tokens o respuestas criptográficas. */
    private static void requirePrivateHttp() {
        var arguments = ManagementFactory.getRuntimeMXBean().getInputArguments();
        for (String key : List.of("jdk.httpclient.HttpClient.log", "javax.net.debug")) {
            String option = "-D" + key + "=";
            if (!System.getProperty(key, "").isBlank()
                    || arguments.stream().anyMatch(arg -> arg.startsWith(option) && !arg.substring(option.length()).isBlank())) {
                throw new IllegalStateException("El diagnóstico HTTP/TLS es incompatible con OpenBao Transit.");
            }
        }
    }

    /** Obtiene y valida la versión de KEK activa publicada por Transit. */
    @Override public int latest() {
        return observe(Operation.KEYS, () -> validateKey(transit(Operation.KEYS, null)));
    }

    /** Verifica que la clave remota sea AES-GCM no exportable y tenga la política esperada. */
    private static int validateKey(JsonNode data) {
        if (!"aes256-gcm96".equals(text(data, "type"))
                || !isFalse(data, "deletion_allowed") || !isFalse(data, "exportable")
                || !isFalse(data, "allow_plaintext_backup") || !isFalse(data, "derived")
                || !isZero(data, "auto_rotate_period") || !TransitPayload.ALIAS.equals(text(data, "name"))) {
            throw failure(Failure.KEY_POLICY);
        }
        int version = positiveVersion(data.path("latest_version"));
        if (version == 0) throw failure(Failure.INCOMPATIBLE_RESPONSE);
        return version;
    }

    /** Lee el identificador del clúster y confirma que OpenBao esté inicializado, abierto y activo. */
    public String clusterId() {
        return observe(Operation.HEALTH, () -> validateCluster(exchange(Operation.HEALTH, null)));
    }

    /** Valida la respuesta de salud sin aceptar clústeres sellados, standby o ambiguos. */
    private static String validateCluster(JsonNode health) {
        String clusterId = text(health, "cluster_id");
        if (!health.path("initialized").isBoolean() || !health.path("initialized").asBoolean()
                || !isFalse(health, "sealed") || !isFalse(health, "standby")
                || !clusterId.matches("[0-9a-f]{8}(?:-[0-9a-f]{4}){3}-[0-9a-f]{12}")) {
            throw failure(Failure.INCOMPATIBLE_RESPONSE);
        }
        return clusterId;
    }

    /** Solicita una DEK de 256 bits bajo la versión de KEK aprobada y valida el envoltorio. */
    @Override public DataKey generate(int approvedVersion) {
        return observe(Operation.DATAKEY, () -> {
            if (approvedVersion <= 0) throw failure(Failure.KEY_POLICY);
            return dataKey(transit(Operation.DATAKEY, Map.of("bits", 256, "key_version", approvedVersion)),
                    approvedVersion);
        });
    }

    /** Convierte la respuesta de generación en una DEK validada y un wrapper versionado. */
    static DataKey dataKey(JsonNode data, int approvedVersion) {
        // En el motor fijado a 2.7.3 el campo se verificó mediante una solicitud TLS real.
        String wrapper = checkedWrapper(data, approvedVersion, true);
        return new DataKey(decode(data), wrapper);
    }

    /** Desenvuelve una DEK validada; el arreglo resultante pertenece al consumidor y debe limpiarse. */
    @Override public byte[] unwrap(String wrapped) {
        return observe(Operation.DECRYPT, () -> {
            if (TransitPayload.wrapperVersion(wrapped) == 0) throw failure(Failure.KEY_POLICY);
            return decode(transit(Operation.DECRYPT, Map.of("ciphertext", wrapped)));
        });
    }

    /** Reenvuelve una DEK hacia una versión objetivo sin devolver material de clave en claro. */
    @Override public String rewrap(String wrapped, int target) {
        return observe(Operation.REWRAP, () -> {
            if (target <= 0 || TransitPayload.wrapperVersion(wrapped) == 0) throw failure(Failure.KEY_POLICY);
            return checkedWrapper(transit(Operation.REWRAP, Map.of("ciphertext", wrapped, "key_version", target)),
                    target, false);
        });
    }

    private static String checkedWrapper(JsonNode data, int expected, boolean requireVersionField) {
        String wrapper = text(data, "ciphertext");
        if (!TransitPayload.validWrapper(wrapper, expected)
                || ((requireVersionField || data.has("key_version"))
                    && positiveVersion(data.path("key_version")) != expected)) {
            throw failure(Failure.INCOMPATIBLE_RESPONSE);
        }
        return wrapper;
    }

    private static int positiveVersion(JsonNode version) {
        return version.isIntegralNumber() && version.canConvertToInt() && version.asInt() > 0
                ? version.asInt() : 0;
    }

    private static boolean isFalse(JsonNode data, String field) {
        var value = data.path(field);
        return value.isBoolean() && !value.asBoolean();
    }

    private static boolean isZero(JsonNode data, String field) {
        var value = data.path(field);
        return value.isIntegralNumber() && value.canConvertToInt() && value.asInt() == 0;
    }

    private static String text(JsonNode data, String field) {
        var value = data.path(field);
        return value.isString() ? value.asString() : "";
    }

    /** Decodifica exclusivamente una DEK Base64 de 32 bytes y limpia resultados inválidos. */
    private static byte[] decode(JsonNode data) {
        String encoded = text(data, "plaintext");
        if (encoded.length() != 44) throw failure(Failure.INCOMPATIBLE_RESPONSE);
        try {
            byte[] key = Base64.getDecoder().decode(encoded);
            if (key.length == 32) return key;
            Arrays.fill(key, (byte) 0);
        } catch (IllegalArgumentException ex) {
            // No incluir una respuesta del gestor en excepciones del backend.
        }
        throw failure(Failure.INCOMPATIBLE_RESPONSE);
    }

    private JsonNode transit(Operation operation, Map<String, ?> body) {
        JsonNode data = exchange(operation, body).path("data");
        if (!data.isObject()) throw failure(Failure.INCOMPATIBLE_RESPONSE);
        return data;
    }

    private <T> T observe(Operation operation, Supplier<T> action) {
        var event = new RequestEvent();
        event.operation = operation.name();
        event.begin();
        try {
            T result = action.get();
            event.result = "OK";
            if (operation == Operation.KEYS && result instanceof Integer version) {
                event.observedVersion = version;
            }
            return result;
        } catch (TransitFailure ex) {
            event.result = ex.reason().name();
            throw ex;
        } finally {
            event.backoff = retryAfter.get() - System.nanoTime() > 0;
            event.commit();
        }
    }

    private JsonNode exchange(Operation operation, Map<String, ?> body) {
        if (retryAfter.get() - System.nanoTime() > 0) throw failure(Failure.BACKOFF);
        if (!inFlight.tryAcquire()) throw failure(Failure.SATURATED);
        try {
            var builder = HttpRequest.newBuilder(origin.resolve(operation.path)).timeout(REQUEST_TIMEOUT)
                    .header("Accept", "application/json");
            if (operation != Operation.HEALTH) builder.header("X-Vault-Token", readToken());
            if (body != null) builder.header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofByteArray(JSON.writeValueAsBytes(body)));
            var response = send(builder.build());
            try {
                if (response.statusCode() != 200) {
                    Failure category = classifyStatus(response.statusCode(), operation != Operation.HEALTH);
                    if (response.statusCode() >= 500) backoff();
                    throw failure(category);
                }
                return parse(response.body());
            } finally {
                Arrays.fill(response.body(), (byte) 0);
            }
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw failure(Failure.INTERRUPTED);
        } finally {
            inFlight.release();
        }
    }

    static JsonNode parse(byte[] body) {
        try {
            JsonNode node = JSON.readTree(body);
            if (node.isObject()) return node;
        } catch (RuntimeException ex) {
            // No conservar una excepción que pueda retener campos sensibles de la respuesta.
        }
        throw failure(Failure.INCOMPATIBLE_RESPONSE);
    }

    private String readToken() {
        try (var input = Files.newInputStream(tokenFile)) {
            byte[] token = input.readNBytes(MAX_TOKEN + 3);
            try {
                int length = token.length;
                if (length > 0 && token[length - 1] == '\n') length--;
                if (length > 0 && token[length - 1] == '\r') length--;
                if (length == 0 || length > MAX_TOKEN) throw failure(Failure.IDENTITY);
                for (int i = 0; i < length; i++) {
                    if (token[i] <= 32 || token[i] >= 127) throw failure(Failure.IDENTITY);
                }
                return new String(token, 0, length, StandardCharsets.US_ASCII);
            } finally {
                Arrays.fill(token, (byte) 0);
            }
        } catch (IOException | SecurityException ex) {
            throw failure(Failure.IDENTITY);
        }
    }

    static Failure classifyStatus(int statusCode, boolean authenticated) {
        return switch (statusCode) {
            case 401 -> Failure.IDENTITY;
            // OpenBao puede devolver 403 tanto para un token vencido como para una ACL.
            case 403 -> Failure.IDENTITY_OR_POLICY;
            case 503 -> authenticated ? Failure.SERVER_UNAVAILABLE : Failure.SEALED;
            default -> statusCode >= 500 ? Failure.SERVER_UNAVAILABLE : Failure.INCOMPATIBLE_RESPONSE;
        };
    }

    private HttpResponse<byte[]> send(HttpRequest request) throws InterruptedException {
        var exchange = http.sendAsync(request, info -> info.statusCode() == 200 ? new LimitedBody()
                : HttpResponse.BodySubscribers.replacing(new byte[0]));
        try {
            return exchange.get(REQUEST_TIMEOUT.toSeconds(), TimeUnit.SECONDS);
        } catch (TimeoutException ex) {
            backoff();
            throw failure(Failure.TIMEOUT);
        } catch (ExecutionException ex) {
            Throwable error = ex.getCause();
            if (error instanceof TransitFailure rejected) throw rejected;
            backoff();
            if (error instanceof HttpTimeoutException) throw failure(Failure.TIMEOUT);
            if (error instanceof SSLException) throw failure(Failure.TLS);
            throw failure(Failure.NETWORK);
        } finally {
            exchange.cancel(true);
        }
    }

    private static final class LimitedBody implements HttpResponse.BodySubscriber<byte[]> {
        private final HttpResponse.BodySubscriber<byte[]> body = HttpResponse.BodySubscribers.ofByteArray();
        private Flow.Subscription subscription;
        private int remaining = 65_536;

        public CompletionStage<byte[]> getBody() { return body.getBody(); }
        public void onSubscribe(Flow.Subscription upstream) {
            subscription = upstream;
            body.onSubscribe(upstream);
        }
        public void onNext(List<ByteBuffer> buffers) {
            for (ByteBuffer buffer : buffers) {
                if (buffer.remaining() > remaining) {
                    subscription.cancel();
                    body.onError(failure(Failure.INCOMPATIBLE_RESPONSE));
                    return;
                }
                remaining -= buffer.remaining();
            }
            body.onNext(buffers);
        }
        public void onError(Throwable error) { body.onError(error); }
        public void onComplete() { body.onComplete(); }
    }

    private void backoff() { retryAfter.set(System.nanoTime() + BACKOFF_NANOS); }
    private static TransitFailure failure(Failure reason) { return new TransitFailure(reason); }

    enum Failure {
        BACKOFF, SATURATED, IDENTITY, IDENTITY_OR_POLICY, SEALED, SERVER_UNAVAILABLE,
        KEY_POLICY, INCOMPATIBLE_RESPONSE, TIMEOUT, INTERRUPTED, TLS, NETWORK
    }

    static final class TransitFailure extends IllegalStateException {
        private final Failure reason;

        private TransitFailure(Failure reason) {
            super("Gestor de claves no disponible.");
            this.reason = reason;
        }

        Failure reason() { return reason; }
    }

    private enum Operation {
        KEYS("keys"), DATAKEY("datakey/plaintext"), DECRYPT("decrypt"), REWRAP("rewrap"), HEALTH(null);
        private final String path;

        Operation(String transitPath) {
            this.path = transitPath == null ? "/v1/sys/health"
                    : "/v1/transit/" + transitPath + "/" + TransitPayload.ALIAS;
        }
    }

    @Name("cl.unijud.OpenBaoRequest")
    @Label("Solicitud OpenBao")
    @Category("UNIJUD")
    @StackTrace(false)
    private static final class RequestEvent extends Event {
        String operation;
        String result;
        boolean backoff;
        int observedVersion;
    }
}
