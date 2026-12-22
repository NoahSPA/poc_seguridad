package cl.unijud.poc.shareds.cryptography.transit;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import tools.jackson.databind.ObjectMapper;

/** Comprobación de la instancia OpenBao de laboratorio antes de su ceremonia humana. */
public final class SealedTransitProbe {
    /**
     * Propósito: comprobar que Transit permanece cerrado mientras OpenBao está sellado.
     * Detalle: exige sello activo, un 503 en metadatos y rechazo de cifrado y descifrado, y borra el archivo temporal.
     * Observación: no usa un token real; el archivo temporal solo aporta un valor sintético.
     */
    public static void main(String[] args) throws Exception {
        URI origin = URI.create("https://openbao:8200");
        var client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(2)).build();
        var readSeal = HttpRequest.newBuilder(origin.resolve("/v1/sys/seal-status")).timeout(Duration.ofSeconds(4)).build();
        var status = client.send(readSeal, HttpResponse.BodyHandlers.ofString());
        var seal = new ObjectMapper().readTree(status.body());
        if (status.statusCode() != 200 || !seal.path("sealed").asBoolean(false)) {
            throw new IllegalStateException("Esta prueba requiere OpenBao sellado.");
        }
        Path dummy = Files.createTempFile("probe-", ".txt");
        try {
            Files.writeString(dummy, "synthetic-unprivileged-probe");
            var metadata = HttpRequest.newBuilder(origin.resolve("/v1/transit/keys/" + TransitPayload.ALIAS))
                    .header("X-Vault-Token", Files.readString(dummy)).timeout(Duration.ofSeconds(4)).build();
            int code = client.send(metadata, HttpResponse.BodyHandlers.discarding()).statusCode();
            if (code != 503) throw new IllegalStateException("Resultado Transit inesperado: " + code);
            var ca = Path.of(args[0]);
            var write = new TransitEnvelope(new OpenBaoTransit(origin, ca, dummy), () -> 1);
            var read = new TransitEnvelope(new OpenBaoTransit(origin, ca, dummy), () -> 1);
            var synthetic = new TransitPayload(1, TransitPayload.ALIAS, 1, "vault:v1:" + "A".repeat(80),
                    new byte[12], new byte[16]);
            requireClosed(() -> write.encrypt("probe", 1, new byte[1]));
            requireClosed(() -> read.decrypt("probe", 1, synthetic));
            System.out.println("sealed=true metadata=503 encrypt=REJECTED decrypt=REJECTED");
        } finally {
            Files.deleteIfExists(dummy);
        }
    }

    /**
     * Propósito: exigir que una operación Transit falle porque el gestor no está disponible.
     * Detalle: ejecuta la operación y acepta solo el fallo de estado con el mensaje genérico.
     * Observación: un éxito o un mensaje distinto se trata como error de la sonda.
     */
    private static void requireClosed(Runnable operation) {
        try {
            operation.run();
        } catch (IllegalStateException expected) {
            if ("Gestor de claves no disponible.".equals(expected.getMessage())) return;
            throw expected;
        }
        throw new AssertionError("El adaptador entregó un resultado con el gestor sellado.");
    }
}
