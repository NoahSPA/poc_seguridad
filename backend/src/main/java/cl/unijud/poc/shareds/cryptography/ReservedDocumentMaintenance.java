package cl.unijud.poc.shareds.cryptography;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.sql.SQLException;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;

import javax.sql.DataSource;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

@Component
final class ReservedDocumentMaintenance implements ApplicationRunner {
    private final KeyProvider keys;
    private final EnvelopeCrypto crypto;
    private final ReservedDocumentStore store;
    private final DataSource dataSource;
    private final boolean seedFixtures;
    private final boolean rotateKeys;
    private final boolean ephemeralKey;

    /**
     * Propósito: preparar las tareas de fixtures sintéticos y rotación de sobres reservados.
     * Detalle: recibe proveedor de claves, cifrado, repositorio y configuración de operación Oracle.
     * Observación: no permite combinar KEK efímera con el backend Oracle.
     */
    ReservedDocumentMaintenance(KeyProvider keys, EnvelopeCrypto crypto, ReservedDocumentStore store, DataSource dataSource,
            @Value("${poc.crypto.seed-fixtures:false}") boolean seedFixtures,
            @Value("${poc.crypto.rotate-keys:false}") boolean rotateKeys,
            @Value("${poc.crypto.ephemeral-kek:false}") boolean ephemeralKey) {
        this.keys = keys;
        this.crypto = crypto;
        this.store = store;
        this.dataSource = dataSource;
        this.seedFixtures = seedFixtures;
        this.rotateKeys = rotateKeys;
        this.ephemeralKey = ephemeralKey;
    }

    @Override
    /**
     * Propósito: ejecutar al arranque las tareas criptográficas opcionales configuradas.
     * Detalle: rechaza modo efímero, crea fixtures sintéticos y/o reenvuelve sobres hacia la KEK activa.
     * Observación: las tareas solo se ejecutan cuando las propiedades explícitas están habilitadas.
     */
    public void run(ApplicationArguments arguments) throws GeneralSecurityException, SQLException {
        if ((seedFixtures || rotateKeys) && ephemeralKey) {
            throw new IllegalStateException("La KEK temporal y las fixtures efímeras no están soportadas: el backend usa Oracle.");
        }
        if (seedFixtures) {
            for (String rit : List.of("C-310-2026", "O-410-2026")) {
                seed(rit);
            }
        }
        if (rotateKeys) {
            rotateToActiveVersion();
        }
    }

    /**
     * Propósito: crear un documento sintético cifrado cuando aún no existe.
     * Detalle: genera texto de prueba, lo cifra con el RIT y versión inicial, lo persiste y limpia los bytes en finally.
     * Observación: nunca usa contenido judicial real.
     */
    private void seed(String rit) throws GeneralSecurityException {
        if (store.latest(rit).isPresent()) {
            return;
        }
        byte[] plaintext = ("Documento sintético UNIJUD · " + UUID.randomUUID()).getBytes(StandardCharsets.UTF_8);
        try {
            store.insert(rit, 1, crypto.encrypt(rit, 1, plaintext));
        } finally {
            Arrays.fill(plaintext, (byte) 0);
        }
    }

    /**
     * Propósito: migrar envolturas que usan una KEK antigua a la versión activa.
     * Detalle: recorre sobres pendientes, reenvuelve la DEK y actualiza mediante compare-and-set.
     * Observación: no cambia ciphertext, nonce, AAD ni versión de contenido; ante concurrencia exige reintento controlado.
     */
    void rotateToActiveVersion() throws GeneralSecurityException {
        String targetVersion = keys.activeVersion();
        for (var document : store.wrappedWithOtherVersions(targetVersion)) {
            var rotated = crypto.rewrap(document.rit(), document.contentVersion(), document.envelope(), targetVersion);
            if (!store.replaceWrapping(document, rotated)) {
                throw new IllegalStateException("El sobre cambió durante la rotación. Repite la operación con ambas versiones disponibles.");
            }
        }
    }
}
