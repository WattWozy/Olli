package dev.olli.bootstrap;

import dev.olli.adapter.FileSourceText;
import dev.olli.adapter.ProjectSources;
import dev.olli.adapter.coverage.JacocoTestGroupRunner;
import dev.olli.adapter.coverage.JsonCoverageStore;
import dev.olli.adapter.mutation.JsonMutationStore;
import dev.olli.adapter.mutation.PitMutationRunner;
import dev.olli.adapter.ollama.OllamaModelProvider;
import dev.olli.adapter.gherkin.GherkinSpecSource;
import dev.olli.adapter.javasource.JavaDeclaredLinkSource;
import dev.olli.adapter.yaml.YamlGlossarySource;
import dev.olli.application.CheckProject;
import dev.olli.application.CoverProject;
import dev.olli.application.MutateProject;
import dev.olli.application.RedFirst;
import dev.olli.application.ModelRouter;
import dev.olli.application.TraceBrowser;
import dev.olli.application.port.in.BrowseTrace;
import dev.olli.application.port.out.CoverageStore;
import dev.olli.application.port.out.DeclaredLinkSource;
import dev.olli.application.port.out.GlossarySource;
import dev.olli.application.port.out.ModelProvider;
import dev.olli.application.port.out.MutationStore;
import dev.olli.application.port.out.SpecSource;
import dev.olli.application.port.out.StepLinks;
import dev.olli.application.port.out.TestGroupRunner;
import dev.olli.domain.mutation.EquivalentMutant;
import dev.olli.domain.mutation.MutationGate;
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
                              CoverageStore coverage, MutationStore mutations, MutationGate mutationGate) {
        return new CheckProject(glossaries, specs, links, coverage, mutations, mutationGate);
    }

    @Bean
    ProjectSources projectSources(ProjectDirectory project, OlliProperties properties) {
        List<Path> roots = new ArrayList<>(project.roots("code-roots", properties.codeRoots()));
        roots.addAll(project.roots("test-roots", properties.testRoots()));
        return new ProjectSources(project.path(), roots);
    }

    @Bean
    CoverageStore coverageStore(ProjectSources sources) {
        return new JsonCoverageStore(sources);
    }

    @Bean
    MutationStore mutationStore(ProjectSources sources) {
        return new JsonMutationStore(sources);
    }

    @Bean
    MutationGate mutationGate(OlliProperties properties) {
        var mutation = properties.mutation();
        return new MutationGate(mutation.sharedMinimumScore(), mutation.equivalentMutants().stream().map(entry ->
                new EquivalentMutant(entry.className(), entry.code(), entry.change(), entry.reason())).toList());
    }

    /** Lazy, because only the mutate command needs its configuration. */
    @Bean
    @Lazy
    MutateProject mutateProject(ProjectDirectory project, OlliProperties properties, MutationStore store,
                                MutationGate gate) {
        List<String> command = properties.mutation().command();
        if (command.isEmpty()) {
            throw new ConfigurationProblem("mutation.command is not set");
        }
        return new MutateProject(new PitMutationRunner(project.path(), command,
                project.roots("code-roots", properties.codeRoots())), store, gate);
    }

    @Bean
    @Lazy
    CoverProject coverProject(TestGroupRunner runner, CoverageStore store) {
        return new CoverProject(runner, store);
    }

    @Bean
    @Lazy
    RedFirst redFirst(TestGroupRunner runner) {
        return new RedFirst(runner);
    }

    /** Lazy, because only commands that run tests need its configuration. */
    @Bean
    @Lazy
    TestGroupRunner testGroupRunner(ProjectDirectory project, OlliProperties properties) {
        var coverage = properties.coverage();
        if (coverage.command().isEmpty()) {
            throw new ConfigurationProblem("coverage.command is not set");
        }
        // The command may create the class directories, so they are not checked here.
        List<Path> classes = coverage.classes().stream().map(project.path()::resolve).toList();
        List<Path> testClasses = coverage.testClasses().stream().map(project.path()::resolve).toList();
        return new JacocoTestGroupRunner(project.path(), coverage.command(), classes, testClasses,
                project.roots("code-roots", properties.codeRoots()));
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

    /** Configured providers, plus every {@link ModelProvider} bean, are available by name (ADR 0017). */
    @Bean
    ModelRouter modelRouter(ObjectProvider<ModelProvider> providers, OlliProperties properties) {
        List<ModelProvider> all = new ArrayList<>(providers.orderedStream().toList());
        properties.ai().providers().forEach((name, provider) -> all.add(switch (provider.type()) {
            case OLLAMA -> new OllamaModelProvider(name, provider.url(), provider.timeout());
        }));
        return new ModelRouter(all, properties.ai().roles());
    }
}
