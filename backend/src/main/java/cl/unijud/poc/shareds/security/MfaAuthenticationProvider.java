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

    MfaAuthenticationProvider(AuthenticationProvider passwords, LoginTotp totp, Clock clock) {
        this.passwords = passwords;
        this.totp = totp;
        this.clock = clock;
    }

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

    @Override
    public boolean supports(Class<?> authentication) {
        return UsernamePasswordAuthenticationToken.class.isAssignableFrom(authentication);
    }
}
