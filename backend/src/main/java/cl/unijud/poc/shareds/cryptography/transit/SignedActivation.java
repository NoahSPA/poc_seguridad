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
        /**
         * Propósito: impedir que una identidad esperada mal formada llegue a la verificación de la aprobación.
         * Detalle: valida cada identificador con el patrón acotado y exige un digest SHA-256 hexadecimal de 64 caracteres.
         * Observación: cualquier valor nulo o fuera de formato cierra la construcción con el mismo error genérico.
         */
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

    /**
     * Propósito: cargar el bundle firmado usando el reloj UTC del proceso para evaluar vigencia.
     * Detalle: delega en el constructor con reloj inyectable y deja la clave pública y las expectativas ya validadas.
     * Observación: no verifica todavía el manifiesto; esa comprobación ocurre al pedir la aprobación.
     */
    public SignedActivation(Path bundle, Path publicKeyDer, Expected expected, Supplier<String> observedCluster)
            throws IOException, GeneralSecurityException {
        this(bundle, publicKeyDer, expected, observedCluster, Clock.systemUTC());
    }

    /**
     * Propósito: construir el verificador con un reloj controlable para pruebas de expiración.
     * Detalle: lee la clave pública Ed25519 con límite de 128 bytes y conserva bundle, expectativas, clúster observado y reloj.
     * Observación: una clave ausente, demasiado grande o mal formada impide crear el verificador.
     */
    SignedActivation(Path bundle, Path publicKeyDer, Expected expected, Supplier<String> observedCluster, Clock clock)
            throws IOException, GeneralSecurityException {
        this.bundle = bundle;
        this.signer = KeyFactory.getInstance("Ed25519")
                .generatePublic(new X509EncodedKeySpec(readBounded(publicKeyDer, 128)));
        this.expected = expected;
        this.observedCluster = observedCluster;
        this.clock = clock;
    }

    /**
     * Propósito: validar localmente los bytes exactos de la aprobación firmada y devolver su digest operativo.
     * Detalle: lee el bundle acotado, verifica Ed25519, exige campos y valores esperados, copias, custodios y ventana temporal, y calcula el digest del manifiesto.
     * Observación: cualquier fallo criptográfico, de formato o de vigencia se traduce al mismo error genérico; el fence de Oracle sigue siendo obligatorio para operar.
     */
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

    /**
     * Propósito: revalidar la aprobación y confirmar que el clúster remoto sigue siendo el esperado.
     * Detalle: obtiene la aprobación local, compara el identificador de clúster observado y exige que la expiración siga en el futuro.
     * Observación: un clúster distinto o una aprobación vencida cierra la operación con el mismo error genérico.
     */
    public Approval observedApproval() {
        Approval approval = approval();
        if (!expected.clusterId().equals(observedCluster.get()) || !approval.expiresAt().isAfter(clock.instant())) {
            throw invalid();
        }
        return approval;
    }

    /**
     * Propósito: exponer la versión de KEK aprobada y observada para consumidores que solo necesitan un entero.
     * Detalle: revalida la aprobación contra el clúster y devuelve únicamente la versión de clave.
     * Observación: no entrega digest, secuencia ni expiración; un fallo de activación se propaga cerrado.
     */
    @Override
    public int getAsInt() {
        return observedApproval().version();
    }

    /**
     * Propósito: exigir copias de respaldo suficientes, únicas y con dominios y evidencias diferenciados.
     * Detalle: acepta entre 2 y 8 copias, valida identificadores y rechaza duplicados de copia, dominio o evidencia.
     * Observación: un arreglo ausente, corto, largo o repetido invalida toda la aprobación.
     */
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

    /**
     * Propósito: exigir un conjunto acotado de custodios únicos para la aprobación.
     * Detalle: acepta entre 3 y 5 cadenas, valida cada identificador y rechaza duplicados.
     * Observación: un custodio repetido o mal formado invalida la aprobación completa.
     */
    private static void validateCustodians(JsonNode custodians) {
        if (!custodians.isArray() || custodians.size() < 3 || custodians.size() > 5) throw invalid();
        var ids = new HashSet<String>();
        for (JsonNode custodian : custodians) {
            if (!custodian.isString() || !ids.add(requireId(custodian.asString()))) throw invalid();
        }
    }

    /**
     * Propósito: leer un archivo de activación sin aceptar contenidos por encima del límite.
     * Detalle: abre el archivo, lee como máximo un byte más que el tope y rechaza si se supera.
     * Observación: no interpreta el contenido; el exceso de tamaño se trata como activación inválida.
     */
    private static byte[] readBounded(Path file, int maximum) throws IOException {
        try (var input = Files.newInputStream(file)) {
            byte[] bytes = input.readNBytes(maximum + 1);
            if (bytes.length > maximum) throw invalid();
            return bytes;
        }
    }

    /**
     * Propósito: exigir un objeto JSON con exactamente los campos esperados.
     * Detalle: rechaza nulos, no objetos, tamaño distinto y cualquier nombre ausente.
     * Observación: campos extra o faltantes cierran la validación sin listar cuáles fallaron.
     */
    private static void requireFields(JsonNode node, String... names) {
        if (node == null || !node.isObject() || node.size() != names.length) throw invalid();
        for (String name : names) {
            if (!node.has(name)) throw invalid();
        }
    }

    /**
     * Propósito: extraer un campo de texto obligatorio del manifiesto o del bundle.
     * Detalle: exige que el nodo exista y sea cadena, y devuelve su valor.
     * Observación: un tipo distinto o un campo ausente se trata como activación inválida.
     */
    private static String string(JsonNode node, String name) {
        JsonNode value = node.get(name);
        if (value == null || !value.isString()) throw invalid();
        return value.asString();
    }

    /**
     * Propósito: extraer un entero positivo obligatorio del manifiesto.
     * Detalle: exige un número integral convertible a long y mayor o igual que 1.
     * Observación: cero, negativos o tipos no enteros invalidan la aprobación.
     */
    private static long positiveInteger(JsonNode node, String name) {
        JsonNode value = node.get(name);
        if (value == null || !value.isIntegralNumber() || !value.canConvertToLong() || value.asLong() < 1) {
            throw invalid();
        }
        return value.asLong();
    }

    /**
     * Propósito: interpretar una marca temporal del manifiesto con precisión acotada.
     * Detalle: parsea el texto como Instant y exige que los nanosegundos sean múltiplos de mil.
     * Observación: un formato inválido o una precisión más fina cierra la validación.
     */
    private static Instant instant(JsonNode node, String name) {
        Instant value = Instant.parse(string(node, name));
        if (value.getNano() % 1_000 != 0) throw invalid();
        return value;
    }

    /**
     * Propósito: impedir identificadores ambiguos o desbordados en la aprobación.
     * Detalle: acepta solo el patrón acotado de letras, dígitos y separadores permitidos.
     * Observación: un valor nulo o fuera de formato se convierte en el error genérico de activación.
     */
    private static String requireId(String id) {
        if (id == null || !ID.matcher(id).matches()) throw invalid();
        return id;
    }

    /**
     * Propósito: crear el error uniforme cuando la aprobación no puede verificarse.
     * Detalle: devuelve un estado ilegal con un mensaje genérico de activación de KEK sin verificar.
     * Observación: no incluye ruta, firma, digest ni el motivo concreto del rechazo.
     */
    private static IllegalStateException invalid() {
        return new IllegalStateException("Activación de KEK sin verificar.");
    }
}
