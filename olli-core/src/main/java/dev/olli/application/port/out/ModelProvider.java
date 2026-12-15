package dev.olli.application.port.out;

/**
 * The only way to reach an AI model, local or remote (ADR 0017).
 * Adapters are added when a phase needs them; v0 has none.
 */
public interface ModelProvider {

    /** The name that configuration uses to pick this provider. */
    String name();

    Response generate(Request request);

    record Request(String model, String prompt) {
    }

    /** @param model the exact model version that answered, for provenance (REL-04) */
    record Response(String text, String model) {
    }
}
