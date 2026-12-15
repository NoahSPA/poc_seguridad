package cl.unijud.poc.shareds.cryptography;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.util.Arrays;

import org.springframework.context.ApplicationContext;

public final class LargeDocumentFixture {
    private static final int BYTES = 1_048_576;
    private static final String CONTENT = ("UNIJUD synthetic benchmark document\n".repeat(BYTES / 36 + 1))
            .substring(0, BYTES);

    private LargeDocumentFixture() {}

    public static void seed(ApplicationContext context, String rit) throws GeneralSecurityException {
        byte[] plaintext = CONTENT.getBytes(StandardCharsets.US_ASCII);
        try {
            var envelope = context.getBean(EnvelopeCrypto.class).encrypt(rit, 2, plaintext);
            context.getBean(ReservedDocumentStore.class).insert(rit, 2, envelope);
        } finally {
            Arrays.fill(plaintext, (byte) 0);
        }
    }

    public static boolean matches(String body) {
        return CONTENT.equals(body);
    }
}
