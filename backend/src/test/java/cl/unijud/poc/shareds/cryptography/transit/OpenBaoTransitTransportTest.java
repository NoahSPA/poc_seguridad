package cl.unijud.poc.shareds.cryptography.transit;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpsConfigurator;
import com.sun.net.httpserver.HttpsServer;
import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.KeyStore;
import java.time.Duration;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import javax.net.ssl.KeyManagerFactory;
import javax.net.ssl.SSLContext;
import jdk.jfr.Recording;
import jdk.jfr.consumer.RecordingFile;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.api.parallel.Resources;
import static org.assertj.core.api.Assertions.*;

@ResourceLock(Resources.SYSTEM_PROPERTIES)
class OpenBaoTransitTransportTest {
    private static final String EVENT = "cl.unijud.OpenBaoRequest";
    private static final String KEY_METADATA = """
            {"data":{"name":"unijud-reservados","type":"aes256-gcm96","derived":false,
            "deletion_allowed":false,"exportable":false,"allow_plaintext_backup":false,
            "auto_rotate_period":0,"latest_version":1}}
            """;

    /**
     * Propósito: impedir que el cliente Transit arranque con diagnóstico HTTP o TLS activo.
     * Detalle: activa cada propiedad de traza, intenta construir el cliente y restaura el valor previo.
     * Observación: el rechazo ocurre antes de leer el token o el certificado.
     */
    @Test void refusesHttpAndTlsTracingBeforeLoadingSecrets(@TempDir Path directory) {
        for (String key : new String[]{"jdk.httpclient.HttpClient.log", "javax.net.debug"}) {
            String previous = System.setProperty(key, "all");
            try {
                assertThatIllegalStateException().isThrownBy(() -> new OpenBaoTransit(
                        URI.create("https://localhost"), directory.resolve("missing-ca"), directory.resolve("token")))
                        .withMessage("El diagnóstico HTTP/TLS es incompatible con OpenBao Transit.");
            } finally {
                if (previous == null) System.clearProperty(key);
                else System.setProperty(key, previous);
            }
        }
    }

