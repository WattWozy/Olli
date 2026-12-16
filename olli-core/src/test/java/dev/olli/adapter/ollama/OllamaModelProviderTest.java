package dev.olli.adapter.ollama;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.sun.net.httpserver.HttpServer;
import dev.olli.application.port.out.ModelException;
import dev.olli.application.port.out.ModelProvider.Request;
import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/** ORC-02, against a server that answers like Ollama. */
class OllamaModelProviderTest {

    private static final String DIGEST = "4f22".repeat(16);
    private static final String OTHER = "ad81".repeat(16);
    private static final String PINNED = "phi3:3.8b@sha256:" + DIGEST;

    private final List<JsonNode> generated = new ArrayList<>();
    private HttpServer server;
    private OllamaModelProvider provider;
    private String answer = "{\"model\":\"phi3:3.8b\",\"response\":\"hi\",\"done\":true,\"done_reason\":\"stop\"}";
    private int status = 200;

    @BeforeEach
    void startServer() throws IOException {
        server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        reply("/api/tags", () -> "{\"models\":[{\"name\":\"phi3:3.8b\",\"digest\":\"" + DIGEST
                + "\"},{\"name\":\"gemma2:latest\",\"digest\":\"" + OTHER + "\"}]}", false);
        reply("/api/generate", () -> answer, true);
        server.start();
        provider = new OllamaModelProvider("local", URI.create("http://localhost:" + server.getAddress().getPort()),
                Duration.ofSeconds(5));
    }

    @AfterEach
    void stopServer() {
        server.stop(0);
    }

    private void reply(String path, Supplier<String> body, boolean record) {
        server.createContext(path, exchange -> {
            byte[] request = exchange.getRequestBody().readAllBytes();
            if (record) {
                generated.add(new ObjectMapper().readTree(request));
            }
            byte[] bytes = body.get().getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(record ? status : 200, bytes.length);
            exchange.getResponseBody().write(bytes);
            exchange.close();
        });
    }

    @Test
    void generatesWithThePinnedModelAndNamesItExactly() {
        var response = provider.generate(new Request(PINNED, "say hi"));

        assertThat(response.text()).isEqualTo("hi");
        assertThat(response.model()).as("for provenance").isEqualTo(PINNED);
        assertThat(generated).singleElement().satisfies(request -> {
            assertThat(request.get("model").asString()).isEqualTo("phi3:3.8b");
            assertThat(request.get("prompt").asString()).isEqualTo("say hi");
            assertThat(request.get("stream").asBoolean()).isFalse();
        });
        assertThat(provider.problemWith(PINNED)).isEmpty();
    }

    /** An "ollama pull" can put another model behind the same name. */
    @Test
    void refusesAModelThatChangedBehindItsName() {
        String old = "phi3:3.8b@sha256:" + OTHER;

        assertThat(provider.problemWith(old)).hasValueSatisfying(problem ->
                assertThat(problem).contains("is pinned to sha256:" + OTHER).contains("installed is sha256:" + DIGEST));
        assertThatThrownBy(() -> provider.generate(new Request(old, "x"))).isInstanceOf(ModelException.class);
        assertThat(generated).isEmpty();
    }

    @Test
    void refusesAModelWithoutAPinAndSaysWhatToWrite() {
        assertThat(provider.problemWith("phi3:3.8b")).hasValueSatisfying(problem ->
                assertThat(problem).contains("not pinned").contains(PINNED));
        assertThat(provider.problemWith("gemma2").orElseThrow()).contains("gemma2:latest@sha256:" + OTHER);
        assertThat(provider.problemWith("phi3:3.8b@sha256:4f22").orElseThrow()).contains("64");
        assertThatThrownBy(() -> provider.generate(new Request("phi3:3.8b", "x"))).hasMessageContaining("not pinned");
    }

    @Test
    void saysWhenAModelIsNotInstalled() {
        assertThat(provider.problemWith("big:70b@sha256:" + DIGEST).orElseThrow()).contains("not installed").contains("big:70b");
        assertThat(provider.problemWith("big:70b").orElseThrow()).contains("not installed");
    }

    /** Half an answer must not pass as a whole one. */
    @Test
    void rejectsIncompleteAnswersAndErrors() {
        answer = "{\"response\":\"hal\",\"done\":true,\"done_reason\":\"length\"}";
        assertThatThrownBy(() -> provider.generate(new Request(PINNED, "x"))).isInstanceOf(ModelException.class)
                .hasMessageContaining("length");

        answer = "{\"error\":\"out of memory\"}";
        status = 500;
        assertThatThrownBy(() -> provider.generate(new Request(PINNED, "x"))).isInstanceOf(ModelException.class)
                .hasMessageContaining("500").hasMessageContaining("out of memory");

        answer = "<html>";
        status = 200;
        assertThatThrownBy(() -> provider.generate(new Request(PINNED, "x"))).isInstanceOf(ModelException.class);
    }

    @Test
    void saysWhenTheServerDoesNotAnswer() {
        server.stop(0);
        assertThat(provider.problemWith(PINNED).orElseThrow()).contains("cannot reach").contains("http://localhost:");
        assertThatThrownBy(() -> provider.generate(new Request(PINNED, "x"))).isInstanceOf(ModelException.class);
    }
}
