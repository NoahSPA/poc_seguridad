package cl.unijud.poc.architecture;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import com.tngtech.archunit.base.DescribedPredicate;
import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;
import org.junit.jupiter.api.Test;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static com.tngtech.archunit.library.dependencies.SlicesRuleDefinition.slices;
import static org.assertj.core.api.Assertions.assertThat;

@AnalyzeClasses(packages = "cl.unijud.poc", importOptions = ImportOption.DoNotIncludeTests.class)
class ModuleBoundariesTest {
    private static final DescribedPredicate<JavaClass> CRYPTO_EXCEPT_RELEASE = new DescribedPredicate<>(
            "clases de cifrado distintas de la entrega") {
        @Override
        public boolean test(JavaClass input) {
            return input.getPackageName().startsWith("cl.unijud.poc.shareds.cryptography") && !belongsToRelease(input);
        }

        private boolean belongsToRelease(JavaClass input) {
            JavaClass current = input;
            while (current != null) {
                if ("ReservedDocumentVerification".equals(current.getSimpleName())) {
                    return true;
                }
                current = current.getEnclosingClass().orElse(null);
            }
            return false;
        }
    };

    @ArchTest
    static final ArchRule sharedModulesHaveNoCycles = slices()
            .matching("cl.unijud.poc.shareds.(*)..")
            .should().beFreeOfCycles()
            .because("identidad, autorización, cifrado, auditoría y soporte no se llaman en círculo");

    @ArchTest
    static final ArchRule featuresDoNotDependOnEachOther = slices()
            .matching("cl.unijud.poc.features.(*)..")
            .should().notDependOnEachOther()
            .because("un corte vertical no importa el controlador ni el caso de uso de otro");

    @ArchTest
    static final ArchRule sharedModulesDoNotDependOnFeatures = noClasses()
            .that().resideInAPackage("cl.unijud.poc.shareds..")
            .should().dependOnClassesThat().resideInAPackage("cl.unijud.poc.features..")
            .because("la política, el sobre y la bitácora no conocen el adaptador HTTP");

    @ArchTest
    static final ArchRule supportDoesNotDependOnOtherModules = noClasses()
            .that().resideInAPackage("cl.unijud.poc.shareds.support..")
            .should().dependOnClassesThat().resideInAnyPackage(
                    "cl.unijud.poc.shareds.security..",
                    "cl.unijud.poc.features..",
                    "cl.unijud.poc.shareds.authorization..",
                    "cl.unijud.poc.shareds.cryptography..",
                    "cl.unijud.poc.shareds.audit..")
            .because("el soporte de motor de base no decide acceso ni abre sobres");

    @ArchTest
    static final ArchRule auditDoesNotDecideOrDecrypt = noClasses()
            .that().resideInAPackage("cl.unijud.poc.shareds.audit..")
            .should().dependOnClassesThat().resideInAnyPackage(
                    "cl.unijud.poc.shareds.security..",
                    "cl.unijud.poc.features..",
                    "cl.unijud.poc.shareds.authorization..",
                    "cl.unijud.poc.shareds.cryptography..")
            .because("la bitácora no autoriza, no descifra y no arma la respuesta HTTP de las causas");

    @ArchTest
    static final ArchRule authorizationDoesNotDecryptOrServeHttp = noClasses()
            .that().resideInAPackage("cl.unijud.poc.shareds.authorization..")
            .should().dependOnClassesThat().resideInAnyPackage(
                    "cl.unijud.poc.shareds.cryptography..",
                    "cl.unijud.poc.features..",
                    "cl.unijud.poc.shareds.security..")
            .because("el PDP no abre el sobre ni depende de los adaptadores HTTP");

    @ArchTest
    static final ArchRule identityDoesNotCallPolicyOrCrypto = noClasses()
            .that().resideInAPackage("cl.unijud.poc.shareds.security..")
            .should().dependOnClassesThat().resideInAnyPackage(
                    "cl.unijud.poc.shareds.authorization..",
                    "cl.unijud.poc.shareds.cryptography..",
                    "cl.unijud.poc.features..")
            .because("el PEP de sesión no evalúa la causa ni descifra documentos");

    @ArchTest
    static final ArchRule applicationRootDoesNotOrchestrateCases = noClasses()
            .that().resideInAPackage("cl.unijud.poc")
            .should().dependOnClassesThat().resideInAnyPackage(
                    "cl.unijud.poc.shareds.security..",
                    "cl.unijud.poc.features..",
                    "cl.unijud.poc.shareds.authorization..",
                    "cl.unijud.poc.shareds.cryptography..")
            .because("el arranque solo puede preparar la bitácora");

