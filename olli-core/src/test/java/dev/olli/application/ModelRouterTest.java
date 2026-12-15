package dev.olli.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.olli.application.port.out.ModelProvider;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** ORC-01: role to model routing is configuration. */
class ModelRouterTest {

    private record Fake(String name) implements ModelProvider {
        @Override
        public Response generate(Request request) {
            return new Response(name + " got " + request.prompt(), request.model());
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
    void routeNeedsProviderAndPinnedModel() {
        assertThatThrownBy(() -> new ModelRoute("local", " ")).hasMessageContaining("model");
        assertThatThrownBy(() -> new ModelRoute(null, "m")).hasMessageContaining("provider");
    }
}
