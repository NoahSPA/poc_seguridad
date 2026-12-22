package cl.unijud.poc.shareds.security;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class TotpTest {
    private static final byte[] RFC_SECRET = "12345678901234567890".getBytes(StandardCharsets.US_ASCII);

    /**
     * Propósito: comprobar que el TOTP coincide con los vectores SHA-1 del RFC 6238.
     * Detalle: calcula códigos de ocho y seis dígitos en instantes conocidos y decodifica semillas Base32 de prueba.
     * Observación: usa la semilla pública del RFC; no toca cuentas del laboratorio.
     */
    @Test
    void matchesRfc6238Sha1Vectors() {
        assertThat(Totp.code(RFC_SECRET, 59L / 30, 8)).isEqualTo("94287082");
        assertThat(Totp.code(RFC_SECRET, 1_111_111_109L / 30, 8)).isEqualTo("07081804");
        assertThat(Totp.code(RFC_SECRET, 1_111_111_111L / 30, 8)).isEqualTo("14050471");
        assertThat(Totp.code(RFC_SECRET, 1_234_567_890L / 30, 8)).isEqualTo("89005924");
        assertThat(Totp.code(RFC_SECRET, 2_000_000_000L / 30, 8)).isEqualTo("69279037");
        assertThat(Totp.code(RFC_SECRET, 20_000_000_000L / 30, 8)).isEqualTo("65353130");
        assertThat(Totp.code(RFC_SECRET, Instant.ofEpochSecond(59))).isEqualTo("287082");
        assertThat(Totp.decodeBase32("GEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQ")).isEqualTo(RFC_SECRET);
        assertThat(Totp.decodeBase32("A".repeat(32))).isEqualTo(new byte[20]);
        byte[] ones = new byte[20];
        java.util.Arrays.fill(ones, (byte) 0xff);
        assertThat(Totp.decodeBase32("7".repeat(32))).isEqualTo(ones);
    }

    /**
     * Propósito: impedir reutilizar un código TOTP ya aceptado en el mismo paso.
     * Detalle: consume el código vigente, rechaza el reintento, el código vacío y el de otra cuenta, y acepta el paso siguiente.
     * Observación: el rechazo no distingue código inválido de paso ya usado.
     */
    @Test
    void rejectsAConsumedStepAndAcceptsTheFollowingOne() {
        byte[] secret = Totp.decodeBase32(SyntheticTotp.LOGIN);
        var totp = new LoginTotp(name -> "consulta-demo".equals(name) ? secret.clone() : null);
        Instant now = Instant.parse("2026-12-11T13:00:00Z");
        String code = Totp.code(secret, now);
        assertThat(totp.consume("consulta-demo", code, now)).isTrue();
        assertThat(totp.consume("consulta-demo", code, now)).isFalse();
        assertThat(totp.consume("consulta-demo", "000000", now)).isFalse();
        assertThat(totp.consume("consulta-demo", "", now)).isFalse();
        Instant next = now.plusSeconds(Totp.PERIOD_SECONDS);
        assertThat(totp.consume("consulta-demo", Totp.code(secret, next), next)).isTrue();
        assertThat(totp.consume("otra-cuenta", code, next)).isFalse();
    }
}
