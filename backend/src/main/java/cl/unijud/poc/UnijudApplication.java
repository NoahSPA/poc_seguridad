package cl.unijud.poc;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.SQLException;

import cl.unijud.poc.shareds.audit.AuditProvisioning;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.boot.security.autoconfigure.UserDetailsServiceAutoConfiguration;
import org.springframework.context.event.EventListener;

@SpringBootApplication(exclude = UserDetailsServiceAutoConfiguration.class)
public class UnijudApplication {
    /**
     * Propósito: iniciar la aplicación o ejecutar el aprovisionamiento de auditoría solicitado.
     * Detalle: interpreta el argumento operacional y, cuando no está presente, delega el arranque a Spring Boot.
     * Observación: el modo de aprovisionamiento termina antes de iniciar el servidor web.
     */
    public static void main(String[] args) throws SQLException {
        if (args.length == 1 && args[0].equals("--provision-audit")) {
            AuditProvisioning.run();
            return;
        }
        SpringApplication.run(UnijudApplication.class, args);
    }

    @EventListener(ApplicationReadyEvent.class)
    void signalReadiness() throws IOException {
        String readyFile = System.getenv("POC_READY_FILE");
        if (readyFile != null) {
            Files.createFile(Path.of(readyFile));
        }
    }
}
