package cl.unijud.poc.shareds.causa;

import java.util.Locale;
import java.util.Optional;
import java.util.regex.Pattern;

public final class Rit {
    private static final Pattern FORMAT = Pattern.compile("[A-Z]-[1-9][0-9]{0,8}-[0-9]{4}", Pattern.CASE_INSENSITIVE);

    private Rit() {}

    public static Optional<String> normalize(String input) {
        String stripped = input.strip();
        if (!FORMAT.matcher(stripped).matches()) {
            return Optional.empty();
        }
        return Optional.of(stripped.toUpperCase(Locale.ROOT));
    }
}
