package cl.unijud.poc.features.causa.publica.usecases;

import java.util.Optional;

import cl.unijud.poc.features.causa.PublicCase;
import cl.unijud.poc.features.causa.publica.repositories.PublicCaseRepository;
import cl.unijud.poc.shareds.causa.Rit;
import org.springframework.stereotype.Service;

@Service
public class ConsultarCausaPublica {
    private final PublicCaseRepository cases;

    /**
     * Propósito: conectar el caso de uso con el repositorio de causas públicas.
     * Detalle: recibe la dependencia de persistencia y la conserva para ejecutar consultas normalizadas.
     * Observación: el constructor no valida ni consulta datos.
     */
    public ConsultarCausaPublica(PublicCaseRepository cases) {
        this.cases = cases;
    }

    /**
     * Propósito: consultar una causa pública a partir de la entrada del cliente.
     * Detalle: normaliza el RIT; si el formato es inválido marca la respuesta y, si es válido, busca solo una fila visible.
     * Observación: no diferencia una causa inexistente de una causa excluida por clasificación.
     */
    public Answer execute(String input) {
        Optional<String> rit = Rit.normalize(input);
        if (rit.isEmpty()) {
            return new Answer(true, null);
        }
        return new Answer(false, cases.findVisible(rit.orElseThrow()).orElse(null));
    }

    public record Answer(boolean invalid, PublicCase value) {}
}
