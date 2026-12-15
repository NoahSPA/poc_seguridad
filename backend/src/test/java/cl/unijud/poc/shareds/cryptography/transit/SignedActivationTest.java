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

    @Test
    void acceptsOracleMicrosecondPrecision() throws Exception {
        String expiry = "2026-12-14T12:00:00.123456Z";
        sign(VALID.replace("2026-12-14T12:00:00Z", expiry));
        assertEquals(Instant.parse(expiry), activation.approval().expiresAt());
    }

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

    private void sign(String manifest) throws Exception {
        write(manifest, signature(manifest, trusted));
    }

    private void write(String manifest, byte[] signature) throws Exception {
        var encoder = Base64.getEncoder();
        Files.write(bundle, new ObjectMapper().writeValueAsBytes(Map.of(
                "manifest", encoder.encodeToString(manifest.getBytes(StandardCharsets.UTF_8)),
                "signature", encoder.encodeToString(signature))));
    }

    private static byte[] signature(String manifest, KeyPair key) throws Exception {
        var signer = Signature.getInstance("Ed25519");
        signer.initSign(key.getPrivate());
        signer.update(manifest.getBytes(StandardCharsets.UTF_8));
        return signer.sign();
    }
}
