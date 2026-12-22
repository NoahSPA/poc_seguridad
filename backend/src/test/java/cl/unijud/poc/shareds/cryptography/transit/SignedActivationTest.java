package cl.unijud.poc.shareds.cryptography.transit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.MessageDigest;
import java.security.Signature;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import tools.jackson.databind.ObjectMapper;

class SignedActivationTest {
    private static final String SNAPSHOT_HASH = "a".repeat(64);
    private static final String VALID = """
            {
              "manifestVersion":2,"environment":"poc","managerId":"manager","clusterId":"cluster",
              "mount":"transit","keyAlias":"unijud-reservados","keyVersion":1,"state":"ACTIVE",
              "sealGeneration":"GEN-fixture","snapshotId":"snapshot","snapshotSha256":"%s",
              "backupCopies":[
                {"copyId":"copy-1","storageDomain":"a","verificationEvidenceId":"verification-a"},
                {"copyId":"copy-2","storageDomain":"b","verificationEvidenceId":"verification-b"}
              ],
              "oracleBackupId":"oracle-backup","oracleScn":48391,"canaryId":"canary",
              "restoreEvidenceId":"recovery","restoreResult":"PASSED","verifiedAt":"2026-12-14T09:00:00Z",
              "issuedAt":"2026-12-14T10:00:00Z","expiresAt":"2026-12-14T12:00:00Z",
              "approvalId":"approval","sequence":42,"signerId":"custody-authority","custodians":["c1","c2","c3"]
            }
            """.formatted(SNAPSHOT_HASH);

    @TempDir Path temporary;
    private KeyPair trusted;
    private Path bundle;
    private SignedActivation activation;
    private final AtomicReference<String> liveCluster = new AtomicReference<>("cluster");

    /**
     * Propósito: preparar un verificador de activación con clave de confianza y reloj fijo.
     * Detalle: genera un par Ed25519, escribe la clave pública y construye SignedActivation sobre el directorio temporal.
     * Observación: no firma todavía el manifiesto; cada caso decide el contenido del paquete.
     */
    @BeforeEach
    void setup() throws Exception {
        trusted = KeyPairGenerator.getInstance("Ed25519").generateKeyPair();
        bundle = temporary.resolve("bundle.json");
        Path key = Files.write(temporary.resolve("authority.der"), trusted.getPublic().getEncoded());
        var expected = new SignedActivation.Expected("poc", "manager", "cluster", "custody-authority",
                "GEN-fixture", "snapshot", SNAPSHOT_HASH);
        var clock = Clock.fixed(Instant.parse("2026-12-14T11:00:00Z"), ZoneOffset.UTC);
        activation = new SignedActivation(bundle, key, expected, liveCluster::get, clock);
    }

    /**
     * Propósito: leer la aprobación firmada exacta y rechazarla si cambia el clúster vivo.
     * Detalle: firma el manifiesto válido, comprueba versión, secuencia, caducidad y digest, y cambia el identificador de clúster.
     * Observación: no consulta OpenBao; el clúster vivo es una referencia en memoria.
     */
    @Test
    void reportsTheExactSignedApprovalAndChecksLiveCluster() throws Exception {
        sign(VALID);
        var approved = activation.observedApproval();
        assertEquals(1, approved.version());
        assertEquals(42L, approved.sequence());
        assertEquals(Instant.parse("2026-12-14T12:00:00Z"), approved.expiresAt());
        byte[] digest = MessageDigest.getInstance("SHA-256").digest(VALID.getBytes(StandardCharsets.UTF_8));
        assertEquals(HexFormat.of().formatHex(digest), approved.digest());
        liveCluster.set("other");
        assertThrows(IllegalStateException.class, activation::observedApproval);
    }

    /**
     * Propósito: aceptar una caducidad con precisión de microsegundos como la de Oracle.
     * Detalle: firma el manifiesto con esa marca temporal y exige el mismo instante al leer la aprobación.
     * Observación: no redondea al segundo.
     */
    @Test
    void acceptsOracleMicrosecondPrecision() throws Exception {
        String expiry = "2026-12-14T12:00:00.123456Z";
        sign(VALID.replace("2026-12-14T12:00:00Z", expiry));
        assertEquals(Instant.parse(expiry), activation.approval().expiresAt());
    }

