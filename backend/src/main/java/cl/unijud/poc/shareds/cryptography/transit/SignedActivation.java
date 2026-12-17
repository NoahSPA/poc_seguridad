package cl.unijud.poc.shareds.cryptography.transit;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.GeneralSecurityException;
import java.security.KeyFactory;
import java.security.MessageDigest;
import java.security.PublicKey;
import java.security.Signature;
import java.security.spec.X509EncodedKeySpec;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.function.IntSupplier;
import java.util.function.Supplier;
import java.util.regex.Pattern;
import tools.jackson.core.StreamReadFeature;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** Verifica los bytes exactos de la aprobación. Su vigencia operativa requiere el fence de Oracle. */
/** Valida la aprobación firmada que habilita una versión de KEK y la vincula al clúster observado. */
public final class SignedActivation implements IntSupplier {
    private static final int MAX_MANIFEST_BYTES = 16_384;
    private static final int MAX_BUNDLE_BYTES = 24_576;
    private static final Duration MAX_VALIDITY = Duration.ofDays(30);
    private static final Pattern ID = Pattern.compile("[A-Za-z0-9][A-Za-z0-9._:-]{0,127}");
    private static final Pattern SHA256 = Pattern.compile("[a-f0-9]{64}");
    private static final JsonMapper JSON = JsonMapper.builder()
            .enable(StreamReadFeature.STRICT_DUPLICATE_DETECTION)
            .enable(DeserializationFeature.FAIL_ON_TRAILING_TOKENS)
            .build();

    private final Path bundle;
    private final PublicKey signer;
    private final Expected expected;
    private final Clock clock;
    private final Supplier<String> observedCluster;

    /** Identidad y evidencias que deben coincidir exactamente con el manifiesto firmado. */
    public record Expected(String environment, String managerId, String clusterId, String signerId,
            String sealGeneration, String snapshotId, String snapshotSha256) {
        public Expected {
            requireId(environment);
            requireId(managerId);
            requireId(clusterId);
            requireId(signerId);
            requireId(sealGeneration);
            requireId(snapshotId);
            if (snapshotSha256 == null || !SHA256.matcher(snapshotSha256).matches()) throw invalid();
        }
    }

    /** Resultado mínimo de una aprobación: digest, secuencia, versión y expiración operativa. */
    public record Approval(String digest, long sequence, int version, Instant expiresAt) {}

    /** Carga el bundle firmado y usa el reloj UTC del proceso para evaluar su vigencia. */
    public SignedActivation(Path bundle, Path publicKeyDer, Expected expected, Supplier<String> observedCluster)
            throws IOException, GeneralSecurityException {
        this(bundle, publicKeyDer, expected, observedCluster, Clock.systemUTC());
    }

    /** Constructor inyectable para pruebas deterministas de expiración y validación. */
    SignedActivation(Path bundle, Path publicKeyDer, Expected expected, Supplier<String> observedCluster, Clock clock)
            throws IOException, GeneralSecurityException {
        this.bundle = bundle;
        this.signer = KeyFactory.getInstance("Ed25519")
                .generatePublic(new X509EncodedKeySpec(readBounded(publicKeyDer, 128)));
        this.expected = expected;
        this.observedCluster = observedCluster;
        this.clock = clock;
    }

