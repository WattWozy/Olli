package dev.olli.adapter.ollama;

import com.fasterxml.jackson.annotation.JsonProperty;
import dev.olli.application.port.out.ModelException;
import dev.olli.application.port.out.ModelProvider;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpRequest.BodyPublishers;
import java.net.http.HttpResponse;
import java.net.http.HttpResponse.BodyHandlers;
import java.time.Duration;
import java.util.List;
import java.util.Optional;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

/** Runs models on a local Ollama server, and only in the exact version that is configured (ADR 0040). */
public final class OllamaModelProvider implements ModelProvider {

    private static final int OK = 200;
    private static final Duration CONNECT_TIMEOUT = Duration.ofSeconds(5);

    record Tags(List<Installed> models) {
    }

    record Installed(String name, String digest) {
    }

    record GenerateRequest(String model, String prompt, boolean stream) {
    }

    record GenerateResponse(String response, @JsonProperty("done_reason") String doneReason) {
    }

    private final JsonMapper mapper = JsonMapper.builder().build();
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(CONNECT_TIMEOUT).build();
    private final String name;
    private final URI url;
    private final Duration timeout;

    /** @param timeout for a whole answer */
    public OllamaModelProvider(String name, URI url, Duration timeout) {
        this.name = name;
        this.url = url;
        this.timeout = timeout;
    }

    @Override
    public String name() {
        return name;
    }

    /** Checks the version every time, because the name can point to another model after any pull. */
    @Override
    public Response generate(Request request) {
        PinnedModel model = PinnedModel.parse(request.model());
        mismatch(model).ifPresent(problem -> {
            throw new ModelException(problem);
        });
        GenerateResponse answer = send(HttpRequest.newBuilder(endpoint("/api/generate")).timeout(timeout)
                .POST(BodyPublishers.ofString(mapper.writeValueAsString(
                        new GenerateRequest(model.name(), request.prompt(), false)))).build(), GenerateResponse.class);
        if (answer.response() == null || !"stop".equals(answer.doneReason())) {
            throw new ModelException(model.name() + " gave no complete answer, it ended because of: " + answer.doneReason());
        }
        return new Response(answer.response(), model.toString());
    }

    @Override
    public Optional<String> problemWith(String model) {
        try {
            return mismatch(PinnedModel.parse(model));
        } catch (ModelException e) {
            return Optional.of(e.getMessage());
        }
    }

    private Optional<String> mismatch(PinnedModel model) {
        if (model.isPinned() && !model.hasValidDigest()) {
            return Optional.of(model.name() + ": the digest after sha256: needs 64 hexadecimal digits");
        }
        Tags tags = send(HttpRequest.newBuilder(endpoint("/api/tags")).timeout(CONNECT_TIMEOUT).GET().build(), Tags.class);
        Optional<Installed> installed = Optional.ofNullable(tags.models()).orElse(List.of()).stream()
                .filter(found -> found.name().equals(model.name())).findFirst();
        if (installed.isEmpty()) {
            return Optional.of(model.name() + " is not installed in Ollama at " + url);
        }
        String digest = installed.get().digest();
        if (!model.isPinned()) {
            return Optional.of(model.name() + " is not pinned to a version. To use the installed one, write "
                    + new PinnedModel(model.name(), digest));
        }
        return model.digest().equals(digest) ? Optional.empty() : Optional.of(model.name() + " is pinned to sha256:"
                + model.digest() + " but installed is sha256:" + digest
                + ". Install the pinned version, or change the pin to upgrade.");
    }

    private URI endpoint(String path) {
        return URI.create(url.toString().replaceAll("/+$", "") + path);
    }

    private <T> T send(HttpRequest request, Class<T> type) {
        try {
            HttpResponse<String> response = http.send(request, BodyHandlers.ofString());
            if (response.statusCode() != OK) {
                throw new ModelException("Ollama at " + url + " answered " + response.statusCode() + ": " + response.body());
            }
            return mapper.readValue(response.body(), type);
        } catch (JacksonException e) {
            throw new ModelException("cannot understand the answer from " + url + ", is it Ollama?", e);
        } catch (IOException e) {
            throw new ModelException("cannot reach " + url + " in time: " + e, e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new ModelException("interrupted while waiting for " + url, e);
        }
    }
}
