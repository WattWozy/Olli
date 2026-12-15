package dev.olli;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static com.tngtech.archunit.library.dependencies.SlicesRuleDefinition.slices;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import org.junit.jupiter.api.Test;

/** Olli's own layer rules. ArchUnit stands in for ARX (ADR 0009). */
class ArchitectureTest {

    private static final JavaClasses CLASSES = new ClassFileImporter()
            .withImportOption(new ImportOption.DoNotIncludeTests())
            .importPackages("dev.olli");

    @Test
    void domainDependsOnNothingButTheJdk() {
        classes().that().resideInAPackage("dev.olli.domain..")
                .should().onlyDependOnClassesThat().resideInAnyPackage("dev.olli.domain..", "java..")
                .check(CLASSES);
    }

    @Test
    void applicationDependsOnlyOnTheDomain() {
        classes().that().resideInAPackage("dev.olli.application..")
                .should().onlyDependOnClassesThat()
                .resideInAnyPackage("dev.olli.application..", "dev.olli.domain..", "java..")
                .check(CLASSES);
    }

    @Test
    void adaptersDoNotDependOnEachOther() {
        slices().matching("dev.olli.adapter.(*)..").should().notDependOnEachOther().check(CLASSES);
    }

    @Test
    void nothingButTheBootstrapDependsOnIt() {
        noClasses().that().resideInAnyPackage("dev.olli.domain..", "dev.olli.application..", "dev.olli.adapter..")
                .should().dependOnClassesThat().resideInAPackage("dev.olli.bootstrap..")
                .check(CLASSES);
    }
}
