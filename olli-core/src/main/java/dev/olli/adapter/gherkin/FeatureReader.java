package dev.olli.adapter.gherkin;

import dev.olli.domain.finding.SourceLocation;
import dev.olli.domain.predicate.CompiledLine;
import dev.olli.domain.spec.BusinessLayer;
import dev.olli.domain.spec.CompiledBlock;
import dev.olli.domain.spec.RawScenario;
import io.cucumber.messages.types.Background;
import io.cucumber.messages.types.Comment;
import io.cucumber.messages.types.Feature;
import io.cucumber.messages.types.FeatureChild;
import io.cucumber.messages.types.GherkinDocument;
import io.cucumber.messages.types.Rule;
import io.cucumber.messages.types.RuleChild;
import io.cucumber.messages.types.Scenario;
import io.cucumber.messages.types.Step;
import io.cucumber.messages.types.StepKeywordType;
import io.cucumber.messages.types.Tag;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

/** Maps one parsed Gherkin document to raw scenarios, pairing each with its {@code # compiled} blocks. */
final class FeatureReader {

    private record Found(Scenario scenario, List<List<String>> tagLevels, List<Step> background) {
    }

    private final Path file;
    private final GherkinDocument document;
    private final List<Found> found = new ArrayList<>();

    FeatureReader(Path file, GherkinDocument document) {
        this.file = file;
        this.document = document;
    }

    List<RawScenario> scenarios() {
        document.getFeature().ifPresent(this::collect);
        List<RawScenario> scenarios = new ArrayList<>();
        for (int i = 0; i < found.size(); i++) {
            int end = i + 1 < found.size() ? line(found.get(i + 1).scenario()) : Integer.MAX_VALUE;
            scenarios.add(read(found.get(i), end));
        }
        return scenarios;
    }

    private void collect(Feature feature) {
        List<List<String>> tags = List.of(names(feature.getTags()));
        List<Step> background = new ArrayList<>();
        for (FeatureChild child : feature.getChildren()) {
            child.getBackground().map(Background::getSteps).ifPresent(background::addAll);
            child.getScenario().ifPresent(scenario -> collect(scenario, tags, background));
            child.getRule().ifPresent(rule -> collect(rule, tags, background));
        }
    }

    private void collect(Rule rule, List<List<String>> featureTags, List<Step> featureBackground) {
        List<List<String>> tags = append(featureTags, names(rule.getTags()));
        List<Step> background = new ArrayList<>(featureBackground);
        for (RuleChild child : rule.getChildren()) {
            child.getBackground().map(Background::getSteps).ifPresent(background::addAll);
            child.getScenario().ifPresent(scenario -> collect(scenario, tags, background));
        }
    }

    private void collect(Scenario scenario, List<List<String>> outerTags, List<Step> background) {
        found.add(new Found(scenario, append(outerTags, names(scenario.getTags())), List.copyOf(background)));
    }

    private RawScenario read(Found source, int end) {
        Scenario scenario = source.scenario();
        return new RawScenario(new SourceLocation(file.toString(), line(scenario)), scenario.getName(),
                source.tagLevels(),
                business(Stream.concat(source.background().stream(), scenario.getSteps().stream()).toList()),
                compiledBlocks(line(scenario), end));
    }

    private static BusinessLayer business(List<Step> steps) {
        List<String> given = new ArrayList<>();
        List<String> when = new ArrayList<>();
        List<String> then = new ArrayList<>();
        List<String> current = given;
        for (Step step : steps) {
            current = switch (step.getKeywordType().orElse(StepKeywordType.UNKNOWN)) {
                case CONTEXT -> given;
                case ACTION -> when;
                case OUTCOME -> then;
                case CONJUNCTION, UNKNOWN -> current;
            };
            current.add(step.getText());
        }
        return new BusinessLayer(List.copyOf(given), List.copyOf(when), List.copyOf(then));
    }

    /** A block starts at a {@code # compiled} comment and runs until a line that is not a comment. */
    private List<CompiledBlock> compiledBlocks(int start, int end) {
        List<CompiledBlock> blocks = new ArrayList<>();
        List<CompiledLine> current = null;
        int previous = 0;
        for (Comment comment : document.getComments()) {
            int line = comment.getLocation().getLine();
            if (line <= start || line >= end) {
                continue;
            }
            String text = comment.getText().strip().substring(1).strip();
            if (text.equalsIgnoreCase("compiled")) {
                current = new ArrayList<>();
                blocks.add(new CompiledBlock(line, current));
            } else if (current != null && line == previous + 1) {
                current.add(new CompiledLine(line, text));
            } else {
                current = null;
            }
            previous = line;
        }
        return blocks;
    }

    private static int line(Scenario scenario) {
        return scenario.getLocation().getLine();
    }

    private static List<String> names(List<Tag> tags) {
        return tags.stream().map(Tag::getName).toList();
    }

    private static List<List<String>> append(List<List<String>> levels, List<String> level) {
        return Stream.concat(levels.stream(), Stream.of(level)).toList();
    }
}
