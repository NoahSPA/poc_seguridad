package cl.unijud.poc;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.boot.security.autoconfigure.UserDetailsServiceAutoConfiguration;
import org.springframework.context.event.EventListener;

@SpringBootApplication(exclude = UserDetailsServiceAutoConfiguration.class)
public class UnijudApplication {
    /**
     * Propósito: arrancar el servidor de la PoC con la configuración de Spring Boot.
     * Detalle: delega el arranque a SpringApplication y no interpreta argumentos propios.
     * Observación: no crea el archivo de disponibilidad; esa señal queda para el evento de aplicación lista.
     */
    public static void main(String[] args) {
        SpringApplication.run(UnijudApplication.class, args);
    }

    /**
     * Propósito: avisar al entorno de prueba que el proceso ya acepta tráfico.
     * Detalle: si existe la variable de archivo de disponibilidad, crea ese archivo vacío.
     * Observación: si la variable no está definida no escribe nada; un fallo de E/S se propaga y no se silencia.
     */
    @EventListener(ApplicationReadyEvent.class)
    void signalReadiness() throws IOException {
        String readyFile = System.getenv("POC_READY_FILE");
        if (readyFile != null) {
            Files.createFile(Path.of(readyFile));
        }
    }
}
