package dev.olli.application;

import dev.olli.application.port.out.ModelProvider;
import java.util.List;
import java.util.Map;

/**
 * Sends each role's requests to the configured provider (ORC-01).
 * Problems surface on use, so commands that need no AI run without any being available.
 */
public final class ModelRouter {

    private final List<ModelProvider> providers;
    private final Map<ModelRole, ModelRoute> routes;

    public ModelRouter(List<ModelProvider> providers, Map<ModelRole, ModelRoute> routes) {
        this.providers = List.copyOf(providers);
        this.routes = Map.copyOf(routes);
    }

    public ModelProvider.Response generate(ModelRole role, String prompt) {
        ModelRoute route = routes.get(role);
        if (route == null) {
            throw new IllegalStateException("no model configured for role " + role);
        }
        return providers.stream()
                .filter(provider -> provider.name().equals(route.provider()))
                .findFirst()
                .orElseThrow(() -> new IllegalStateException("no model provider named '" + route.provider() + "'"))
                .generate(new ModelProvider.Request(route.model(), prompt));
    }
}
