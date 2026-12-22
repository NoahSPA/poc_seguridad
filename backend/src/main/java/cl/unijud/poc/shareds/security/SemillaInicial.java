package cl.unijud.poc.shareds.security;

import java.util.List;

import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.core.env.Environment;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

@Component
@Profile("oracle")
class SemillaInicial implements ApplicationRunner {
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

    private final Environment environment;
    private final PasswordEncoder passwordEncoder;
    private final CredencialRepositorio credenciales;

    /**
     * Propósito: completar en Oracle las cuentas de arranque que ya tienen secreto de entorno.
     * Detalle: guarda el codificador, el entorno y el repositorio de credenciales.
     * Observación: no construye el catálogo que usa el ingreso.
     */
    SemillaInicial(Environment environment, PasswordEncoder passwordEncoder, CredencialRepositorio credenciales) {
        this.environment = environment;
        this.passwordEncoder = passwordEncoder;
        this.credenciales = credenciales;
    }

    /**
     * Propósito: copiar a la base la clave y la semilla de las cuentas de arranque.
     * Detalle: recorre el catálogo de arranque, exige clave y semilla Base32, y completa la fila sin hash o la reemplaza si el laboratorio pide sincronizar o si la cuenta es la de varios tribunales.
     * Observación: una cuenta creada después conserva su propia credencial. Si falta un secreto de arranque el proceso no continúa.
     */
    @Override
    public void run(org.springframework.boot.ApplicationArguments arguments) {
        for (Account account : ACCOUNTS) {
            String password = environment.getProperty(account.passwordProperty(), "");
            String semilla = environment.getProperty(account.totpProperty(), "");
            if (password.isBlank() || Totp.decodeBase32(semilla) == null) {
                throw new IllegalStateException("Falta la credencial de arranque de " + account.username() + ".");
            }
            String hash = passwordEncoder.encode(password);
            if (account.username().equals("multi-tribunal-demo")) {
                credenciales.reemplazar(account.username(), hash, semilla.trim());
                continue;
            }
            boolean sincronizar = environment.getProperty(
                    "poc.login.sync-startup-credentials",
                    Boolean.class,
                    environment.getProperty("POC_LOGIN_SYNC_STARTUP_CREDENTIALS", Boolean.class, false));
            if (sincronizar || account.username().equals("multi-tribunal-demo")) {
                credenciales.reemplazar(account.username(), hash, semilla.trim());
            } else {
                credenciales.completarSiFalta(account.username(), hash, semilla.trim());
            }
        }
    }
}
