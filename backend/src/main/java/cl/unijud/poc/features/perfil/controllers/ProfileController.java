package cl.unijud.poc.features.perfil.controllers;

import java.util.regex.Pattern;

import cl.unijud.poc.features.perfil.usecases.ConsultarPerfil;
import org.springframework.dao.DataAccessException;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
class ProfileController {
    private static final Pattern USERNAME = Pattern.compile("[a-z0-9][a-z0-9-]{0,63}");
    private final ConsultarPerfil perfil;

    ProfileController(ConsultarPerfil perfil) {
        this.perfil = perfil;
    }

    @GetMapping("/api/v1/perfil")
    ResponseEntity<ConsultarPerfil.View> profile(Authentication authentication) {
        if (authentication == null || !USERNAME.matcher(authentication.getName()).matches()) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).cacheControl(CacheControl.noStore()).build();
        }
        try {
            return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                    .body(perfil.execute(authentication.getName()));
        } catch (DataAccessException unavailable) {
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).cacheControl(CacheControl.noStore()).build();
        }
    }
}
