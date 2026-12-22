package cl.unijud.poc.shareds.cryptography.transit;

import java.net.URI;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.Arrays;

/** Verifica el adaptador contra la instancia desechable montada por test-transit-java.ps1. */
public final class OpenBaoTransitLiveProbe {
    /**
     * Propósito: comprobar el adaptador Transit contra la instancia desechable del laboratorio.
     * Detalle: lee metadatos, genera una DEK, la desenvuelve, la reenvuelve y exige que el material no cambie.
     * Observación: borra las copias de la clave al terminar; no imprime secretos.
     */
    public static void main(String[] args) throws Exception {
        URI origin = URI.create("https://localhost:8200");
        Path ca = Path.of(args[0]);
        var app = new OpenBaoTransit(origin, ca, Path.of(args[1]));
        var maintenance = new OpenBaoTransit(origin, ca, Path.of(args[2]));
        if (app.clusterId().isEmpty() || app.latest() != 2) {
            throw new IllegalStateException("Metadatos inesperados en la instancia desechable.");
        }
        var key = app.generate(1);
        byte[] historical = null;
        byte[] next = null;
        try {
            historical = app.unwrap(key.wrapped());
            var wrapped = maintenance.rewrap(key.wrapped(), 2);
            next = app.unwrap(wrapped);
            if (!MessageDigest.isEqual(key.bytes(), historical) || !MessageDigest.isEqual(key.bytes(), next)) {
                throw new IllegalStateException("La DEK cambió durante el recorrido de prueba.");
            }
            System.out.println("java.metadata=PASS java.version_explicit=PASS java.unwrap=PASS java.rewrap=PASS");
        } finally {
            Arrays.fill(key.bytes(), (byte) 0);
            if (historical != null) Arrays.fill(historical, (byte) 0);
            if (next != null) Arrays.fill(next, (byte) 0);
        }
    }

    /**
     * Propósito: impedir instanciar la sonda, que solo se ejecuta por main.
     * Detalle: el constructor privado no inicializa estado.
     * Observación: no abre conexiones ni lee archivos.
     */
    private OpenBaoTransitLiveProbe() {}
}
