package dev.olli.application.port.out;

import java.util.Optional;

/**
 * The only way to reach an AI model, local or remote (ADR 0017).
 * Adapters are added when a phase needs them.
 */
public interface ModelProvider {

    /** The name that configuration uses to pick this provider. */
    String name();

    /** @throws ModelException if the model cannot be used or its answer is incomplete */
    Response generate(Request request);

    /** Why this model cannot be used right now, such as a version other than the pinned one (ORC-02). */
    Optional<String> problemWith(String model);

    record Request(String model, String prompt) {
    }

    /** @param model the exact model version that answered, for provenance (REL-04) */
    record Response(String text, String model) {
    }
}
