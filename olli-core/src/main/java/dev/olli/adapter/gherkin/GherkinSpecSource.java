package dev.olli.adapter.gherkin;

import dev.olli.adapter.SourceFiles;
import dev.olli.application.port.out.SpecSource;
import dev.olli.domain.finding.Finding;
import dev.olli.domain.finding.Outcome;
import dev.olli.domain.finding.SourceLocation;
import dev.olli.domain.spec.RawScenario;
import io.cucumber.gherkin.GherkinParser;
import io.cucumber.messages.types.Envelope;
import io.cucumber.messages.types.Location;
import io.cucumber.messages.types.ParseError;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

/** Reads the scenarios of every {@code .feature} file below the spec roots (SPEC-01). */
public final class GherkinSpecSource implements SpecSource {

    private final GherkinParser parser = GherkinParser.builder().includeSource(false).includePickles(false).build();
    private final List<Path> roots;

    public GherkinSpecSource(List<Path> roots) {
        this.roots = List.copyOf(roots);
    }

    @Override
    public Outcome<List<RawScenario>> load() {
        List<RawScenario> scenarios = new ArrayList<>();
        List<Finding> findings = new ArrayList<>();
        for (Path file : SourceFiles.findOutsideFixtures(roots, name -> name.endsWith(".feature"))) {
            try (Stream<Envelope> envelopes = parser.parse(file)) {
                envelopes.forEach(envelope -> {
                    envelope.getParseError().ifPresent(error -> findings.add(finding(file, error)));
                    envelope.getGherkinDocument().ifPresent(
                            document -> scenarios.addAll(new FeatureReader(file, document).scenarios()));
                });
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        }
        return new Outcome<>(scenarios, findings);
    }

    private static Finding finding(Path file, ParseError error) {
        int line = error.getSource().getLocation().map(Location::getLine).orElse(1);
        return Finding.error("SPEC-01", new SourceLocation(file.toString(), line),
                "invalid Gherkin: " + error.getMessage());
    }
}
