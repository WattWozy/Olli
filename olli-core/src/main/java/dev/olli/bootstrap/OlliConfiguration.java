package dev.olli.bootstrap;

import dev.olli.adapter.FileSourceText;
import dev.olli.adapter.coverage.JacocoTestGroupRunner;
import dev.olli.adapter.coverage.JsonCoverageStore;
import dev.olli.adapter.gherkin.GherkinSpecSource;
import dev.olli.adapter.javasource.JavaDeclaredLinkSource;
import dev.olli.adapter.yaml.YamlGlossarySource;
import dev.olli.application.CheckProject;
import dev.olli.application.CoverProject;
import dev.olli.application.ModelRouter;
import dev.olli.application.TraceBrowser;
import dev.olli.application.port.in.BrowseTrace;
import dev.olli.application.port.out.CoverageStore;
import dev.olli.application.port.out.DeclaredLinkSource;
import dev.olli.application.port.out.GlossarySource;
import dev.olli.application.port.out.ModelProvider;
import dev.olli.application.port.out.SpecSource;
import dev.olli.application.port.out.StepLinks;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Lazy;

/** Wires ports to adapters. */
@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(OlliProperties.class)
public class OlliConfiguration {

    @Bean
    GlossarySource glossarySource(ProjectDirectory project, OlliProperties properties) {
        return new YamlGlossarySource(project.roots("spec-roots", properties.specRoots()));
    }

    @Bean
    SpecSource specSource(ProjectDirectory project, OlliProperties properties) {
        return new GherkinSpecSource(project.roots("spec-roots", properties.specRoots()));
    }

    @Bean
    DeclaredLinkSource declaredLinkSource(ProjectDirectory project, OlliProperties properties) {
        return new JavaDeclaredLinkSource(project.roots("test-roots", properties.testRoots()),
                project.roots("code-roots", properties.codeRoots()));
    }

    @Bean
    CheckProject checkProject(GlossarySource glossaries, SpecSource specs, DeclaredLinkSource links,
                              CoverageStore coverage) {
        return new CheckProject(glossaries, specs, links, coverage);
    }

    @Bean
    CoverageStore coverageStore(ProjectDirectory project, OlliProperties properties) {
        List<Path> roots = new ArrayList<>(project.roots("code-roots", properties.codeRoots()));
        roots.addAll(project.roots("test-roots", properties.testRoots()));
        return new JsonCoverageStore(project.path(), roots);
    }

    /** Lazy, because only the cover command needs its configuration. */
    @Bean
    @Lazy
    CoverProject coverProject(ProjectDirectory project, OlliProperties properties, CoverageStore store) {
        var coverage = properties.coverage();
        if (coverage.command().isEmpty()) {
            throw new ConfigurationProblem("coverage.command is not set");
        }
        // The command may create the class directories, so they are not checked here.
        List<Path> classes = coverage.classes().stream().map(project.path()::resolve).toList();
        List<Path> testClasses = coverage.testClasses().stream().map(project.path()::resolve).toList();
        return new CoverProject(new JacocoTestGroupRunner(project.path(), coverage.command(), classes, testClasses,
                project.roots("code-roots", properties.codeRoots())), store);
    }

    /** Lazy, because it reads the project at once and commands like check do not need it. */
    @Bean
    @Lazy
    BrowseTrace browseTrace(CheckProject checkProject, StepLinks stepLinks) {
        return new TraceBrowser(checkProject, new FileSourceText(), stepLinks);
    }

    /** Replaced in v1 by the coverage mapping (ADR 0031). */
    @Bean
    StepLinks stepLinks() {
        return (specId, step) -> List.of();
    }

    /** Every {@link ModelProvider} bean becomes available by name; v0 registers none (ADR 0017). */
    @Bean
    ModelRouter modelRouter(ObjectProvider<ModelProvider> providers, OlliProperties properties) {
        return new ModelRouter(providers.orderedStream().toList(), properties.ai().roles());
    }
}
