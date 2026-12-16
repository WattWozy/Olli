package dev.olli.bootstrap;

import dev.olli.application.ModelRole;
import dev.olli.application.ModelRoute;
import java.net.URI;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.boot.context.properties.bind.Name;

/** The contents of a managed project's {@code olli.yaml}. Unknown keys are rejected, so typos surface. */
@ConfigurationProperties(prefix = "olli", ignoreUnknownFields = false)
record OlliProperties(List<String> specRoots, List<String> testRoots, List<String> codeRoots, @DefaultValue Ai ai,
                      @DefaultValue Coverage coverage, @DefaultValue Mutation mutation) {

    /**
     * How to measure one test group (ADR 0032).
     *
     * @param command program and arguments, with {@code {group}} and {@code {exec}} as placeholders
     * @param classes directories with the compiled code
     * @param testClasses directories with the compiled tests; their fakes show which interfaces are touched
     */
    record Coverage(@DefaultValue List<String> command, @DefaultValue("target/classes") List<String> classes,
                    @DefaultValue("target/test-classes") List<String> testClasses) {
    }

    /**
     * How to judge one test group (ADR 0037).
     *
     * @param command      program and arguments, with {@code {group}} and {@code {report}} as placeholders
     * @param sharedMinimumScore percentage of faults to notice on lines that several specs' tests run
     * @param equivalentMutants  faults that no test can notice
     */
    record Mutation(@DefaultValue List<String> command, @DefaultValue("80") int sharedMinimumScore,
                    @DefaultValue List<Equivalent> equivalentMutants) {
    }

    /** See {@link dev.olli.domain.mutation.EquivalentMutant}. */
    record Equivalent(@Name("class") String className, String code, String change, String reason) {
    }

    /** Role to model routing (ORC-01). @param providers by the name that roles refer to */
    record Ai(@DefaultValue Map<String, Provider> providers, @DefaultValue Map<ModelRole, ModelRoute> roles) {
    }

    /** @param timeout for one whole answer */
    record Provider(ProviderType type, @DefaultValue("http://localhost:11434") URI url,
                    @DefaultValue("10m") Duration timeout) {

        Provider {
            if (type == null) {
                throw new IllegalArgumentException("every entry of ai.providers needs a type");
            }
        }
    }

    enum ProviderType { OLLAMA }
}