    /**
     * Propósito: rechazar manifiestos firmados cuyos atributos no cumplen el contrato.
     * Detalle: sustituye un fragmento válido por uno inválido, firma y exige fallo al leer la aprobación.
     * Observación: la firma intacta no basta si el contenido es inválido.
     */
    @ParameterizedTest
    @CsvSource(delimiter = '|', quoteCharacter = '\'', textBlock = """
            "manifestVersion":2|"manifestVersion":1
            "sequence":42|"sequence":"42"
            "sequence":42|"sequence":9223372036854775808
            "sequence":42|"sequence":42,"sequence":43
            "sequence":42|"sequence":42,"extra":true
            "environment":"poc"|"environment":"other"
            "managerId":"manager"|"managerId":"other"
            "clusterId":"cluster"|"clusterId":"other"
            "signerId":"custody-authority"|"signerId":"other"
            "keyAlias":"unijud-reservados"|"keyAlias":"other"
            "snapshotId":"snapshot"|"snapshotId":"other"
            "sealGeneration":"GEN-fixture"|"sealGeneration":"other"
            "oracleBackupId":"oracle-backup"|"oracleBackupId":null
            "oracleScn":48391|"oracleScn":0
            "restoreEvidenceId":"recovery"|"restoreEvidenceId":""
            "restoreResult":"PASSED"|"restoreResult":"NOT_EXECUTED"
            "state":"ACTIVE"|"state":"REVOKED"
            "storageDomain":"b"|"storageDomain":"a"
            "custodians":["c1","c2","c3"]|"custodians":["c1","c2"]
            "custodians":["c1","c2","c3"]|"custodians":["c1","c2","c2"]
            2026-12-14T12:00:00Z|2026-12-14T11:00:00Z
            2026-12-14T12:00:00Z|2026-12-14T12:00:00.123456789Z
            2026-12-14T12:00:00Z|2027-12-14T12:00:00Z
            2026-12-14T10:00:00Z|2026-12-14T11:30:00Z
            """)
    void rejectsSignedManifestsWithInvalidAttributes(String original, String invalid) throws Exception {
        assertTrue(VALID.contains(original), original);
        sign(VALID.replace(original, invalid));
        assertThrows(IllegalStateException.class, activation::approval);
    }

    /**
     * Propósito: rechazar paquetes sin firma autorizada intacta.
     * Detalle: prueba ausencia de archivo útil, manifiesto alterado, otra clave y un paquete incompleto.
     * Observación: no acepta una firma de un par distinto al de confianza.
     */
    @Test
    void rejectsBundlesWithoutAnIntactAuthorizedSignature() throws Exception {
        assertThrows(IllegalStateException.class, activation::approval);
        byte[] signature = signature(VALID, trusted);
        write(VALID + " ", signature);
        assertThrows(IllegalStateException.class, activation::approval);
        write(VALID, signature(VALID, KeyPairGenerator.getInstance("Ed25519").generateKeyPair()));
        assertThrows(IllegalStateException.class, activation::approval);
        Files.writeString(bundle, "{\"manifest\":\"YQ==\"}");
        assertThrows(IllegalStateException.class, activation::approval);
    }

    /**
     * Propósito: rechazar documentos sobredimensionados o con cola después del JSON.
     * Detalle: firma manifiestos con relleno o JSON extra y escribe paquetes con cola o tamaño excesivo.
     * Observación: un manifiesto válido deja de aceptarse si el archivo del paquete crece después.
     */
    @Test
    void rejectsOversizedAndTrailingDocuments() throws Exception {
        sign(VALID + " ".repeat(16_384));
        assertThrows(IllegalStateException.class, activation::approval);
        sign(VALID + "{}");
        assertThrows(IllegalStateException.class, activation::approval);
        sign(VALID);
        Files.writeString(bundle, Files.readString(bundle) + "{}");
        assertThrows(IllegalStateException.class, activation::approval);
        Files.writeString(bundle, " ".repeat(24_577));
        assertThrows(IllegalStateException.class, activation::approval);
    }

    /**
     * Propósito: firmar un manifiesto con la clave de confianza y escribir el paquete.
     * Detalle: calcula la firma Ed25519 y delega la escritura del archivo temporal.
     * Observación: no verifica el manifiesto; solo lo deja listo para el lector.
     */
    private void sign(String manifest) throws Exception {
        write(manifest, signature(manifest, trusted));
    }

    /**
     * Propósito: escribir el paquete de activación con manifiesto y firma en Base64.
     * Detalle: serializa ambos campos al archivo temporal del caso.
     * Observación: no comprueba tamaño ni firma; eso lo hace el lector bajo prueba.
     */
    private void write(String manifest, byte[] signature) throws Exception {
        var encoder = Base64.getEncoder();
        Files.write(bundle, new ObjectMapper().writeValueAsBytes(Map.of(
                "manifest", encoder.encodeToString(manifest.getBytes(StandardCharsets.UTF_8)),
                "signature", encoder.encodeToString(signature))));
    }

    /**
     * Propósito: producir la firma Ed25519 de un manifiesto de prueba.
     * Detalle: inicializa el firmante con la clave privada y firma los bytes UTF-8.
     * Observación: no escribe el archivo ni valida el contenido.
     */
    private static byte[] signature(String manifest, KeyPair key) throws Exception {
        var signer = Signature.getInstance("Ed25519");
        signer.initSign(key.getPrivate());
        signer.update(manifest.getBytes(StandardCharsets.UTF_8));
        return signer.sign();
    }
}
