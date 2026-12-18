package cl.unijud.poc.architecture;

import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.lang.ArchRule;

import static com.tngtech.archunit.library.dependencies.SlicesRuleDefinition.slices;

@AnalyzeClasses(packages = "cl.unijud.poc", importOptions = ImportOption.DoNotIncludeTests.class)
class ModuleBoundariesTest {
    @ArchTest
    static final ArchRule sharedModulesHaveNoCycles = slices()
            .matching("cl.unijud.poc.shareds.(*)..")
            .should().beFreeOfCycles();

    @ArchTest
    static final ArchRule featuresDoNotDependOnEachOther = slices()
            .matching("cl.unijud.poc.features.(*)..")
            .should().notDependOnEachOther();
}
