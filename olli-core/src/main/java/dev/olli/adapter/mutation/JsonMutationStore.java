package dev.olli.adapter.mutation;

import dev.olli.adapter.ProjectSources;
import dev.olli.application.port.out.MutationStore;
import dev.olli.domain.finding.SourceLocation;
import dev.olli.domain.mutation.Mutant;
import dev.olli.domain.mutation.MutationScore;
import dev.olli.domain.mutation.Mutations;
import dev.olli.domain.mutation.StoredMutations;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

/** Keeps mutation scores in {@code .olli/mutation.json}, next to the coverage (ADR 0032). */
public final class JsonMutationStore implements MutationStore {

    /** The file format. Paths are relative to the project, with forward slashes. */
    record Content(String sources, Map<String, Score> scores) {
    }

    record Score(List<Fault> killed, List<Fault> survivors) {
    }

    record Fault(String id, String file, int line, String change, String code) {
    }

    private final JsonMapper mapper = JsonMapper.builder().build();
    private final ProjectSources sources;
    private final Path file;

    public JsonMutationStore(ProjectSources sources) {
        this.sources = sources;
        this.file = sources.measurement("mutation.json");
    }

    @Override
    public String sources() {
        return sources.fingerprint();
    }

    @Override
    public void save(Mutations mutations) {
        Map<String, Score> scores = new TreeMap<>();
        mutations.scores().forEach((group, score) -> scores.put(group,
                new Score(faults(score.killed()), faults(score.survivors()))));
        try {
            Files.createDirectories(file.getParent());
            Files.writeString(file, mapper.writeValueAsString(new Content(mutations.sources(), scores)));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    @Override
    public Optional<StoredMutations> load() {
        if (!Files.isRegularFile(file)) {
            return Optional.empty();
        }
        SourceLocation location = new SourceLocation(file.toString(), 1);
        try {
            Content content = mapper.readValue(Files.readString(file), Content.class);
            Map<String, MutationScore> scores = new TreeMap<>();
            content.scores().forEach((group, score) -> scores.put(group,
                    new MutationScore(mutants(score.killed()), mutants(score.survivors()))));
            return Optional.of(new StoredMutations(new Mutations(content.sources(), scores), location,
                    sources().equals(content.sources())));
        } catch (JacksonException | NullPointerException e) {
            // Damaged, or written by another version. Measuring again replaces it.
            return Optional.of(new StoredMutations(new Mutations("", Map.of()), location, false));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private List<Fault> faults(List<Mutant> mutants) {
        return mutants.stream().map(mutant -> new Fault(mutant.id(), sources.relative(mutant.file()), mutant.line(), mutant.change(),
                mutant.code())).toList();
    }

    private List<Mutant> mutants(List<Fault> faults) {
        return faults.stream().map(fault -> new Mutant(fault.id(), sources.resolve(fault.file()), fault.line(), fault.change(),
                fault.code())).toList();
    }
}
