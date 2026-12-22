package cl.unijud.poc.shareds.security;

import java.time.Clock;

import org.springframework.security.authentication.AuthenticationProvider;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;

final class MfaAuthenticationProvider implements AuthenticationProvider {
    private final AuthenticationProvider passwords;
    private final LoginTotp totp;
    private final Clock clock;

    /**
     * Propósito: componer la comprobación de clave con la del segundo factor.
     * Detalle: guarda el proveedor de contraseña, el verificador TOTP y el reloj.
     * Observación: no autentica por sí mismo.
     */
    MfaAuthenticationProvider(AuthenticationProvider passwords, LoginTotp totp, Clock clock) {
        this.passwords = passwords;
        this.totp = totp;
        this.clock = clock;
    }

    /**
     * Propósito: autenticar solo cuando la clave y el TOTP son válidos en el mismo intento.
     * Detalle: ignora tokens que no son de usuario y clave, autentica la clave, consume el código TOTP y, si falla, lanza credenciales inválidas.
     * Observación: un TOTP ausente se trata como código vacío. El rechazo no indica cuál factor falló más allá del mensaje genérico.
     */
    @Override
    public Authentication authenticate(Authentication authentication) {
        if (!(authentication instanceof UsernamePasswordAuthenticationToken token)) {
            return null;
        }
        String code = token.getDetails() instanceof TotpDetails details ? details.code() : "";
        Authentication authenticated = passwords.authenticate(token);
        if (!totp.consume(authenticated.getName(), code, clock.instant())) {
            throw new BadCredentialsException("Factor rechazado");
        }
        return authenticated;
    }

    /**
     * Propósito: declarar que este proveedor atiende tokens de usuario y clave.
     * Detalle: acepta UsernamePasswordAuthenticationToken y sus subtipos.
     * Observación: no cubre otros mecanismos de autenticación.
     */
    @Override
    public boolean supports(Class<?> authentication) {
        return UsernamePasswordAuthenticationToken.class.isAssignableFrom(authentication);
    }
}