    @ArchTest
    static final ArchRule envelopePrimitivesDoNotAuthorize = noClasses()
            .that(CRYPTO_EXCEPT_RELEASE)
            .should().dependOnClassesThat().resideInAnyPackage(
                    "cl.unijud.poc.shareds.authorization..",
                    "cl.unijud.poc.shareds.audit..",
                    "cl.unijud.poc.features..",
                    "cl.unijud.poc.shareds.security..")
            .because("el sobre y el almacén de ciphertext no consultan la política ni escriben la bitácora");

    @ArchTest
    static final ArchRule releaseIsTheOnlyCryptoFlowThatAuthorizes = classes()
            .that().haveFullyQualifiedName("cl.unijud.poc.shareds.cryptography.ReservedDocumentVerification")
            .should().dependOnClassesThat().resideInAPackage("cl.unijud.poc.shareds.authorization..")
            .andShould().dependOnClassesThat().resideInAPackage("cl.unijud.poc.shareds.audit..")
            .andShould().onlyDependOnClassesThat().resideOutsideOfPackages(
                    "cl.unijud.poc.features..",
                    "cl.unijud.poc.shareds.security..")
            .because("la entrega autoriza y confirma auditoría antes de conservar el texto claro, sin pasar por los controladores");

    @ArchTest
    static final ArchRule envelopeTypesStayInsideCryptography = classes()
            .that().haveNameMatching("cl\\.unijud\\.poc\\.shareds\\.cryptography\\.(EnvelopeCrypto|KeyProvider|EnvironmentKeyProvider|ReservedDocumentStore)")
            .should().bePackagePrivate()
            .because("el sobre, la KEK y el almacén de ciphertext no son API de otros módulos");

    @ArchTest
    static final ArchRule cipherStaysInsideCryptography = noClasses()
            .that().resideOutsideOfPackage("cl.unijud.poc.shareds.cryptography..")
            .should().dependOnClassesThat().haveFullyQualifiedName("javax.crypto.Cipher")
            .orShould().dependOnClassesThat().haveFullyQualifiedName("javax.crypto.KeyGenerator")
            .because("AES-GCM y la generación de DEK pertenecen al módulo de cifrado");

    @ArchTest
    static final ArchRule controllersDoNotTouchTheEnvelopeOrAuditStorage = noClasses()
            .that().areAnnotatedWith("org.springframework.web.bind.annotation.RestController")
            .should().dependOnClassesThat().haveNameMatching(
                    "cl\\.unijud\\.poc\\.shareds\\.cryptography\\.(EnvelopeCrypto|KeyProvider|EnvironmentKeyProvider|ReservedDocumentStore)|cl\\.unijud\\.poc\\.shareds\\.audit\\.AuditStorage")
            .because("los adaptadores HTTP no descifran ni escriben la bitácora por el almacén");

    @ArchTest
    static final ArchRule onlyGrantsAndAuditShareTheAuditStore = noClasses()
            .that().resideOutsideOfPackages("cl.unijud.poc.shareds.audit..", "cl.unijud.poc.shareds.authorization..")
            .should().dependOnClassesThat().haveFullyQualifiedName("cl.unijud.poc.shareds.audit.AuditStorage")
            .because("el alta de un grant comparte transacción con su evento; el resto usa la bitácora por su servicio");

    @ArchTest
    static void theSixModulesArePresent(JavaClasses classes) {
        for (String module : List.of(
                "shareds.security", "shareds.authorization", "shareds.cryptography", "shareds.audit",
                "shareds.support", "shareds.causa", "features.sesion", "features.perfil", "features.causa",
                "features.documento", "features.delegacion", "features.auditoria")) {
            boolean present = false;
            for (JavaClass type : classes) {
                String packageName = type.getPackageName();
                if (packageName.equals("cl.unijud.poc." + module) || packageName.startsWith("cl.unijud.poc." + module + ".")) {
                    present = true;
                    break;
                }
            }
            assertThat(present).as(module).isTrue();
        }
    }

    @Test
    void reservedDocumentTableIsNamedOnlyInsideCryptography() throws IOException {
        Path candidate = Path.of("src/main/java");
        Path sources = Files.isDirectory(candidate) ? candidate : Path.of("backend/src/main/java");
        List<String> offenders = new ArrayList<>();
        try (var paths = Files.walk(sources)) {
            paths.filter(path -> path.toString().endsWith(".java")).forEach(path -> {
                String relative = sources.relativize(path).toString().replace('\\', '/');
                if (relative.startsWith("cl/unijud/poc/shareds/cryptography/")) {
                    return;
                }
                try {
                    if (Files.readString(path).contains("documento_reservado")) {
                        offenders.add(relative);
                    }
                } catch (IOException failure) {
                    throw new IllegalStateException(failure);
                }
            });
        }
        assertThat(offenders).isEmpty();
    }
}
