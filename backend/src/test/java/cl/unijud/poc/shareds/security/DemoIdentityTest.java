package cl.unijud.poc.shareds.security;

import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;
import org.springframework.security.crypto.password.PasswordEncoder;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class DemoIdentityTest {
    /**
     * Propósito: impedir que el ingreso arranque con una cuenta sin clave.
     * Detalle: completa las diez cuentas y vacía la clave de tramitador-demo antes de cargar la identidad.
     * Observación: el fallo es de arranque; no queda una cuenta que entre solo con TOTP.
     */
    @Test
    void rechazaUnaCuentaSinClave() {
        MockEnvironment environment = completo();
        environment.setProperty("POC_TRAMITADOR_PASSWORD", " ");
        assertThatThrownBy(() -> DemoIdentity.load(environment, encoder()))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("POC_TRAMITADOR_PASSWORD");
    }

    /**
     * Propósito: impedir que una cuenta quede habilitada sin segundo factor.
     * Detalle: completa las diez cuentas y borra el secreto TOTP de seguridad-demo antes de cargar la identidad.
     * Observación: el proceso no distingue una cuenta exenta; falta el secreto y no arranca.
     */
    @Test
    void rechazaUnaCuentaSinTotp() {
        MockEnvironment environment = completo();
        environment.setProperty("POC_SEGURIDAD_TOTP_SECRET", "");
        assertThatThrownBy(() -> DemoIdentity.load(environment, encoder()))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("POC_SEGURIDAD_TOTP_SECRET");
    }

    /**
     * Propósito: confirmar que las diez cuentas entran solo cuando cada una tiene clave y TOTP.
     * Detalle: carga la identidad completa y resuelve tramitador-demo y seguridad-demo en el catálogo en memoria.
     * Observación: no comprueba el código de seis dígitos ni persiste las claves.
     */
    @Test
    void cargaLasDiezCuentasCuandoTodasTienenClaveYTotp() {
        DemoIdentity identity = DemoIdentity.load(completo(), encoder());
        assertThatCode(() -> identity.users().loadUserByUsername("tramitador-demo")).doesNotThrowAnyException();
        assertThatCode(() -> identity.users().loadUserByUsername("seguridad-demo")).doesNotThrowAnyException();
    }

    /**
     * Propósito: armar un entorno sintético con las once cuentas de arranque.
     * Detalle: carga clave y semilla TOTP de cada cuenta demo en propiedades de laboratorio.
     * Observación: no persiste las credenciales ni las imprime.
     */
    private static MockEnvironment completo() {
        var environment = new MockEnvironment();
        environment.setProperty("POC_LOGIN_PASSWORD", "clave-sintetica-login-01");
        environment.setProperty("POC_RESERVED_CIVIL_PASSWORD", "clave-sintetica-civil-02");
        environment.setProperty("POC_RESERVED_LABOR_PASSWORD", "clave-sintetica-labor-03");
        environment.setProperty("POC_AUDITOR_PASSWORD", "clave-sintetica-auditor-04");
        environment.setProperty("POC_ADMIN_PASSWORD", "clave-sintetica-admin-05");
        environment.setProperty("POC_SOPORTE_PASSWORD", "clave-sintetica-soporte-06");
        environment.setProperty("POC_SEGURIDAD_PASSWORD", "clave-sintetica-seguridad-07");
        environment.setProperty("POC_TRIBUNAL_PASSWORD", "clave-sintetica-tribunal-08");
        environment.setProperty("POC_INGRESADOR_PASSWORD", "clave-sintetica-ingreso-09");
        environment.setProperty("POC_TRAMITADOR_PASSWORD", "clave-sintetica-tramite-10");
        environment.setProperty("POC_MULTI_TRIBUNAL_PASSWORD", "clave-sintetica-multi-tribunal-11");
        environment.setProperty("POC_LOGIN_TOTP_SECRET", SyntheticTotp.LOGIN);
        environment.setProperty("POC_RESERVED_CIVIL_TOTP_SECRET", SyntheticTotp.CIVIL);
        environment.setProperty("POC_RESERVED_LABOR_TOTP_SECRET", SyntheticTotp.LABOR);
        environment.setProperty("POC_AUDITOR_TOTP_SECRET", SyntheticTotp.AUDITOR);
        environment.setProperty("POC_ADMIN_TOTP_SECRET", SyntheticTotp.ADMIN);
        environment.setProperty("POC_SOPORTE_TOTP_SECRET", SyntheticTotp.SUPPORT);
        environment.setProperty("POC_SEGURIDAD_TOTP_SECRET", SyntheticTotp.SEGURIDAD);
        environment.setProperty("POC_TRIBUNAL_TOTP_SECRET", SyntheticTotp.TRIBUNAL);
        environment.setProperty("POC_INGRESADOR_TOTP_SECRET", SyntheticTotp.INGRESADOR);
        environment.setProperty("POC_TRAMITADOR_TOTP_SECRET", SyntheticTotp.TRAMITADOR);
        environment.setProperty("POC_MULTI_TRIBUNAL_TOTP_SECRET", SyntheticTotp.MULTI_TRIBUNAL);
        return environment;
    }

    /**
     * Propósito: ofrecer un codificador de prueba que no aplica un hash real.
     * Detalle: devuelve un encoder anónimo cuyas operaciones de alta y coincidencia comparan el texto.
     * Observación: solo sirve en esta prueba; no protege claves fuera del laboratorio.
     */
    private static PasswordEncoder encoder() {
        return new PasswordEncoder() {
            /**
             * Propósito: aceptar la clave de prueba sin transformarla.
             * Detalle: convierte el texto recibido a cadena y lo devuelve.
             * Observación: no genera sal ni hash; el valor queda en claro en memoria de la prueba.
             */
            @Override
            public String encode(CharSequence rawPassword) {
                return rawPassword.toString();
            }

            /**
             * Propósito: comprobar la clave de prueba por igualdad de texto.
             * Detalle: compara la clave recibida con el valor ya codificado por este encoder.
             * Observación: no usa comparación de tiempo constante; no es el encoder de producción.
             */
            @Override
            public boolean matches(CharSequence rawPassword, String encodedPassword) {
                return rawPassword.toString().equals(encodedPassword);
            }
        };
    }
}
