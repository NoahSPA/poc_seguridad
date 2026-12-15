package cl.unijud.poc.features.causa.publica.controllers;

import java.util.Optional;

import cl.unijud.poc.features.causa.PublicCase;
import cl.unijud.poc.features.causa.publica.usecases.ConsultarCausaPublica;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
class PublicCaseController {
    private final ConsultarCausaPublica consulta;

    PublicCaseController(ConsultarCausaPublica consulta) {
        this.consulta = consulta;
    }

    @GetMapping("/api/v1/causas/publicas")
    ResponseEntity<PublicCase> findByRit(
            @RequestParam(name = "rit", defaultValue = "") String input) {
        var answer = consulta.execute(input);
        if (answer.invalid()) {
            return ResponseEntity.badRequest().build();
        }
        return ResponseEntity.of(Optional.ofNullable(answer.value()));
    }
}
