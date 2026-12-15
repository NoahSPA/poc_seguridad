package cl.unijud.poc.shareds.cryptography;

import java.security.GeneralSecurityException;
import java.util.Arrays;
import java.util.Base64;
import java.util.regex.Pattern;

import javax.crypto.Cipher;
import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;

import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;

@Component
final class EnvironmentKeyProvider implements KeyProvider {
    private static final String WRAP_ALGORITHM = "AES_256/KW/NoPadding";
    private static final Pattern VERSION_FORMAT = Pattern.compile("V[1-9][0-9]{0,8}");
    private final Environment environment;

    EnvironmentKeyProvider(Environment environment) {
        this.environment = environment;
    }

    @Override
    public String activeVersion() throws GeneralSecurityException {
        return checkedVersion(environment.getProperty("POC_ACTIVE_KEK_VERSION", "V1"));
    }

    @Override
    public byte[] wrap(String version, SecretKey dataKey) throws GeneralSecurityException {
        Cipher cipher = Cipher.getInstance(WRAP_ALGORITHM);
        cipher.init(Cipher.WRAP_MODE, key(version));
        return cipher.wrap(dataKey);
    }

    @Override
    public SecretKey unwrap(String version, byte[] wrappedDataKey) throws GeneralSecurityException {
        Cipher cipher = Cipher.getInstance(WRAP_ALGORITHM);
        cipher.init(Cipher.UNWRAP_MODE, key(version));
        return (SecretKey) cipher.unwrap(wrappedDataKey, "AES", Cipher.SECRET_KEY);
    }

    private SecretKey key(String version) throws GeneralSecurityException {
        String encoded = environment.getProperty("POC_KEK_" + checkedVersion(version));
        if (encoded == null || encoded.length() != 44) {
            throw unavailable();
        }
        byte[] bytes;
        try {
            bytes = Base64.getDecoder().decode(encoded);
        } catch (IllegalArgumentException malformed) {
            throw unavailable();
        }
        try {
            if (bytes.length != 32) {
                throw unavailable();
            }
            return new SecretKeySpec(bytes, "AES");
        } finally {
            Arrays.fill(bytes, (byte) 0);
        }
    }

    private static String checkedVersion(String version) throws GeneralSecurityException {
        if (version == null || !VERSION_FORMAT.matcher(version).matches()) {
            throw unavailable();
        }
        return version;
    }

    private static GeneralSecurityException unavailable() {
        return new GeneralSecurityException("La clave maestra solicitada no está disponible.");
    }
}
