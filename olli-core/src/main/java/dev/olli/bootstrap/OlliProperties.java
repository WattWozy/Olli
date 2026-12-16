package dev.olli.bootstrap;

import dev.olli.application.ModelRole;
import dev.olli.application.ModelRoute;
import java.util.List;
import java.util.Map;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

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
     * @param minimumScore percentage of faults each test group has to notice
     */
    record Mutation(@DefaultValue List<String> command, @DefaultValue("80") int minimumScore) {
    }

    /** Role to model routing (ORC-01). */
    record Ai(@DefaultValue Map<ModelRole, ModelRoute> roles) {
    }
}
