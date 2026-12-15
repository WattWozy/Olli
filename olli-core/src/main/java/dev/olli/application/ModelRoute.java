package dev.olli.application;

/** Which provider and pinned model version serve a role (ORC-01, ORC-02). */
public record ModelRoute(String provider, String model) {

    public ModelRoute {
        if (provider == null || provider.isBlank()) {
            throw new IllegalArgumentException("a model role needs a provider");
        }
        if (model == null || model.isBlank()) {
            throw new IllegalArgumentException("a model role needs a model version");
        }
    }
}
