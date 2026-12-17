package cl.unijud.poc.shareds.causa;

import java.util.Locale;
import java.util.Optional;
import java.util.regex.Pattern;

public final class Rit {
    private static final Pattern FORMAT = Pattern.compile("[A-Z]-[1-9][0-9]{0,8}-[0-9]{4}", Pattern.CASE_INSENSITIVE);

    /**
     * Propósito: impedir la creación de instancias de una utilidad estática.
     * Detalle: mantiene el constructor inaccesible para que solo se use normalize.
     * Observación: la clase no mantiene estado.
     */
    private Rit() {}

    /**
     * Propósito: validar y canonicalizar un identificador RIT recibido por la API.
     * Detalle: elimina espacios exteriores, comprueba el patrón permitido y devuelve el valor en mayúsculas.
     * Observación: una entrada nula provoca NullPointerException; los controladores deben entregar una cadena segura.
     */
    public static Optional<String> normalize(String input) {
        String stripped = input.strip();
        if (!FORMAT.matcher(stripped).matches()) {
            return Optional.empty();
        }
        return Optional.of(stripped.toUpperCase(Locale.ROOT));
    }
}
