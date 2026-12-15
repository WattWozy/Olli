package dev.olli.bootstrap;

import dev.olli.application.ModelRole;
import dev.olli.application.ModelRoute;
import java.util.List;
import java.util.Map;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/** The contents of a managed project's {@code olli.yaml}. Unknown keys are rejected, so typos surface. */
@ConfigurationProperties(prefix = "olli", ignoreUnknownFields = false)
record OlliProperties(List<String> specRoots, List<String> testRoots, List<String> codeRoots, @DefaultValue Ai ai) {

    /** Role to model routing (ORC-01). */
    record Ai(@DefaultValue Map<ModelRole, ModelRoute> roles) {
    }
}
