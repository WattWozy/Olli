package dev.olli.domain.spec;

import dev.olli.domain.finding.Finding;
import dev.olli.domain.finding.Outcome;
import dev.olli.domain.finding.SourceLocation;
import dev.olli.domain.glossary.Glossary;
import dev.olli.domain.predicate.CompiledLayer;
import dev.olli.domain.predicate.CompiledLayerParser;
import dev.olli.domain.predicate.PredicateSyntaxException;
import dev.olli.domain.predicate.TypeChecker;
import dev.olli.domain.predicate.Vocabulary;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;

/** Turns scenarios into validated specs (SPEC-01 to SPEC-04). */
public final class SpecAssembler {

    private static final Pattern ID = Pattern.compile("[A-Z][A-Z0-9]*-\\d+");

    private final Map<String, Glossary> glossaries;
    private final Map<String, SourceLocation> locationById = new LinkedHashMap<>();
    private final List<Spec> specs = new ArrayList<>();
    private final List<Finding> findings = new ArrayList<>();

    private SpecAssembler(Map<String, Glossary> glossaries) {
        this.glossaries = glossaries;
    }

    public static Outcome<SpecSet> assemble(List<RawScenario> scenarios, Map<String, Glossary> glossaries) {
        var assembler = new SpecAssembler(glossaries);
        scenarios.forEach(assembler::add);
        return new Outcome<>(
                new SpecSet(List.copyOf(assembler.specs), Set.copyOf(assembler.locationById.keySet())),
                assembler.findings);
    }

    private void add(RawScenario raw) {
        Optional<String> id = id(raw);
        if (id.isEmpty()) {
            return;
        }
        int before = findings.size();
        addSpec(raw, id.get());
        findings.subList(before, findings.size()).replaceAll(finding -> finding.about(id.get()));
    }

    private void addSpec(RawScenario raw, String id) {
        Metadata metadata = new Metadata(raw, id);
        Optional<String> context = metadata.required("context");
        Optional<String> owner = metadata.required("owner");
        Optional<String> source = metadata.required("source");
        Optional<SpecStatus> status = metadata.required("status").flatMap(name -> {
            Optional<SpecStatus> parsed = SpecStatus.parse(name);
            if (parsed.isEmpty()) {
                error("SPEC-02", raw.location(), id + ": invalid status '" + name + "'");
            }
            return parsed;
        });
        checkBusinessLayer(raw, id);
        Optional<CompiledLayer> compiled = compiledLayer(raw, id);
        boolean usable = context.isPresent() && checkVocabulary(raw, id, context.get(), compiled);
        if (context.isPresent() && owner.isPresent() && source.isPresent() && status.isPresent()) {
            specs.add(new Spec(id, raw.title(), context.get(), owner.get(), status.get(), source.get(),
                    raw.business(), compiled.filter(layer -> usable), raw.location()));
        }
    }

    private Optional<String> id(RawScenario raw) {
        // Only the scenario's own tags count: an ID on the feature would be shared by all its scenarios.
        List<String> ids = values(raw.tagLevels().getLast(), "id");
        if (ids.isEmpty()) {
            error("SPEC-01", raw.location(), "scenario has no @id");
            return Optional.empty();
        }
        if (ids.size() > 1) {
            error("SPEC-01", raw.location(), "scenario has more than one @id");
            return Optional.empty();
        }
        String id = ids.getFirst();
        if (!ID.matcher(id).matches()) {
            error("SPEC-01", raw.location(), "invalid spec ID '" + id + "', expected e.g. INV-012");
            return Optional.empty();
        }
        SourceLocation first = locationById.putIfAbsent(id, raw.location());
        if (first != null) {
            error("SPEC-01", raw.location(), "duplicate spec ID " + id + ", first used at " + first);
            return Optional.empty();
        }
        return Optional.of(id);
    }

    private void checkBusinessLayer(RawScenario raw, String id) {
        Map<String, List<String>> steps = new LinkedHashMap<>();
        steps.put("Given", raw.business().given());
        steps.put("When", raw.business().when());
        steps.put("Then", raw.business().then());
        steps.forEach((keyword, texts) -> {
            if (texts.isEmpty()) {
                error("SPEC-03", raw.location(), id + ": business layer has no " + keyword);
            }
        });
    }

    private Optional<CompiledLayer> compiledLayer(RawScenario raw, String id) {
        if (raw.compiled().isEmpty()) {
            error("SPEC-03", raw.location(), id + ": compiled layer missing");
            return Optional.empty();
        }
        if (raw.compiled().size() > 1) {
            error("SPEC-03", at(raw, raw.compiled().get(1).line()), id + ": more than one compiled layer");
            return Optional.empty();
        }
        try {
            return Optional.of(CompiledLayerParser.parse(raw.compiled().getFirst().lines()));
        } catch (PredicateSyntaxException e) {
            error("SPEC-03", at(raw, e.line()), id + ": compiled layer: " + e.getMessage());
            return Optional.empty();
        }
    }

    private boolean checkVocabulary(RawScenario raw, String id, String context, Optional<CompiledLayer> compiled) {
        Glossary glossary = glossaries.get(context);
        if (glossary == null) {
            error("SPEC-04", raw.location(), id + ": no glossary for context '" + context + "'");
            return false;
        }
        List<String> problems = compiled.map(layer -> problemsIn(layer, glossary)).orElse(List.of());
        problems.forEach(problem ->
                error("SPEC-04", at(raw, raw.compiled().getFirst().line()), id + ": " + problem));
        return problems.isEmpty();
    }

    /** Types only mean something once every word is known. */
    private static List<String> problemsIn(CompiledLayer layer, Glossary glossary) {
        List<String> unknown = new Vocabulary(glossary).problemsIn(layer);
        return unknown.isEmpty()
                ? new TypeChecker(glossary).problemsIn(layer).stream().map(problem -> "type mismatch: " + problem).toList()
                : unknown;
    }

    private static SourceLocation at(RawScenario raw, int line) {
        return new SourceLocation(raw.location().file(), line);
    }

    private void error(String requirement, SourceLocation location, String message) {
        findings.add(Finding.error(requirement, location, message));
    }

    private static List<String> values(List<String> tags, String key) {
        String prefix = "@" + key + ":";
        return tags.stream().filter(tag -> tag.startsWith(prefix)).map(tag -> tag.substring(prefix.length())).toList();
    }

    /** Reads {@code @key:value} tags; a tag on the scenario overrides one on its rule or feature. */
    private final class Metadata {

        private final RawScenario raw;
        private final String id;

        private Metadata(RawScenario raw, String id) {
            this.raw = raw;
            this.id = id;
        }

        private Optional<String> required(String key) {
            List<String> found = raw.tagLevels().reversed().stream()
                    .map(level -> values(level, key))
                    .filter(values -> !values.isEmpty())
                    .findFirst().orElse(List.of());
            if (found.size() > 1) {
                error("SPEC-02", raw.location(), id + ": more than one @" + key);
                return Optional.empty();
            }
            if (found.isEmpty() || found.getFirst().isBlank()) {
                error("SPEC-02", raw.location(), id + ": missing @" + key);
                return Optional.empty();
            }
            return Optional.of(found.getFirst());
        }
    }
}
