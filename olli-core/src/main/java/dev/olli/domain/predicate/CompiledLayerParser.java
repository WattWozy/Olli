package dev.olli.domain.predicate;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Parses a compiled block: one Given, one When and one Then, each possibly over several lines (SPEC-03). */
public final class CompiledLayerParser {

    private static final Pattern CLAUSE = Pattern.compile("(Given|When|Then)\\b(.*)");

    private CompiledLayerParser() {
    }

    /** @throws PredicateSyntaxException if the block is malformed */
    public static CompiledLayer parse(List<CompiledLine> lines) {
        Map<String, List<CompiledLine>> clauses = new LinkedHashMap<>();
        List<CompiledLine> current = null;
        for (CompiledLine line : lines) {
            String text = line.text().strip();
            if (text.isEmpty()) {
                continue;
            }
            Matcher matcher = CLAUSE.matcher(text);
            if (matcher.matches()) {
                current = new ArrayList<>(List.of(new CompiledLine(line.number(), matcher.group(2))));
                if (clauses.putIfAbsent(matcher.group(1), current) != null) {
                    throw new PredicateSyntaxException(line.number(), "more than one " + matcher.group(1));
                }
            } else if (current == null) {
                throw new PredicateSyntaxException(line.number(), "expected Given, When or Then");
            } else {
                current.add(new CompiledLine(line.number(), text));
            }
        }
        int lastLine = lines.isEmpty() ? 1 : lines.getLast().number();
        return new CompiledLayer(
                clause(clauses, "Given", lastLine).parseCondition(),
                clause(clauses, "When", lastLine).parseEvent(),
                clause(clauses, "Then", lastLine).parseEffects());
    }

    private static ClauseParser clause(Map<String, List<CompiledLine>> clauses, String name, int lastLine) {
        if (!clauses.containsKey(name)) {
            throw new PredicateSyntaxException(lastLine, "missing " + name);
        }
        return new ClauseParser(clauses.get(name));
    }
}
