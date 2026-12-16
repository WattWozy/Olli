package dev.olli.adapter.coverage;

import dev.olli.adapter.SourceFiles;
import dev.olli.application.port.out.CoverageStore;
import dev.olli.domain.coverage.CodeLines;
import dev.olli.domain.coverage.Coverage;
import dev.olli.domain.coverage.StoredCoverage;
import dev.olli.domain.finding.SourceLocation;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.List;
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
                   Map<String, Map<String, Set<Integer>>> footprints) {
    }

    private final JsonMapper mapper = JsonMapper.builder().build();
    private final Path project;
    private final Path file;
    private final List<Path> sourceRoots;

    public JsonCoverageStore(Path project, List<Path> sourceRoots) {
        this.project = project;
        this.file = project.resolve(".olli").resolve("coverage.json");
        this.sourceRoots = List.copyOf(sourceRoots);
    }

    @Override
    public String sources() {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            for (Path source : SourceFiles.find(sourceRoots, name -> name.endsWith(".java"))) {
                byte[] content = Files.readAllBytes(source);
                digest.update((relative(source.toString()) + "\n" + content.length + "\n").getBytes(StandardCharsets.UTF_8));
                digest.update(content);
            }
            return HexFormat.of().formatHex(digest.digest());
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    @Override
    public void save(Coverage coverage) {
        Map<String, Map<String, Set<Integer>>> footprints = new TreeMap<>();
        coverage.footprints().forEach((group, lines) -> footprints.put(group, rename(lines, this::relative)));
        Content content = new Content(coverage.sources(), rename(coverage.executable(), this::relative), footprints);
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
        try {
            Content content = mapper.readValue(Files.readString(file), Content.class);
            Map<String, CodeLines> footprints = new TreeMap<>();
            content.footprints().forEach((group, lines) -> footprints.put(group, absolute(lines)));
            return Optional.of(new StoredCoverage(
                    new Coverage(content.sources(), absolute(content.executable()), footprints),
                    new SourceLocation(file.toString(), 1), sources().equals(content.sources())));
        } catch (JacksonException | NullPointerException e) {
            throw new UncheckedIOException(new IOException(file + " is damaged, delete it and run 'olli cover'", e));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private String relative(String path) {
        return project.normalize().toAbsolutePath().relativize(Path.of(path).toAbsolutePath()).toString()
                .replace('\\', '/');
    }

    private CodeLines absolute(Map<String, Set<Integer>> lines) {
        return new CodeLines(rename(new CodeLines(lines), path -> project.resolve(path).normalize().toString()));
    }

    private static Map<String, Set<Integer>> rename(CodeLines lines, UnaryOperator<String> naming) {
        Map<String, Set<Integer>> renamed = new TreeMap<>();
        lines.byFile().forEach((path, numbers) -> renamed.put(naming.apply(path), numbers));
        return renamed;
    }
}
