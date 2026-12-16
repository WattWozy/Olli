package dev.olli.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;

import dev.olli.application.port.out.ModelProvider;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;

/** ORC-01: role to model routing is configuration. */
class ModelRouterTest {

    private record Fake(String name) implements ModelProvider {
        @Override
        public Response generate(Request request) {
            return new Response(name + " got " + request.prompt(), request.model());
        }

        @Override
        public Optional<String> problemWith(String model) {
            return model.equals("gone") ? Optional.of("not installed") : Optional.empty();
        }
    }

    private static final List<ModelProvider> PROVIDERS = List.of(new Fake("local"), new Fake("remote"));

    @Test
    void sendsEachRoleToItsConfiguredProviderAndModel() {
        var router = new ModelRouter(PROVIDERS, Map.of(
                ModelRole.SPEC, new ModelRoute("remote", "big-1"),
                ModelRole.CODE_GENERATION, new ModelRoute("local", "small-2")));

        assertThat(router.generate(ModelRole.SPEC, "hi")).isEqualTo(new ModelProvider.Response("remote got hi", "big-1"));
        assertThat(router.generate(ModelRole.CODE_GENERATION, "hi").model()).isEqualTo("small-2");
    }

    @Test
    void explainsWhatIsNotConfigured() {
        assertThatThrownBy(() -> new ModelRouter(PROVIDERS, Map.of()).generate(ModelRole.SPEC, "hi"))
                .hasMessage("no model configured for role SPEC");
        assertThatThrownBy(() -> new ModelRouter(List.of(), Map.of(ModelRole.SPEC, new ModelRoute("x", "m")))
                .generate(ModelRole.SPEC, "hi")).hasMessage("no model provider named 'x'");
    }

    @Test
    void reportsWhetherEachRoleIsReady() {
        var statuses = new ModelRouter(PROVIDERS, Map.of(
                ModelRole.TEST_GENERATION, new ModelRoute("local", "small-2"),
                ModelRole.CODE_GENERATION, new ModelRoute("local", "gone"),
                ModelRole.SPEC, new ModelRoute("nobody", "m"))).status();

        assertThat(statuses).extracting(RoleStatus::role).containsExactly(ModelRole.values());
        assertThat(statuses).filteredOn(status -> status.route().isPresent()).extracting(RoleStatus::role, RoleStatus::problem)
                .containsExactly(tuple(ModelRole.SPEC, Optional.of("no model provider named 'nobody'")),
                        tuple(ModelRole.TEST_GENERATION, Optional.empty()),
                        tuple(ModelRole.CODE_GENERATION, Optional.of("not installed")));
    }

    @Test
    void routeNeedsProviderAndPinnedModel() {
        assertThatThrownBy(() -> new ModelRoute("local", " ")).hasMessageContaining("model");
        assertThatThrownBy(() -> new ModelRoute(null, "m")).hasMessageContaining("provider");
    }
}
