package cl.unijud.poc;

import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyStore;
import java.util.UUID;

import javax.net.ssl.SSLContext;
import javax.net.ssl.SSLSocket;
import javax.net.ssl.TrustManagerFactory;

import org.apache.catalina.connector.Connector;
import org.apache.coyote.http11.AbstractHttp11Protocol;
import org.apache.tomcat.util.net.SSLHostConfig;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.boot.web.server.context.WebServerApplicationContext;
import org.springframework.boot.tomcat.TomcatWebServer;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import cl.unijud.poc.shareds.security.SyntheticTotp;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "spring.datasource.url=jdbc:h2:mem:tls-check;DB_CLOSE_DELAY=-1",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.flyway.locations=classpath:db/migration",
        "server.ssl.enabled=true",
        "poc.crypto.seed-fixtures=false",
        "poc.crypto.rotate-keys=false"
})
class TlsProtocolTest {
    private static final Path STORE;
    private static final String STORE_PASSWORD = UUID.randomUUID().toString();
    private static final String LOGIN_PASSWORD = UUID.randomUUID().toString();
    private static final String CIVIL_PASSWORD = UUID.randomUUID().toString();
    private static final String LABOR_PASSWORD = UUID.randomUUID().toString();
    private static final String AUDITOR_PASSWORD = UUID.randomUUID().toString();
    private static final String ADMIN_PASSWORD = UUID.randomUUID().toString();
    private static final String SUPPORT_PASSWORD = UUID.randomUUID().toString();
    private static final String SEGURIDAD_PASSWORD = UUID.randomUUID().toString();
    private static final String TRIBUNAL_PASSWORD = UUID.randomUUID().toString();
    private static final String INGRESADOR_PASSWORD = UUID.randomUUID().toString();
    private static final String TRAMITADOR_PASSWORD = UUID.randomUUID().toString();

    static {
        try {
            STORE = Files.createTempDirectory("unijud-tls").resolve("poc.p12");
            Path keytool = Path.of(System.getProperty("java.home"), "bin", "keytool.exe");
            if (!Files.isRegularFile(keytool)) {
                keytool = Path.of(System.getProperty("java.home"), "bin", "keytool");
            }
            Process process = new ProcessBuilder(keytool.toString(), "-genkeypair", "-alias", "unijud",
                    "-keyalg", "RSA", "-keysize", "2048", "-validity", "1", "-storetype", "PKCS12",
                    "-keystore", STORE.toString(), "-storepass", STORE_PASSWORD, "-keypass", STORE_PASSWORD,
                    "-dname", "CN=127.0.0.1", "-ext", "SAN=ip:127.0.0.1")
                    .redirectErrorStream(true).start();
            String output = new String(process.getInputStream().readAllBytes());
            if (process.waitFor() != 0) {
                throw new IllegalStateException(output);
            }
        } catch (Exception failure) {
            throw new ExceptionInInitializerError(failure);
        }
    }

    @LocalServerPort
    int port;

    @Autowired
    WebServerApplicationContext server;

    @DynamicPropertySource
    static void tlsMaterial(DynamicPropertyRegistry registry) {
        registry.add("server.ssl.key-store", () -> STORE.toUri().toString());
        registry.add("server.ssl.key-store-password", () -> STORE_PASSWORD);
        registry.add("POC_LOGIN_PASSWORD", () -> LOGIN_PASSWORD);
        registry.add("POC_RESERVED_CIVIL_PASSWORD", () -> CIVIL_PASSWORD);
        registry.add("POC_RESERVED_LABOR_PASSWORD", () -> LABOR_PASSWORD);
        registry.add("POC_AUDITOR_PASSWORD", () -> AUDITOR_PASSWORD);
        registry.add("POC_ADMIN_PASSWORD", () -> ADMIN_PASSWORD);
        registry.add("POC_SOPORTE_PASSWORD", () -> SUPPORT_PASSWORD);
        registry.add("POC_SEGURIDAD_PASSWORD", () -> SEGURIDAD_PASSWORD);
        registry.add("POC_TRIBUNAL_PASSWORD", () -> TRIBUNAL_PASSWORD);
        registry.add("POC_INGRESADOR_PASSWORD", () -> INGRESADOR_PASSWORD);
        registry.add("POC_TRAMITADOR_PASSWORD", () -> TRAMITADOR_PASSWORD);
        registry.add("POC_LOGIN_TOTP_SECRET", () -> SyntheticTotp.LOGIN);
        registry.add("POC_RESERVED_CIVIL_TOTP_SECRET", () -> SyntheticTotp.CIVIL);
        registry.add("POC_RESERVED_LABOR_TOTP_SECRET", () -> SyntheticTotp.LABOR);
        registry.add("POC_AUDITOR_TOTP_SECRET", () -> SyntheticTotp.AUDITOR);
        registry.add("POC_ADMIN_TOTP_SECRET", () -> SyntheticTotp.ADMIN);
        registry.add("POC_SOPORTE_TOTP_SECRET", () -> SyntheticTotp.SUPPORT);
        registry.add("POC_SEGURIDAD_TOTP_SECRET", () -> SyntheticTotp.SEGURIDAD);
        registry.add("POC_TRIBUNAL_TOTP_SECRET", () -> SyntheticTotp.TRIBUNAL);
        registry.add("POC_INGRESADOR_TOTP_SECRET", () -> SyntheticTotp.INGRESADOR);
        registry.add("POC_TRAMITADOR_TOTP_SECRET", () -> SyntheticTotp.TRAMITADOR);
    }

    @Test
    void onlyTls12AndTls13AreEnabledAndTls13IsNegotiated() throws Exception {
        Connector connector = ((TomcatWebServer) server.getWebServer()).getTomcat().getConnector();
        var protocol = (AbstractHttp11Protocol<?>) connector.getProtocolHandler();
        SSLHostConfig host = protocol.findSslHostConfigs()[0];
        assertThat(host.getEnabledProtocols()).containsExactlyInAnyOrder("TLSv1.2", "TLSv1.3");

        SSLContext client = SSLContext.getInstance("TLS");
        KeyStore trust = KeyStore.getInstance("PKCS12");
        try (var input = Files.newInputStream(STORE)) {
            trust.load(input, STORE_PASSWORD.toCharArray());
        }
        TrustManagerFactory managers = TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm());
        managers.init(trust);
        client.init(null, managers.getTrustManagers(), null);

        try (SSLSocket socket = (SSLSocket) client.getSocketFactory().createSocket("127.0.0.1", port)) {
            socket.setEnabledProtocols(new String[] {"TLSv1.3", "TLSv1.2"});
            socket.startHandshake();
            assertThat(socket.getSession().getProtocol()).isEqualTo("TLSv1.3");
        }
        try (SSLSocket socket = (SSLSocket) client.getSocketFactory().createSocket("127.0.0.1", port)) {
            socket.setEnabledProtocols(new String[] {"TLSv1.2"});
            socket.startHandshake();
            assertThat(socket.getSession().getProtocol()).isEqualTo("TLSv1.2");
        }
    }
}
