package dev.olli.application;

import dev.olli.application.port.out.ModelException;
import dev.olli.application.port.out.ModelProvider;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;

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
            throw new ModelException("no model configured for role " + role);
        }
        return provider(route).orElseThrow(() -> new ModelException(missing(route)))
                .generate(new ModelProvider.Request(route.model(), prompt));
    }

    /** One entry per role, configured or not. Asks the providers, so it may take a moment. */
    public List<RoleStatus> status() {
        return Arrays.stream(ModelRole.values()).map(role -> {
            Optional<ModelRoute> route = Optional.ofNullable(routes.get(role));
            return new RoleStatus(role, route, route.flatMap(this::problemWith));
        }).toList();
    }

    private Optional<String> problemWith(ModelRoute route) {
        Optional<ModelProvider> provider = provider(route);
        return provider.isEmpty() ? Optional.of(missing(route)) : provider.get().problemWith(route.model());
    }

    private Optional<ModelProvider> provider(ModelRoute route) {
        return providers.stream().filter(provider -> provider.name().equals(route.provider())).findFirst();
    }

    private static String missing(ModelRoute route) {
        return "no model provider named '" + route.provider() + "'";
    }
}
