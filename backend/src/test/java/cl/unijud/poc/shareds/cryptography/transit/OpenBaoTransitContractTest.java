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

    @Test void rejectsAbsentConflictingOrAmbiguousVersion() {
        for (String field : new String[]{"", ",\"key_version\":null", ",\"key_version\":0", ",\"key_version\":2",
                ",\"key_version\":\"1\"", ",\"key_version\":1.0", ",\"key_version\":4294967297"}) {
            assertRejected(() -> OpenBaoTransit.dataKey(response(WRAPPER, DEK, field), 1));
        }
        assertRejected(() -> OpenBaoTransit.dataKey(response(wrapper("2"), DEK, ",\"key_version\":1"), 1));
        assertRejected(() -> OpenBaoTransit.dataKey(response(WRAPPER, DEK, ",\"key_version\":1"), 0));
    }

    @Test void rejectsMalformedWrapperAndNon256BitKey() {
        for (String wrapper : new String[]{"vault:v1:", "vault:v1:YQ==", wrapper("0"), wrapper("-1"),
                wrapper("01"), wrapper("2147483648"), WRAPPER + "\n", WRAPPER.substring(0, 88) + "="}) {
            assertRejected(() -> OpenBaoTransit.dataKey(response(wrapper.replace("\n", "\\n"), DEK, ",\"key_version\":1"), 1));
        }
        for (String dek : new String[]{"", "invalid!", "YQ==", Base64.getEncoder().encodeToString(new byte[33])}) {
            assertRejected(() -> OpenBaoTransit.dataKey(response(WRAPPER, dek, ",\"key_version\":1"), 1));
        }
    }

    @Test void rejectsDuplicateFieldsTrailingTokensAndOtherJsonShapesWithoutDisclosure() {
        assertRejected(() -> parse("{\"secret-fixture\": 1, \"secret-fixture\": 2}"));
        assertRejected(() -> parse("{} {\"secret-fixture\": 2}"));
        assertRejected(() -> parse("[\"secret-fixture\"]"));
        assertRejected(() -> parse("{\"secret-fixture\": "));
    }

    @Test void classifiesStatusWithoutReadingErrorBodies() {
        assertThat(OpenBaoTransit.classifyStatus(401, true)).isEqualTo(OpenBaoTransit.Failure.IDENTITY);
        assertThat(OpenBaoTransit.classifyStatus(403, true)).isEqualTo(OpenBaoTransit.Failure.IDENTITY_OR_POLICY);
        assertThat(OpenBaoTransit.classifyStatus(503, false)).isEqualTo(OpenBaoTransit.Failure.SEALED);
        assertThat(OpenBaoTransit.classifyStatus(503, true)).isEqualTo(OpenBaoTransit.Failure.SERVER_UNAVAILABLE);
        assertThat(OpenBaoTransit.classifyStatus(307, true)).isEqualTo(OpenBaoTransit.Failure.INCOMPATIBLE_RESPONSE);
    }

    private static String wrapper(String version) {
        return "vault:v" + version + ":" + "A".repeat(80);
    }

    private static JsonNode response(String wrapper, String dek, String additionalField) {
        return parse("{\"ciphertext\":\"" + wrapper + "\",\"plaintext\":\"" + dek + "\"" + additionalField + "}");
    }

    private static JsonNode parse(String body) {
        return OpenBaoTransit.parse(body.getBytes(StandardCharsets.UTF_8));
    }

    private static void assertRejected(ThrowingCallable call) {
        assertThatThrownBy(call).isInstanceOf(OpenBaoTransit.TransitFailure.class)
                .hasMessage("Gestor de claves no disponible.").hasNoCause();
    }
}
