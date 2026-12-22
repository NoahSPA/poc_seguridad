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

    /**
     * Propósito: construir el cliente Transit con TLS privado, CA explícita y origen HTTPS acotado.
     * Detalle: rechaza diagnóstico HTTP/TLS, valida el origen, carga la CA en un almacén PKCS12, exige identificación HTTPS y desactiva redirecciones.
     * Observación: no lee el token en la construcción; un origen con usuario, consulta, fragmento o ruta distinta de / falla cerrado.
     */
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

    /**
     * Propósito: impedir diagnósticos HTTP o TLS que podrían registrar tokens o respuestas criptográficas.
     * Detalle: revisa propiedades del sistema y argumentos de la JVM para las opciones de log HTTP y depuración TLS.
     * Observación: si alguna opción tiene valor, la construcción del cliente se aborta.
     */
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

    /**
     * Propósito: obtener y validar la versión de KEK activa publicada por Transit.
     * Detalle: observa la consulta de claves, valida la política remota y devuelve la última versión.
     * Observación: no exporta la KEK; una política incompatible o una versión ausente falla cerrado.
     */
    @Override public int latest() {
        return observe(Operation.KEYS, () -> validateKey(transit(Operation.KEYS, null)));
    }

    /**
     * Propósito: verificar que la clave remota sea AES-GCM no exportable y con la política esperada.
     * Detalle: exige tipo, alias, prohibición de borrado, exportación, respaldo en claro y derivación, rotación automática en cero y versión positiva.
     * Observación: cualquier desviación se trata como política de clave inválida o respuesta incompatible.
     */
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

    /**
     * Propósito: leer el identificador del clúster y confirmar que OpenBao esté inicializado, abierto y activo.
     * Detalle: consulta salud sin token de Transit y valida la respuesta antes de devolver el identificador.
     * Observación: un clúster sellado, en espera o con identificador mal formado falla cerrado.
     */
    public String clusterId() {
        return observe(Operation.HEALTH, () -> validateCluster(exchange(Operation.HEALTH, null)));
    }

    /**
     * Propósito: validar la respuesta de salud sin aceptar clústeres sellados, en espera o ambiguos.
     * Detalle: exige inicializado verdadero, sellado y standby falsos, e identificador con formato UUID hexadecimal.
     * Observación: no interpreta otros campos de salud; una respuesta incompleta se trata como incompatible.
     */
    private static String validateCluster(JsonNode health) {
        String clusterId = text(health, "cluster_id");
        if (!health.path("initialized").isBoolean() || !health.path("initialized").asBoolean()
                || !isFalse(health, "sealed") || !isFalse(health, "standby")
                || !clusterId.matches("[0-9a-f]{8}(?:-[0-9a-f]{4}){3}-[0-9a-f]{12}")) {
            throw failure(Failure.INCOMPATIBLE_RESPONSE);
        }
        return clusterId;
    }

    /**
     * Propósito: solicitar una DEK de 256 bits bajo la versión de KEK aprobada y validar el envoltorio.
     * Detalle: rechaza versión no positiva, pide la clave de datos y convierte la respuesta en DEK más envoltura.
     * Observación: la KEK no sale del gestor; el consumidor debe limpiar los bytes de la DEK.
     */
    @Override public DataKey generate(int approvedVersion) {
        return observe(Operation.DATAKEY, () -> {
            if (approvedVersion <= 0) throw failure(Failure.KEY_POLICY);
            return dataKey(transit(Operation.DATAKEY, Map.of("bits", 256, "key_version", approvedVersion)),
                    approvedVersion);
        });
    }

    /**
     * Propósito: convertir la respuesta de generación en una DEK validada y un wrapper versionado.
     * Detalle: exige la envoltura de la versión aprobada, decodifica la DEK de 32 bytes y arma el registro.
     * Observación: una respuesta incompatible no entrega bytes parciales de clave.
     */
    static DataKey dataKey(JsonNode data, int approvedVersion) {
        // En el motor fijado a 2.7.3 el campo se verificó mediante una solicitud TLS real.
        String wrapper = checkedWrapper(data, approvedVersion, true);
        return new DataKey(decode(data), wrapper);
    }

    /**
     * Propósito: desenvolver una DEK validada para un descifrado autorizado.
     * Detalle: exige una envoltura con versión positiva, pide el descifrado a Transit y decodifica 32 bytes.
     * Observación: el arreglo resultante pertenece al consumidor y debe limpiarse; la KEK no se exporta.
     */
    @Override public byte[] unwrap(String wrapped) {
        return observe(Operation.DECRYPT, () -> {
            if (TransitPayload.wrapperVersion(wrapped) == 0) throw failure(Failure.KEY_POLICY);
            return decode(transit(Operation.DECRYPT, Map.of("ciphertext", wrapped)));
        });
    }

    /**
     * Propósito: reenvolver una DEK hacia una versión objetivo sin devolver material de clave en claro.
     * Detalle: exige destino positivo y envoltura válida, pide el rewrap y comprueba que el resultado corresponda al destino.
     * Observación: no entrega la DEK; una respuesta con versión distinta falla cerrado.
     */
    @Override public String rewrap(String wrapped, int target) {
        return observe(Operation.REWRAP, () -> {
            if (target <= 0 || TransitPayload.wrapperVersion(wrapped) == 0) throw failure(Failure.KEY_POLICY);
            return checkedWrapper(transit(Operation.REWRAP, Map.of("ciphertext", wrapped, "key_version", target)),
                    target, false);
        });
    }

    /**
     * Propósito: aceptar solo una envoltura Transit cuya versión coincida con la esperada.
     * Detalle: lee el ciphertext, valida formato y versión, y si hay campo de versión exige que coincida.
     * Observación: una envoltura mal formada o de otra versión se trata como respuesta incompatible.
     */
    private static String checkedWrapper(JsonNode data, int expected, boolean requireVersionField) {
        String wrapper = text(data, "ciphertext");
        if (!TransitPayload.validWrapper(wrapper, expected)
                || ((requireVersionField || data.has("key_version"))
                    && positiveVersion(data.path("key_version")) != expected)) {
            throw failure(Failure.INCOMPATIBLE_RESPONSE);
        }
        return wrapper;
    }

    /**
     * Propósito: interpretar una versión de clave solo si es un entero positivo convertible.
     * Detalle: devuelve el entero cuando el nodo es integral, cabe en int y es mayor que cero; en otro caso devuelve cero.
     * Observación: el cero obliga al llamador a fallar cerrado; no lanza por sí mismo.
     */
    private static int positiveVersion(JsonNode version) {
        return version.isIntegralNumber() && version.canConvertToInt() && version.asInt() > 0
                ? version.asInt() : 0;
    }

    /**
     * Propósito: exigir que un campo booleano de política esté presente y sea falso.
     * Detalle: lee el campo y acepta solo un booleano cuyo valor sea falso.
     * Observación: un campo ausente o de otro tipo se trata como no falso.
     */
    private static boolean isFalse(JsonNode data, String field) {
        var value = data.path(field);
        return value.isBoolean() && !value.asBoolean();
    }

    /**
     * Propósito: exigir que un campo numérico de política esté presente y valga cero.
     * Detalle: acepta solo un entero convertible cuyo valor sea exactamente cero.
     * Observación: un campo ausente o no entero no se considera cero.
     */
    private static boolean isZero(JsonNode data, String field) {
        var value = data.path(field);
        return value.isIntegralNumber() && value.canConvertToInt() && value.asInt() == 0;
    }

    /**
     * Propósito: leer un campo de texto de la respuesta sin aceptar otros tipos.
     * Detalle: devuelve la cadena si el campo es texto; en otro caso devuelve vacío.
     * Observación: el vacío posterior suele provocar fallo cerrado en la validación del llamador.
     */
    private static String text(JsonNode data, String field) {
        var value = data.path(field);
        return value.isString() ? value.asString() : "";
    }

    /**
     * Propósito: decodificar exclusivamente una DEK Base64 de 32 bytes.
     * Detalle: exige longitud Base64 de 44, decodifica y acepta solo 32 bytes; si el tamaño es otro, limpia el arreglo.
     * Observación: un Base64 inválido o una longitud distinta falla cerrado sin incluir la respuesta del gestor.
     */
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

    /**
     * Propósito: extraer el objeto de datos de una respuesta Transit autenticada.
     * Detalle: ejecuta el intercambio y exige que el campo de datos sea un objeto JSON.
     * Observación: una respuesta sin objeto de datos se trata como incompatible.
     */
    private JsonNode transit(Operation operation, Map<String, ?> body) {
        JsonNode data = exchange(operation, body).path("data");
        if (!data.isObject()) throw failure(Failure.INCOMPATIBLE_RESPONSE);
        return data;
    }

    /**
     * Propósito: ejecutar una operación Transit registrando resultado y estado de backoff en JFR.
     * Detalle: inicia el evento, ejecuta la acción, marca OK o el motivo del fallo y confirma el evento al terminar.
     * Observación: no registra token ni material de clave; la versión observada solo se anota en la consulta de claves.
     */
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

    /**
     * Propósito: enviar una solicitud HTTP acotada a OpenBao y devolver solo un JSON objeto válido.
     * Detalle: respeta backoff y el límite de ocho solicitudes, adjunta token salvo en salud, exige estado 200, interpreta el cuerpo y lo limpia.
     * Observación: un estado distinto de 200 se clasifica sin conservar el cuerpo; la interrupción restaura la bandera del hilo.
     */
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

    /**
     * Propósito: interpretar el cuerpo HTTP como un objeto JSON estricto.
     * Detalle: lee el árbol con detección de duplicados y tokens sobrantes, y exige que la raíz sea un objeto.
     * Observación: un JSON inválido falla cerrado sin conservar una excepción que pueda retener campos sensibles.
     */
    static JsonNode parse(byte[] body) {
        try {
            JsonNode node = JSON.readTree(body);
            if (node.isObject()) return node;
        } catch (RuntimeException ex) {
            // No conservar una excepción que pueda retener campos sensibles de la respuesta.
        }
        throw failure(Failure.INCOMPATIBLE_RESPONSE);
    }

    /**
     * Propósito: leer el token de identidad desde archivo sin conservarlo en un búfer reutilizable.
     * Detalle: lee como máximo el límite más saltos de línea, recorta CR/LF, exige ASCII imprimible y limpia el arreglo.
     * Observación: un archivo ilegible, vacío o fuera de límite se traduce en fallo de identidad; el token no se registra.
     */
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

    /**
     * Propósito: traducir un código HTTP de OpenBao a una categoría de fallo cerrada.
     * Detalle: mapea 401 a identidad, 403 a identidad o política, 503 según autenticación, otros 5xx a indisponibilidad y el resto a respuesta incompatible.
     * Observación: no distingue en 403 entre token vencido y ACL; el mensaje al llamador permanece genérico.
     */
    static Failure classifyStatus(int statusCode, boolean authenticated) {
        return switch (statusCode) {
            case 401 -> Failure.IDENTITY;
            // OpenBao puede devolver 403 tanto para un token vencido como para una ACL.
            case 403 -> Failure.IDENTITY_OR_POLICY;
            case 503 -> authenticated ? Failure.SERVER_UNAVAILABLE : Failure.SEALED;
            default -> statusCode >= 500 ? Failure.SERVER_UNAVAILABLE : Failure.INCOMPATIBLE_RESPONSE;
        };
    }

    /**
     * Propósito: completar la solicitud HTTP con tiempo máximo y cuerpo limitado solo en respuestas 200.
     * Detalle: envía de forma asíncrona, espera el tiempo de solicitud, clasifica timeout, TLS o red, y cancela el intercambio al terminar.
     * Observación: un timeout o fallo de red activa backoff; el cuerpo de error no se conserva.
     */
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

        /**
         * Propósito: entregar el cuerpo acumulado cuando la suscripción termine dentro del límite.
         * Detalle: delega en el suscriptor de arreglo de bytes subyacente.
         * Observación: un exceso de tamaño cancela antes y no entrega el cuerpo completo.
         */
        public CompletionStage<byte[]> getBody() { return body.getBody(); }

        /**
         * Propósito: aceptar la suscripción del flujo HTTP y conservarla para poder cancelar.
         * Detalle: guarda la suscripción y la reenvía al suscriptor interno.
         * Observación: la cancelación posterior depende de haber recibido esta suscripción.
         */
        public void onSubscribe(Flow.Subscription upstream) {
            subscription = upstream;
            body.onSubscribe(upstream);
        }

        /**
         * Propósito: acumular el cuerpo HTTP solo mientras no supere 65536 bytes.
         * Detalle: recorre los búferes, cancela y señala respuesta incompatible si un fragmento excede lo restante, y si no descuenta y reenvía.
         * Observación: el exceso cierra la lectura; no se entrega un cuerpo truncado como válido.
         */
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

        /**
         * Propósito: propagar un error del flujo HTTP al suscriptor interno.
         * Detalle: reenvía la causa recibida sin reinterpretarla.
         * Observación: no intenta recuperar ni reintentar la lectura del cuerpo.
         */
        public void onError(Throwable error) { body.onError(error); }

        /**
         * Propósito: señalar el fin del cuerpo HTTP cuando no hubo exceso de tamaño.
         * Detalle: reenvía la finalización al suscriptor interno.
         * Observación: no valida el JSON; esa comprobación ocurre después en el intercambio.
         */
        public void onComplete() { body.onComplete(); }
    }

    /**
     * Propósito: aplazar nuevas solicitudes durante un intervalo fijo tras un fallo de disponibilidad.
     * Detalle: fija el instante de reintento a tres segundos desde ahora.
     * Observación: las solicitudes posteriores fallan cerrado con backoff hasta que venza el intervalo.
     */
    private void backoff() { retryAfter.set(System.nanoTime() + BACKOFF_NANOS); }

    /**
     * Propósito: crear el error uniforme del gestor de claves con una categoría interna.
     * Detalle: construye un fallo con mensaje genérico y conserva el motivo solo para observabilidad.
     * Observación: el mensaje no incluye token, cuerpo HTTP ni material criptográfico.
     */
    private static TransitFailure failure(Failure reason) { return new TransitFailure(reason); }

    enum Failure {
        BACKOFF, SATURATED, IDENTITY, IDENTITY_OR_POLICY, SEALED, SERVER_UNAVAILABLE,
        KEY_POLICY, INCOMPATIBLE_RESPONSE, TIMEOUT, INTERRUPTED, TLS, NETWORK
    }

    static final class TransitFailure extends IllegalStateException {
        private final Failure reason;

        /**
         * Propósito: traducir una categoría de fallo Transit a una excepción de estado ilegal.
         * Detalle: usa un mensaje genérico de gestor no disponible y guarda el motivo interno.
         * Observación: el motivo no se incluye en el mensaje visible al llamador.
         */
        private TransitFailure(Failure reason) {
            super("Gestor de claves no disponible.");
            this.reason = reason;
        }

        Failure reason() { return reason; }
    }

    private enum Operation {
        KEYS("keys"), DATAKEY("datakey/plaintext"), DECRYPT("decrypt"), REWRAP("rewrap"), HEALTH(null);
        private final String path;

        /**
         * Propósito: fijar la ruta HTTP de cada operación Transit o de salud.
         * Detalle: si no hay ruta Transit usa salud del sistema; si la hay, arma la ruta del alias de clave reservada.
         * Observación: la ruta no incluye token ni material de clave.
         */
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
