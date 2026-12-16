package dev.olli.adapter.coverage;

import dev.olli.adapter.ProjectSources;
import dev.olli.application.port.out.CoverageStore;
import dev.olli.domain.coverage.CodeLines;
import dev.olli.domain.coverage.Coverage;
import dev.olli.domain.coverage.Footprint;
import dev.olli.domain.coverage.StoredCoverage;
import dev.olli.domain.finding.SourceLocation;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.UnaryOperator;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

/** Keeps coverage in {@code .olli/coverage.json}, a file that can be rebuilt at any time (ADR 0032). */
public final class JsonCoverageStore implements CoverageStore {

    /** The file format. Paths are relative to the project, with forward slashes. */
    record Content(String sources, Map<String, Set<Integer>> executable,
                   Map<String, Measured> footprints) {
    }

    record Measured(Map<String, Set<Integer>> lines, Set<String> interfaces) {
    }

    private final JsonMapper mapper = JsonMapper.builder().build();
    private final ProjectSources sources;
    private final Path file;

    public JsonCoverageStore(ProjectSources sources) {
        this.sources = sources;
        this.file = sources.measurement("coverage.json");
    }

    @Override
    public String sources() {
        return sources.fingerprint();
    }

    @Override
    public void save(Coverage coverage) {
        Map<String, Measured> footprints = new TreeMap<>();
        coverage.footprints().forEach((group, footprint) -> footprints.put(group,
                new Measured(rename(footprint.lines(), sources::relative), footprint.interfaces())));
        Content content = new Content(coverage.sources(), rename(coverage.executable(), sources::relative), footprints);
        try {
            Files.createDirectories(file.getParent());
            Files.writeString(file, mapper.writeValueAsString(content));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    @Override
    public Optional<StoredCoverage> load() {
        if (!Files.isRegularFile(file)) {
            return Optional.empty();
        }
        SourceLocation location = new SourceLocation(file.toString(), 1);
        try {
            Content content = mapper.readValue(Files.readString(file), Content.class);
            Map<String, Footprint> footprints = new TreeMap<>();
            content.footprints().forEach((group, measured) -> footprints.put(group,
                    new Footprint(absolute(measured.lines()), measured.interfaces())));
            return Optional.of(new StoredCoverage(
                    new Coverage(content.sources(), absolute(content.executable()), footprints),
                    location, sources().equals(content.sources())));
        } catch (JacksonException | NullPointerException e) {
            // Damaged, or written by another version. Measuring again replaces it.
            return Optional.of(new StoredCoverage(new Coverage("", CodeLines.NONE, Map.of()), location, false));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private CodeLines absolute(Map<String, Set<Integer>> lines) {
        return new CodeLines(rename(new CodeLines(lines), sources::resolve));
    }

    private static Map<String, Set<Integer>> rename(CodeLines lines, UnaryOperator<String> naming) {
        Map<String, Set<Integer>> renamed = new TreeMap<>();
        lines.byFile().forEach((path, numbers) -> renamed.put(naming.apply(path), numbers));
        return renamed;
    }
}
