package cl.unijud.poc.shareds.cryptography;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.security.SecureRandom;
import java.util.Arrays;
import java.util.Base64;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;

/**
 * Medición opt-in del coste local del sobre AES-GCM con datos sintéticos.
 *
 * <p>No prueba Oracle, OpenBao, autorización ni entrega HTTP. Su salida solo puede
 * alimentar el Observatorio después de revisar entorno, commit y resultados.</p>
 */
@Tag("measurement")
class EnvelopeCryptoMeasurementTest {
    private static final int PAYLOAD_BYTES = 1024 * 1024;
    private static final int WARMUP = 20;
    private static final int SAMPLES = 100;
    private static final String RIT = "C-310-2026";

    /**
     * Propósito: medir percentiles locales de cifrado y descifrado del sobre AES-GCM.
     * Detalle: omite la prueba si no se pidió, calienta, toma muestras sintéticas y escribe el JSON de métricas.
     * Observación: no mide Oracle, OpenBao, HTTP ni autorización; borra el texto claro al terminar.
     */
    @Test
    void writesSyntheticCryptoPercentiles() throws Exception {
        assumeTrue(Boolean.getBoolean("poc.crypto.measurement"),
                "Medición opt-in: usar -Dpoc.crypto.measurement=true");

        var environment = new MockEnvironment().withProperty("POC_KEK_V1", key());
        var crypto = new EnvelopeCrypto(new EnvironmentKeyProvider(environment));
        byte[] plaintext = new byte[PAYLOAD_BYTES];
        new SecureRandom().nextBytes(plaintext);

        for (int i = 0; i < WARMUP; i++) {
            var envelope = crypto.encrypt(RIT, i + 1, plaintext);
            assertThat(crypto.decrypt(RIT, i + 1, envelope)).hasSize(PAYLOAD_BYTES);
        }

        long[] encryptNanos = new long[SAMPLES];
        long[] decryptNanos = new long[SAMPLES];
        var envelopes = new EnvelopeCrypto.Envelope[SAMPLES];
        for (int i = 0; i < SAMPLES; i++) {
            long started = System.nanoTime();
            envelopes[i] = crypto.encrypt(RIT, WARMUP + i + 1, plaintext);
            encryptNanos[i] = System.nanoTime() - started;
        }
        for (int i = 0; i < SAMPLES; i++) {
            long started = System.nanoTime();
            byte[] result = crypto.decrypt(RIT, WARMUP + i + 1, envelopes[i]);
            decryptNanos[i] = System.nanoTime() - started;
            assertThat(result).hasSize(PAYLOAD_BYTES);
            Arrays.fill(result, (byte) 0);
        }
        Arrays.fill(plaintext, (byte) 0);

        Path output = Path.of(System.getProperty("poc.crypto.measurement.output",
                "target/crypto-metrics/envelope-aes-gcm.json"));
        Files.createDirectories(output.toAbsolutePath().getParent());
        Files.writeString(output, """
                {
                  "algorithm": "AES-256-GCM",
                  "fixtureBytes": %d,
                  "warmup": %d,
                  "samples": %d,
                  "encrypt": {"p50Ns": %d, "p95Ns": %d, "p99Ns": %d},
                  "decrypt": {"p50Ns": %d, "p95Ns": %d, "p99Ns": %d},
                  "scope": "JCA local; no Oracle, OpenBao, HTTP or authorization"
                }
                """.formatted(PAYLOAD_BYTES, WARMUP, SAMPLES,
                percentile(encryptNanos, 0.50), percentile(encryptNanos, 0.95), percentile(encryptNanos, 0.99),
                percentile(decryptNanos, 0.50), percentile(decryptNanos, 0.95), percentile(decryptNanos, 0.99)));
    }

    /**
     * Propósito: obtener un percentil de las muestras de tiempo sin interpolar.
     * Detalle: clona y ordena los nanosegundos y devuelve el valor del índice superior.
     * Observación: no modifica el arreglo original ni descarta valores atípicos.
     */
    private static long percentile(long[] values, double quantile) {
        long[] sorted = values.clone();
        Arrays.sort(sorted);
        int index = Math.min(sorted.length - 1, (int) Math.ceil(sorted.length * quantile) - 1);
        return sorted[index];
    }

    /**
     * Propósito: generar una KEK sintética solo para esta medición local.
     * Detalle: llena 32 bytes aleatorios y los codifica en Base64.
     * Observación: no lee la KEK del laboratorio ni la persiste.
     */
    private static String key() {
        byte[] bytes = new byte[32];
        new SecureRandom().nextBytes(bytes);
        return Base64.getEncoder().encodeToString(bytes);
    }
}