    /**
     * Propósito: verificar TLS, recambio de token y diagnósticos que no filtran el cuerpo.
     * Detalle: levanta un HTTPS local, prueba identidad, política, tamaño, host, tiempo de espera y backoff, y revisa eventos JFR.
     * Observación: no usa la instancia real de OpenBao; el token de prueba no se escribe en la excepción.
     */
    @Test void verifiesTlsAndAppliesTokenReplacementAndSafeDiagnostics(@TempDir Path directory) throws Exception {
        var keytool = Path.of(System.getProperty("java.home"), "bin", "keytool");
        var secret = "synthetic-fixture-password";
        Path keystore = directory.resolve("fixture.p12");
        Process generate = new ProcessBuilder(keytool.toString(), "-genkeypair", "-alias", "test",
                "-keyalg", "EC", "-dname", "CN=localhost", "-ext", "SAN=dns:localhost", "-validity", "2",
                "-storetype", "PKCS12", "-keystore", keystore.toString(), "-storepass", secret)
                .redirectOutput(ProcessBuilder.Redirect.DISCARD).redirectError(ProcessBuilder.Redirect.DISCARD).start();
        try {
            assertThat(generate.waitFor(20, TimeUnit.SECONDS)).isTrue();
            assertThat(generate.exitValue()).isZero();
        } finally {
            generate.destroyForcibly();
        }
        var keys = KeyStore.getInstance(keystore.toFile(), secret.toCharArray());
        var managers = KeyManagerFactory.getInstance(KeyManagerFactory.getDefaultAlgorithm());
        managers.init(keys, secret.toCharArray());
        var ssl = SSLContext.getInstance("TLS");
        ssl.init(managers.getKeyManagers(), null, null);
        Path ca = Files.write(directory.resolve("trusted-fixture.der"), keys.getCertificate("test").getEncoded());
        var expectedToken = new AtomicReference<>("initial-test-token");
        var response = new AtomicReference<>(KEY_METADATA);
        var server = HttpsServer.create(new InetSocketAddress(InetAddress.getByName("127.0.0.1"), 0), 0);
        server.setHttpsConfigurator(new HttpsConfigurator(ssl));
        server.createContext("/v1/transit/keys/unijud-reservados", exchange -> {
            try (exchange) {
                if (!expectedToken.get().equals(exchange.getRequestHeaders().getFirst("X-Vault-Token"))) {
                    reply(exchange, 403, "fixture diagnostic must never appear in a Java exception");
                    return;
                }
                reply(exchange, 200, response.get());
            }
        });
        server.createContext("/v1/sys/health", exchange -> {
            try (exchange) {
                try {
                    Thread.sleep(Duration.ofSeconds(8));
                } catch (InterruptedException ex) {
                    Thread.currentThread().interrupt();
                }
            }
        });
        server.start();
        try (var recording = new Recording()) {
            recording.enable(EVENT).withThreshold(Duration.ZERO);
            recording.start();
            int port = server.getAddress().getPort();
            Path token = directory.resolve("token");
            var client = new OpenBaoTransit(URI.create("https://localhost:" + port), ca, token);
            rejected(client::latest, OpenBaoTransit.Failure.IDENTITY);
            Files.writeString(token, "initial-test-token");
            assertThat(client.latest()).isOne();
            expectedToken.set("replacement-test-token");
            rejected(client::latest, OpenBaoTransit.Failure.IDENTITY_OR_POLICY);
            Files.move(Files.writeString(directory.resolve("next"), expectedToken.get()), token,
                    StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            assertThat(client.latest()).isOne();

            response.set(KEY_METADATA.replace("\"auto_rotate_period\":0", "\"auto_rotate_period\":3600"));
            rejected(client::latest, OpenBaoTransit.Failure.KEY_POLICY);
            response.set(" ".repeat(65_537));
            rejected(client::latest, OpenBaoTransit.Failure.INCOMPATIBLE_RESPONSE);
            var wrongHost = new OpenBaoTransit(URI.create("https://127.0.0.1:" + port), ca, token);
            rejected(wrongHost::latest, OpenBaoTransit.Failure.TLS);
            rejected(client::clusterId, OpenBaoTransit.Failure.TIMEOUT);
            rejected(client::latest, OpenBaoTransit.Failure.BACKOFF);

            recording.stop();
            Path log = directory.resolve("transit.jfr");
            recording.dump(log);
            var events = RecordingFile.readAllEvents(log).stream()
                    .filter(event -> EVENT.equals(event.getEventType().getName())).toList();
            assertThat(events).extracting(event -> event.getString("operation")).containsOnly("KEYS", "HEALTH");
            assertThat(events).extracting(event -> event.getString("result")).contains("OK", "IDENTITY",
                    "IDENTITY_OR_POLICY", "KEY_POLICY", "INCOMPATIBLE_RESPONSE", "TLS", "TIMEOUT", "BACKOFF");
            assertThat(events).allSatisfy(event -> {
                assertThat(event.getStackTrace()).isNull();
                boolean observed = "KEYS".equals(event.getString("operation")) && "OK".equals(event.getString("result"));
                assertThat(event.getInt("observedVersion")).isEqualTo(observed ? 1 : 0);
            });
        } finally {
            server.stop(0);
        }
    }

    /**
     * Propósito: responder al cliente de prueba con un estado y un cuerpo JSON.
     * Detalle: fija el tipo de contenido, envía las cabeceras y escribe los bytes del cuerpo.
     * Observación: no registra el cuerpo ni el token de la petición.
     */
    private static void reply(HttpExchange exchange, int status, String body) throws IOException {
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", "application/json");
        exchange.sendResponseHeaders(status, bytes.length);
        exchange.getResponseBody().write(bytes);
    }

    /**
     * Propósito: exigir un fallo Transit tipado sin filtrar el diagnóstico del servidor.
     * Detalle: ejecuta la operación, espera el mensaje genérico, sin causa, y la razón esperada.
     * Observación: no acepta un éxito parcial ni un mensaje del cuerpo remoto.
     */
    private static void rejected(Runnable operation, OpenBaoTransit.Failure expected) {
        assertThatExceptionOfType(OpenBaoTransit.TransitFailure.class).isThrownBy(operation::run)
                .withMessage("Gestor de claves no disponible.").withNoCause()
                .satisfies(error -> assertThat(error.reason()).isEqualTo(expected));
    }
}
