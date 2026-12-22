package cl.unijud.poc.shareds.cryptography.transit;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Base64;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import static org.assertj.core.api.Assertions.*;

class OpenBaoTransitContractTest {
    private static final String WRAPPER = wrapper("1");
    private static final String DEK = Base64.getEncoder().encodeToString(new byte[32]);

    /**
     * Propósito: aceptar una respuesta Transit que cumple el contrato fijado.
     * Detalle: parsea envoltorio, clave de 32 bytes y versión, y exige que el texto de la clave no revele el material.
     * Observación: borra los bytes de la clave al terminar, aunque falle una aserción.
     */
    @Test void acceptsPinnedContract() {
        var key = OpenBaoTransit.dataKey(response(WRAPPER, DEK, ",\"key_version\":1"), 1);
        try {
            assertThat(key.wrapped()).isEqualTo(WRAPPER);
            assertThat(key.bytes()).hasSize(32);
            assertThat(key.toString()).doesNotContain(DEK);
        } finally {
            Arrays.fill(key.bytes(), (byte) 0);
        }
    }

    /**
     * Propósito: rechazar una versión de clave ausente, ambigua o distinta de la pedida.
     * Detalle: recorre campos inválidos, un envoltorio de otra versión y una versión esperada no positiva.
     * Observación: el fallo se presenta como indisponibilidad del gestor, sin causa ni cuerpo.
     */
    @Test void rejectsAbsentConflictingOrAmbiguousVersion() {
        for (String field : new String[]{"", ",\"key_version\":null", ",\"key_version\":0", ",\"key_version\":2",
                ",\"key_version\":\"1\"", ",\"key_version\":1.0", ",\"key_version\":4294967297"}) {
            assertRejected(() -> OpenBaoTransit.dataKey(response(WRAPPER, DEK, field), 1));
        }
        assertRejected(() -> OpenBaoTransit.dataKey(response(wrapper("2"), DEK, ",\"key_version\":1"), 1));
        assertRejected(() -> OpenBaoTransit.dataKey(response(WRAPPER, DEK, ",\"key_version\":1"), 0));
    }

    /**
     * Propósito: rechazar envoltorios mal formados y claves que no miden 256 bits.
     * Detalle: prueba versiones, relleno y longitudes inválidas del envoltorio y de la clave en claro.
     * Observación: no intenta descifrar ni registrar el material rechazado.
     */
    @Test void rejectsMalformedWrapperAndNon256BitKey() {
        for (String wrapper : new String[]{"vault:v1:", "vault:v1:YQ==", wrapper("0"), wrapper("-1"),
                wrapper("01"), wrapper("2147483648"), WRAPPER + "\n", WRAPPER.substring(0, 88) + "="}) {
            assertRejected(() -> OpenBaoTransit.dataKey(response(wrapper.replace("\n", "\\n"), DEK, ",\"key_version\":1"), 1));
        }
        for (String dek : new String[]{"", "invalid!", "YQ==", Base64.getEncoder().encodeToString(new byte[33])}) {
            assertRejected(() -> OpenBaoTransit.dataKey(response(WRAPPER, dek, ",\"key_version\":1"), 1));
        }
    }

    /**
     * Propósito: rechazar JSON duplicado, con cola o de otra forma sin filtrar el cuerpo.
     * Detalle: parsea objetos repetidos, tokens extra, arreglos y JSON truncado.
     * Observación: el mensaje de fallo es genérico y no incluye el fixture.
     */
    @Test void rejectsDuplicateFieldsTrailingTokensAndOtherJsonShapesWithoutDisclosure() {
        assertRejected(() -> parse("{\"secret-fixture\": 1, \"secret-fixture\": 2}"));
        assertRejected(() -> parse("{} {\"secret-fixture\": 2}"));
        assertRejected(() -> parse("[\"secret-fixture\"]"));
        assertRejected(() -> parse("{\"secret-fixture\": "));
    }

    /**
     * Propósito: clasificar el estado HTTP del gestor sin leer el cuerpo de error.
     * Detalle: mapea 401, 403, 503 sellado o no, y un redireccionamiento a fallos tipados.
     * Observación: un código no previsto cae en respuesta incompatible.
     */
    @Test void classifiesStatusWithoutReadingErrorBodies() {
        assertThat(OpenBaoTransit.classifyStatus(401, true)).isEqualTo(OpenBaoTransit.Failure.IDENTITY);
        assertThat(OpenBaoTransit.classifyStatus(403, true)).isEqualTo(OpenBaoTransit.Failure.IDENTITY_OR_POLICY);
        assertThat(OpenBaoTransit.classifyStatus(503, false)).isEqualTo(OpenBaoTransit.Failure.SEALED);
        assertThat(OpenBaoTransit.classifyStatus(503, true)).isEqualTo(OpenBaoTransit.Failure.SERVER_UNAVAILABLE);
        assertThat(OpenBaoTransit.classifyStatus(307, true)).isEqualTo(OpenBaoTransit.Failure.INCOMPATIBLE_RESPONSE);
    }

    /**
     * Propósito: armar un envoltorio Transit sintético con la versión pedida.
     * Detalle: concatena el prefijo vault, la versión y un relleno fijo de prueba.
     * Observación: no llama al gestor ni usa material de clave real.
     */
    private static String wrapper(String version) {
        return "vault:v" + version + ":" + "A".repeat(80);
    }

    /**
     * Propósito: construir el JSON de respuesta Transit usado por las aserciones.
     * Detalle: serializa envoltorio, clave y el campo adicional de versión y lo parsea.
     * Observación: no valida el contrato; solo prepara el nodo.
     */
    private static JsonNode response(String wrapper, String dek, String additionalField) {
        return parse("{\"ciphertext\":\"" + wrapper + "\",\"plaintext\":\"" + dek + "\"" + additionalField + "}");
    }

    /**
     * Propósito: parsear un cuerpo Transit con el mismo lector de producción.
     * Detalle: convierte el texto a bytes UTF-8 y delega en el parser del adaptador.
     * Observación: un cuerpo inválido lanza el fallo genérico del gestor.
     */
    private static JsonNode parse(String body) {
        return OpenBaoTransit.parse(body.getBytes(StandardCharsets.UTF_8));
    }

    /**
     * Propósito: exigir que una operación Transit falle de forma cerrada.
     * Detalle: espera el fallo tipado, el mensaje genérico y la ausencia de causa.
     * Observación: no inspecciona el cuerpo original que provocó el rechazo.
     */
    private static void assertRejected(ThrowingCallable call) {
        assertThatThrownBy(call).isInstanceOf(OpenBaoTransit.TransitFailure.class)
                .hasMessage("Gestor de claves no disponible.").hasNoCause();
    }
}
