package cl.unijud.poc.shareds.security;

import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.springframework.core.env.Environment;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.provisioning.InMemoryUserDetailsManager;

final class DemoIdentity {
    private record Account(String username, String passwordProperty, String totpProperty, boolean required) {
    }

    private static final List<Account> ACCOUNTS = List.of(
            new Account("consulta-demo", "POC_LOGIN_PASSWORD", "POC_LOGIN_TOTP_SECRET", true),
            new Account("lector-civil", "POC_RESERVED_CIVIL_PASSWORD", "POC_RESERVED_CIVIL_TOTP_SECRET", false),
            new Account("lector-laboral", "POC_RESERVED_LABOR_PASSWORD", "POC_RESERVED_LABOR_TOTP_SECRET", false),
            new Account("auditor-demo", "POC_AUDITOR_PASSWORD", "POC_AUDITOR_TOTP_SECRET", false),
            new Account("admin-demo", "POC_ADMIN_PASSWORD", "POC_ADMIN_TOTP_SECRET", false),
            new Account("soporte-demo", "POC_SOPORTE_PASSWORD", "POC_SOPORTE_TOTP_SECRET", false));

    private final UserDetailsService users;
    private final LoginTotp totp;

    private DemoIdentity(UserDetailsService users, LoginTotp totp) {
        this.users = users;
        this.totp = totp;
    }

    UserDetailsService users() {
        return users;
    }

    LoginTotp totp() {
        return totp;
    }

    static DemoIdentity load(Environment environment, PasswordEncoder passwordEncoder) {
        var users = new InMemoryUserDetailsManager();
        var passwords = new HashSet<String>();
        var secrets = new HashMap<String, byte[]>();
        var seenSecrets = new HashSet<SecretKey>();
        for (Account account : ACCOUNTS) {
            String password = account.required()
                    ? environment.getProperty(account.passwordProperty(), "")
                    : environment.getProperty(account.passwordProperty());
            if (password == null) {
                continue;
            }
            addUser(users, passwords, password, account.username(), account.passwordProperty(), passwordEncoder);
            String encoded = environment.getProperty(account.totpProperty());
            byte[] secret = Totp.decodeBase32(encoded);
            if (secret == null) {
                throw new IllegalStateException(account.totpProperty()
                        + " debe contener un secreto Base32 sintético de 128 a 512 bits.");
            }
            if (!seenSecrets.add(new SecretKey(secret))) {
                throw new IllegalStateException("Usa un secreto TOTP distinto para cada cuenta de prueba.");
            }
            secrets.put(account.username(), secret);
        }
        return new DemoIdentity(users, new LoginTotp(secrets));
    }

    private static void addUser(InMemoryUserDetailsManager users, Set<String> passwords, String password,
            String username, String property, PasswordEncoder passwordEncoder) {
        int characters = password.codePointCount(0, password.length());
        if (password.isBlank() || characters < 15 || characters > 128) {
            throw new IllegalStateException("Define una clave sintética de 15 a 128 caracteres mediante " + property + ".");
        }
        if (!passwords.add(password)) {
            throw new IllegalStateException("Usa una clave sintética distinta para cada cuenta de prueba.");
        }
        users.createUser(User.withUsername(username)
                .password(passwordEncoder.encode(password))
                .roles("CONSULTA")
                .build());
    }

    private record SecretKey(byte[] value) {
        @Override
        public boolean equals(Object other) {
            return other instanceof SecretKey key && Arrays.equals(value, key.value);
        }

        @Override
        public int hashCode() {
            return Arrays.hashCode(value);
        }
    }
}
