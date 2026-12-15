package cl.unijud.poc.features.causa.publica.usecases;

import java.util.Optional;

import cl.unijud.poc.features.causa.PublicCase;
import cl.unijud.poc.features.causa.publica.repositories.PublicCaseRepository;
import cl.unijud.poc.shareds.causa.Rit;
import org.springframework.stereotype.Service;

@Service
public class ConsultarCausaPublica {
    private final PublicCaseRepository cases;

    public ConsultarCausaPublica(PublicCaseRepository cases) {
        this.cases = cases;
    }

    public Answer execute(String input) {
        Optional<String> rit = Rit.normalize(input);
        if (rit.isEmpty()) {
            return new Answer(true, null);
        }
        return new Answer(false, cases.findVisible(rit.orElseThrow()).orElse(null));
    }

    public record Answer(boolean invalid, PublicCase value) {}
}
