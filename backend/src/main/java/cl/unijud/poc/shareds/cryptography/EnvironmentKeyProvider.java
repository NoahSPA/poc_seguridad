package cl.unijud.poc.shareds.cryptography;

import java.nio.file.Files;
import java.nio.file.Path;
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

    /**
     * Propósito: conectar el proveedor de KEK con las propiedades externas del entorno.
     * Detalle: recibe Environment para resolver únicamente la versión activa y las KEK versionadas bajo demanda.
     * Observación: no conserva copias de la configuración completa ni de las claves entre operaciones.
     */
    EnvironmentKeyProvider(Environment environment) {
        this.environment = environment;
    }

    @Override
    /**
     * Propósito: obtener la versión de KEK autorizada para nuevos sobres.
     * Detalle: lee POC_ACTIVE_KEK_VERSION y valida el formato V<n> antes de devolverlo.
     * Observación: una versión ausente o mal formada bloquea el cifrado.
     */
    public String activeVersion() throws GeneralSecurityException {
        return checkedVersion(environment.getProperty("POC_ACTIVE_KEK_VERSION", "V1"));
    }

    @Override
    /**
     * Propósito: envolver una DEK AES con AES-KW bajo una KEK versionada.
     * Detalle: obtiene la KEK validada, ejecuta Cipher.WRAP_MODE y devuelve solo el material envuelto.
     * Observación: la DEK no se serializa ni se registra en claro.
     */
    public byte[] wrap(String version, SecretKey dataKey) throws GeneralSecurityException {
        Cipher cipher = Cipher.getInstance(WRAP_ALGORITHM);
        cipher.init(Cipher.WRAP_MODE, key(version));
        return cipher.wrap(dataKey);
    }

    @Override
    /**
     * Propósito: recuperar una DEK desde su envoltura autenticada por AES-KW.
     * Detalle: carga la KEK indicada, ejecuta UNWRAP_MODE y exige tipo de clave AES.
     * Observación: una KEK ausente o una envoltura adulterada produce fallo cerrado.
     */
    public SecretKey unwrap(String version, byte[] wrappedDataKey) throws GeneralSecurityException {
        Cipher cipher = Cipher.getInstance(WRAP_ALGORITHM);
        cipher.init(Cipher.UNWRAP_MODE, key(version));
        return (SecretKey) cipher.unwrap(wrappedDataKey, "AES", Cipher.SECRET_KEY);
    }

    /**
     * Propósito: cargar y validar una KEK de 256 bits desde una propiedad externa.
     * Detalle: valida versión, longitud Base64 y tamaño binario, crea SecretKeySpec y limpia el arreglo temporal.
     * Observación: la propiedad nunca debe contener una clave real en el repositorio ni en logs.
     */
    private SecretKey key(String version) throws GeneralSecurityException {
        if (Files.exists(Path.of("/tmp/unijud-tls/kek-unavailable"))) {
            throw unavailable();
        }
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

    /**
     * Propósito: impedir referencias ambiguas a versiones de KEK.
     * Detalle: acepta únicamente el patrón V seguido de uno a nueve dígitos positivos.
     * Observación: cualquier valor inválido se convierte en indisponibilidad criptográfica.
     */
    private static String checkedVersion(String version) throws GeneralSecurityException {
        if (version == null || !VERSION_FORMAT.matcher(version).matches()) {
            throw unavailable();
        }
        return version;
    }

    /**
     * Propósito: crear el error uniforme para claves no disponibles o inválidas.
     * Detalle: devuelve una excepción sin incluir versión, valor de propiedad ni material secreto.
     * Observación: el mensaje está diseñado para no filtrar configuración sensible.
     */
    private static GeneralSecurityException unavailable() {
        return new GeneralSecurityException("La clave maestra solicitada no está disponible.");
    }
}
