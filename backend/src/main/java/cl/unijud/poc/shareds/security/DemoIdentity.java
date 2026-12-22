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
    private record Account(String username, String passwordProperty, String totpProperty) {
    }

    private static final List<Account> ACCOUNTS = List.of(
            new Account("consulta-demo", "POC_LOGIN_PASSWORD", "POC_LOGIN_TOTP_SECRET"),
            new Account("lector-civil", "POC_RESERVED_CIVIL_PASSWORD", "POC_RESERVED_CIVIL_TOTP_SECRET"),
            new Account("lector-laboral", "POC_RESERVED_LABOR_PASSWORD", "POC_RESERVED_LABOR_TOTP_SECRET"),
            new Account("auditor-demo", "POC_AUDITOR_PASSWORD", "POC_AUDITOR_TOTP_SECRET"),
            new Account("admin-demo", "POC_ADMIN_PASSWORD", "POC_ADMIN_TOTP_SECRET"),
            new Account("soporte-demo", "POC_SOPORTE_PASSWORD", "POC_SOPORTE_TOTP_SECRET"),
            new Account("seguridad-demo", "POC_SEGURIDAD_PASSWORD", "POC_SEGURIDAD_TOTP_SECRET"),
            new Account("tribunal-demo", "POC_TRIBUNAL_PASSWORD", "POC_TRIBUNAL_TOTP_SECRET"),
            new Account("ingresador-demo", "POC_INGRESADOR_PASSWORD", "POC_INGRESADOR_TOTP_SECRET"),
            new Account("tramitador-demo", "POC_TRAMITADOR_PASSWORD", "POC_TRAMITADOR_TOTP_SECRET"),
            new Account("multi-tribunal-demo", "POC_MULTI_TRIBUNAL_PASSWORD", "POC_MULTI_TRIBUNAL_TOTP_SECRET"));

    private final UserDetailsService users;
    private final LoginTotp totp;

    /**
     * Propósito: retener el directorio y el verificador TOTP ya validados al arrancar.
     * Detalle: guarda el servicio de usuarios y el LoginTotp construidos por load.
     * Observación: no vuelve a leer el entorno.
     */
    private DemoIdentity(UserDetailsService users, LoginTotp totp) {
        this.users = users;
        this.totp = totp;
    }

    /**
     * Propósito: entregar el directorio en memoria de las cuentas de demostración.
     * Detalle: devuelve el UserDetailsService cargado al arrancar.
     * Observación: no recarga claves ni crea usuarios nuevos.
     */
    UserDetailsService users() {
        return users;
    }

    /**
     * Propósito: entregar el verificador TOTP ligado a las semillas de demostración.
     * Detalle: devuelve el LoginTotp que resuelve la semilla por nombre de cuenta.
     * Observación: no expone el mapa de secretos al llamador.
     */
    LoginTotp totp() {
        return totp;
    }

    /**
     * Propósito: exigir clave y TOTP distintos en cada cuenta de prueba antes de abrir el ingreso.
     * Detalle: recorre el catálogo de arranque, rechaza una clave ausente o repetida y registra el secreto Base32 de esa misma cuenta.
     * Observación: no hay cuenta opcional; si falta un secreto el proceso no arranca y el login no queda a medias.
     */
    static DemoIdentity load(Environment environment, PasswordEncoder passwordEncoder) {
        var users = new InMemoryUserDetailsManager();
        var passwords = new HashSet<String>();
        var secrets = new HashMap<String, byte[]>();
        var seenSecrets = new HashSet<SecretKey>();
        for (Account account : ACCOUNTS) {
            String password = environment.getProperty(account.passwordProperty(), "");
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
        return new DemoIdentity(users, new LoginTotp(name -> {
            byte[] secret = secrets.get(name);
            return secret == null ? null : secret.clone();
        }));
    }

    /**
     * Propósito: registrar una cuenta de demostración solo si su clave sintética es válida y única.
     * Detalle: exige entre 15 y 128 caracteres, rechaza una clave repetida y crea el usuario en memoria con el hash y el rol de consulta.
     * Observación: no registra la clave en claro; un fallo aborta el arranque.
     */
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
        /**
         * Propósito: detectar semillas TOTP repetidas al cargar las cuentas de prueba.
         * Detalle: compara el arreglo de bytes con igualdad de contenido cuando el otro objeto es SecretKey.
         * Observación: no usa igualdad de referencia; dos arreglos distintos con los mismos bytes cuentan como el mismo secreto.
         */
        @Override
        public boolean equals(Object other) {
            return other instanceof SecretKey key && Arrays.equals(value, key.value);
        }

        /**
         * Propósito: permitir usar SecretKey como clave de un conjunto al detectar secretos repetidos.
         * Detalle: calcula el hash a partir del contenido del arreglo de bytes.
         * Observación: el hash no sustituye la comparación de equals.
         */
        @Override
        public int hashCode() {
            return Arrays.hashCode(value);
        }
    }
}
