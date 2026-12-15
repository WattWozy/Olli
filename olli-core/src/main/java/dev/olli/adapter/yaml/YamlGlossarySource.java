package dev.olli.adapter.yaml;

import dev.olli.adapter.SourceFiles;
import dev.olli.application.port.out.GlossarySource;
import dev.olli.domain.finding.Finding;
import dev.olli.domain.finding.Outcome;
import dev.olli.domain.finding.SourceLocation;
import dev.olli.domain.glossary.RawGlossary;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.yaml.snakeyaml.LoaderOptions;
import org.yaml.snakeyaml.Yaml;
import org.yaml.snakeyaml.constructor.SafeConstructor;
import org.yaml.snakeyaml.error.MarkedYAMLException;

/** Reads every file named {@code glossary.yaml} or {@code glossary.yml} below the spec roots (GLOS-01). */
public final class YamlGlossarySource implements GlossarySource {

    private final List<Path> roots;

    public YamlGlossarySource(List<Path> roots) {
        this.roots = List.copyOf(roots);
    }

    @Override
    public Outcome<List<RawGlossary>> load() {
        List<RawGlossary> glossaries = new ArrayList<>();
        List<Finding> findings = new ArrayList<>();
        for (Path file : SourceFiles.findOutsideFixtures(roots, name -> name.matches("glossary\\.ya?ml"))) {
            try {
                if (yaml().load(Files.readString(file)) instanceof Map<?, ?> map) {
                    Map<String, Object> content = new LinkedHashMap<>();
                    map.forEach((key, value) -> content.put(String.valueOf(key), value));
                    glossaries.add(new RawGlossary(file.toString(), content));
                } else {
                    findings.add(error(file, 1, "glossary must be a mapping"));
                }
            } catch (MarkedYAMLException e) {
                int line = e.getProblemMark() == null ? 1 : e.getProblemMark().getLine() + 1;
                findings.add(error(file, line, "invalid YAML: " + e.getProblem()));
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        }
        return new Outcome<>(glossaries, findings);
    }

    private static Yaml yaml() {
        LoaderOptions options = new LoaderOptions();
        options.setAllowDuplicateKeys(false);
        return new Yaml(new SafeConstructor(options));
    }

    private static Finding error(Path file, int line, String message) {
        return Finding.error("GLOS-01", new SourceLocation(file.toString(), line), message);
    }
}
