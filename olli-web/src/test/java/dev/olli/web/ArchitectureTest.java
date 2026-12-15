package dev.olli.web;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import org.junit.jupiter.api.Test;

/**
 * The web UI is an inbound adapter: it renders what the inbound port returns. Without access to the domain
 * or the application's internals, business logic has nothing to work with here (ADR 0028).
 */
class ArchitectureTest {

    private static final JavaClasses CLASSES = new ClassFileImporter()
            .withImportOption(new ImportOption.DoNotIncludeTests())
            .importPackages("dev.olli");

    @Test
    void webSeesOnlyTheInboundPort() {
        classes().that().resideInAPackage("dev.olli.web..").and().resideOutsideOfPackage("dev.olli.web.bootstrap..")
                .should().onlyDependOnClassesThat().resideInAnyPackage("dev.olli.web", "dev.olli.application.port.in..",
                        "java..", "jakarta.servlet..", "org.springframework..")
                .check(CLASSES);
    }

    @Test
    void webBootstrapUsesCoreOnlyToStartIt() {
        noClasses().that().resideInAPackage("dev.olli.web.bootstrap..")
                .should().dependOnClassesThat().resideInAnyPackage("dev.olli.domain..", "dev.olli.application..")
                .check(CLASSES);
    }

    @Test
    void coreDoesNotKnowTheWeb() {
        noClasses().that().resideOutsideOfPackage("dev.olli.web..")
                .should().dependOnClassesThat().resideInAPackage("dev.olli.web..")
                .check(CLASSES);
    }
}
