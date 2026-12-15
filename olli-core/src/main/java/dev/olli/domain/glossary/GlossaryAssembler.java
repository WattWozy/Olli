package dev.olli.domain.glossary;

import dev.olli.domain.finding.Finding;
import dev.olli.domain.finding.Outcome;
import dev.olli.domain.finding.SourceLocation;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.BiFunction;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Turns glossary files into validated glossaries, one per bounded context (GLOS-01, GLOS-02). */
public final class GlossaryAssembler {

    private static final Pattern SIGNATURE = Pattern.compile("\\(([^()]*)\\)\\s*->\\s*(\\w+)");

    private final String file;
    private final List<Finding> findings;

    private GlossaryAssembler(String file, List<Finding> findings) {
        this.file = file;
        this.findings = findings;
    }

    public static Outcome<Map<String, Glossary>> assemble(List<RawGlossary> files) {
        Map<String, Glossary> glossaries = new LinkedHashMap<>();
        Map<String, String> fileByContext = new LinkedHashMap<>();
        List<Finding> findings = new ArrayList<>();
        for (RawGlossary raw : files) {
            var assembler = new GlossaryAssembler(raw.file(), findings);
            if (!(raw.content().get("context") instanceof String context) || context.isBlank()) {
                assembler.error("GLOS-01", "glossary has no context");
                continue;
            }
            String firstFile = fileByContext.putIfAbsent(context, raw.file());
            if (firstFile != null) {
                assembler.error("GLOS-01", "context '" + context + "' already has a glossary in " + firstFile);
                continue;
            }
            glossaries.put(context, assembler.glossary(context, raw.content()));
        }
        return new Outcome<>(glossaries, findings);
    }

    private Glossary glossary(String context, Map<String, Object> content) {
        return new Glossary(context,
                section(content, "terms", this::term),
                section(content, "events", this::event),
                section(content, "functions", this::function));
    }

    private <T> Map<String, T> section(Map<String, Object> content, String name,
                                       BiFunction<String, Map<?, ?>, Optional<T>> reader) {
        Map<String, T> entries = new LinkedHashMap<>();
        Object section = content.get(name);
        if (section == null) {
            return entries;
        }
        if (!(section instanceof Map<?, ?> map)) {
            error("GLOS-02", "'" + name + "' must be a mapping");
            return entries;
        }
        map.forEach((key, value) -> {
            String entry = String.valueOf(key);
            if (value instanceof Map<?, ?> fields) {
                reader.apply(entry, fields).ifPresent(read -> entries.put(entry, read));
            } else {
                error("GLOS-02", entry + ": must be a mapping");
            }
        });
        return entries;
    }

    private Optional<Term> term(String name, Map<?, ?> fields) {
        Optional<String> typeName = required(name, fields, "type");
        Optional<TermType> type = typeName.flatMap(TermType::parse);
        if (typeName.isPresent() && type.isEmpty()) {
            error("GLOS-02", name + ": unknown type '" + typeName.get() + "'");
        }
        Optional<String> domain = required(name, fields, "domain");
        if (type.isEmpty() || domain.isEmpty()) {
            return Optional.empty();
        }
        boolean isEnum = type.get() == TermType.ENUM;
        List<String> values = isEnum ? texts(name, "values", fields.get("values")) : List.of();
        if (isEnum && values.isEmpty()) {
            error("GLOS-02", name + ": enum has no values");
        }
        Map<String, List<String>> valueSynonyms = isEnum
                ? valueSynonyms(name, values, fields.get("synonyms")) : Map.of();
        List<String> synonyms = isEnum ? List.of() : texts(name, "synonyms", fields.get("synonyms"));
        warnWithoutSynonyms(name, fields);
        return Optional.of(new Term(name, type.get(), values, synonyms, valueSynonyms, domain.get()));
    }

    private Optional<Event> event(String name, Map<?, ?> fields) {
        List<String> synonyms = texts(name, "synonyms", fields.get("synonyms"));
        warnWithoutSynonyms(name, fields);
        return required(name, fields, "domain").map(domain -> new Event(name, synonyms, domain));
    }

    private Optional<GlossaryFunction> function(String name, Map<?, ?> fields) {
        return required(name, fields, "signature").flatMap(signature -> {
            Optional<GlossaryFunction> function = parseSignature(name, signature.strip());
            if (function.isEmpty()) {
                error("GLOS-02", name + ": invalid signature '" + signature + "'");
            }
            return function;
        });
    }

    private static Optional<GlossaryFunction> parseSignature(String name, String signature) {
        Matcher matcher = SIGNATURE.matcher(signature);
        if (!matcher.matches()) {
            return Optional.empty();
        }
        List<TermType> parameters = new ArrayList<>();
        if (!matcher.group(1).isBlank()) {
            for (String parameter : matcher.group(1).split(",", -1)) {
                Optional<TermType> type = TermType.parse(parameter.strip());
                if (type.isEmpty()) {
                    return Optional.empty();
                }
                parameters.add(type.get());
            }
        }
        return TermType.parse(matcher.group(2))
                .map(returns -> new GlossaryFunction(name, List.copyOf(parameters), returns));
    }

    private Map<String, List<String>> valueSynonyms(String name, List<String> values, Object raw) {
        if (raw == null) {
            return Map.of();
        }
        if (!(raw instanceof Map<?, ?> map)) {
            error("GLOS-02", name + ": enum synonyms must be a mapping from value to synonyms");
            return Map.of();
        }
        Map<String, List<String>> synonyms = new LinkedHashMap<>();
        map.forEach((value, texts) -> {
            if (values.contains(value)) {
                synonyms.put((String) value, texts(name, "synonyms", texts));
            } else {
                error("GLOS-02", name + ": synonyms for unknown value '" + value + "'");
            }
        });
        return synonyms;
    }

    private Optional<String> required(String name, Map<?, ?> fields, String field) {
        if (fields.get(field) instanceof String text && !text.isBlank()) {
            return Optional.of(text);
        }
        error("GLOS-02", name + ": missing " + field);
        return Optional.empty();
    }

    private List<String> texts(String name, String field, Object raw) {
        if (raw == null) {
            return List.of();
        }
        if (!(raw instanceof List<?> list)) {
            error("GLOS-02", name + ": " + field + " must be a list");
            return List.of();
        }
        List<String> texts = new ArrayList<>();
        for (Object item : list) {
            if (item instanceof String text) {
                texts.add(text);
            } else {
                error("GLOS-02", name + ": " + field + " must be text, quote '" + item + "'");
            }
        }
        return List.copyOf(texts);
    }

    private void warnWithoutSynonyms(String name, Map<?, ?> fields) {
        if (fields.get("synonyms") == null) {
            findings.add(Finding.warning("GLOS-02", location(), name + ": no synonyms"));
        }
    }

    private void error(String requirement, String message) {
        findings.add(Finding.error(requirement, location(), message));
    }

    private SourceLocation location() {
        return new SourceLocation(file, 1);
    }
}