    /** Validación local. El digest identifica una aprobación exacta para la comparación transaccional. */
    public Approval approval() {
        try {
            JsonNode outer = JSON.readTree(readBounded(bundle, MAX_BUNDLE_BYTES));
            requireFields(outer, "manifest", "signature");
            byte[] manifest = Base64.getDecoder().decode(string(outer, "manifest"));
            byte[] signature = Base64.getDecoder().decode(string(outer, "signature"));
            if (manifest.length == 0 || manifest.length > MAX_MANIFEST_BYTES || signature.length != 64) throw invalid();

            Signature verifier = Signature.getInstance("Ed25519");
            verifier.initVerify(signer);
            verifier.update(manifest);
            if (!verifier.verify(signature)) throw invalid();

            JsonNode data = JSON.readTree(manifest);
            requireFields(data, "manifestVersion", "environment", "managerId", "clusterId", "mount", "keyAlias",
                    "keyVersion", "state", "sealGeneration", "snapshotId", "snapshotSha256", "backupCopies",
                    "oracleBackupId", "oracleScn", "canaryId", "restoreEvidenceId", "restoreResult",
                    "verifiedAt", "issuedAt", "expiresAt", "approvalId", "sequence", "signerId", "custodians");
            if (positiveInteger(data, "manifestVersion") != 2
                    || !expected.environment().equals(string(data, "environment"))
                    || !expected.managerId().equals(string(data, "managerId"))
                    || !expected.clusterId().equals(string(data, "clusterId"))
                    || !expected.signerId().equals(string(data, "signerId"))
                    || !expected.sealGeneration().equals(string(data, "sealGeneration"))
                    || !expected.snapshotId().equals(string(data, "snapshotId"))
                    || !expected.snapshotSha256().equals(string(data, "snapshotSha256"))
                    || !"transit".equals(string(data, "mount"))
                    || !TransitPayload.ALIAS.equals(string(data, "keyAlias"))
                    || !"ACTIVE".equals(string(data, "state"))
                    || !"PASSED".equals(string(data, "restoreResult"))) throw invalid();

            requireId(string(data, "oracleBackupId"));
            positiveInteger(data, "oracleScn");
            requireId(string(data, "canaryId"));
            requireId(string(data, "restoreEvidenceId"));
            requireId(string(data, "approvalId"));
            validateCopies(data.get("backupCopies"));
            validateCustodians(data.get("custodians"));

            Instant now = clock.instant();
            Instant verified = instant(data, "verifiedAt");
            Instant issued = instant(data, "issuedAt");
            Instant expires = instant(data, "expiresAt");
            if (verified.isAfter(issued) || issued.isAfter(now) || !expires.isAfter(now)
                    || Duration.between(verified, expires).compareTo(MAX_VALIDITY) > 0) throw invalid();

            long sequence = positiveInteger(data, "sequence");
            int version = Math.toIntExact(positiveInteger(data, "keyVersion"));
            String digest = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(manifest));
            return new Approval(digest, sequence, version, expires);
        } catch (GeneralSecurityException | IOException | RuntimeException ex) {
            throw invalid();
        }
    }

    /** Revalida la aprobación y además comprueba que el clúster remoto siga siendo el esperado. */
    public Approval observedApproval() {
        Approval approval = approval();
        if (!expected.clusterId().equals(observedCluster.get()) || !approval.expiresAt().isAfter(clock.instant())) {
            throw invalid();
        }
        return approval;
    }

    /** Expone la versión aprobada para integrarse con {@link IntSupplier}. */
    @Override
    public int getAsInt() {
        return observedApproval().version();
    }

    /** Exige copias suficientes, únicas y con dominios y evidencias diferenciados. */
    private static void validateCopies(JsonNode copies) {
        if (!copies.isArray() || copies.size() < 2 || copies.size() > 8) throw invalid();
        var ids = new HashSet<String>();
        var domains = new HashSet<String>();
        var evidence = new HashSet<String>();
        for (JsonNode copy : copies) {
            requireFields(copy, "copyId", "storageDomain", "verificationEvidenceId");
            if (!ids.add(requireId(string(copy, "copyId"))) || !domains.add(requireId(string(copy, "storageDomain")))
                    || !evidence.add(requireId(string(copy, "verificationEvidenceId")))) throw invalid();
        }
    }

    /** Exige un conjunto acotado de custodios únicos para la aprobación. */
    private static void validateCustodians(JsonNode custodians) {
        if (!custodians.isArray() || custodians.size() < 3 || custodians.size() > 5) throw invalid();
        var ids = new HashSet<String>();
        for (JsonNode custodian : custodians) {
            if (!custodian.isString() || !ids.add(requireId(custodian.asString()))) throw invalid();
        }
    }

    private static byte[] readBounded(Path file, int maximum) throws IOException {
        try (var input = Files.newInputStream(file)) {
            byte[] bytes = input.readNBytes(maximum + 1);
            if (bytes.length > maximum) throw invalid();
            return bytes;
        }
    }

    private static void requireFields(JsonNode node, String... names) {
        if (node == null || !node.isObject() || node.size() != names.length) throw invalid();
        for (String name : names) {
            if (!node.has(name)) throw invalid();
        }
    }

    private static String string(JsonNode node, String name) {
        JsonNode value = node.get(name);
        if (value == null || !value.isString()) throw invalid();
        return value.asString();
    }

    private static long positiveInteger(JsonNode node, String name) {
        JsonNode value = node.get(name);
        if (value == null || !value.isIntegralNumber() || !value.canConvertToLong() || value.asLong() < 1) {
            throw invalid();
        }
        return value.asLong();
    }

    private static Instant instant(JsonNode node, String name) {
        Instant value = Instant.parse(string(node, name));
        if (value.getNano() % 1_000 != 0) throw invalid();
        return value;
    }

    private static String requireId(String id) {
        if (id == null || !ID.matcher(id).matches()) throw invalid();
        return id;
    }

    private static IllegalStateException invalid() {
        return new IllegalStateException("Activación de KEK sin verificar.");
    }
}
