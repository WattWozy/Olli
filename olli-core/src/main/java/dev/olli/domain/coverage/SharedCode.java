package dev.olli.domain.coverage;

import dev.olli.domain.finding.Finding;
import dev.olli.domain.finding.SourceLocation;
import dev.olli.domain.trace.TraceRow;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;

/**
 * Code that several specs' tests run (CODE-06).
 *
 * @param lines ranges, such as "4-8"
 */
public record SharedCode(String file, List<String> lines, List<String> specIds) {

    /** One entry per file and set of specs, in order of the first line. */
    public static List<SharedCode> in(List<TraceRow> rows, CodeLines executable) {
        List<SharedCode> shared = new ArrayList<>();
        for (String file : executable.files()) {
            Map<List<String>, Set<Integer>> linesBySpecs = new LinkedHashMap<>();
            for (Integer line : executable.in(file)) {
                List<String> specs = rows.stream()
                        .filter(row -> row.footprint().filter(found -> found.lines().in(file).contains(line)).isPresent())
                        .map(row -> row.spec().id()).toList();
                if (specs.size() > 1) {
                    linesBySpecs.computeIfAbsent(specs, key -> new TreeSet<>()).add(line);
                }
            }
            linesBySpecs.forEach((specs, lines) -> shared.add(
                    new SharedCode(file, new CodeLines(Map.of(file, lines)).ranges(file, executable), specs)));
        }
        return List.copyOf(shared);
    }

    /** Specs whose assertions conflict (SPEC-05) and that run the same code: one finding per file. */
    static List<Finding> conflicts(List<TraceRow> rows, CodeLines executable, List<Finding> findings) {
        List<Finding> conflicts = new ArrayList<>();
        findings.stream().filter(finding -> finding.requirement().equals("SPEC-05") && finding.subjects().size() == 2)
                .map(Finding::subjects).distinct().forEach(pair -> {
                    CodeLines both = linesOf(pair.getFirst(), rows).and(linesOf(pair.getLast(), rows));
                    both.files().forEach(file -> conflicts.add(Finding.warning("CODE-06",
                            new SourceLocation(file, both.in(file).first()), "likely contradiction in the code: "
                                    + String.join(" and ", pair) + " conflict and both run lines "
                                    + String.join(", ", both.ranges(file, executable))).about(pair)));
                });
        return conflicts;
    }

    private static CodeLines linesOf(String specId, List<TraceRow> rows) {
        return rows.stream().filter(row -> row.spec().id().equals(specId)).map(TraceRow::footprint)
                .flatMap(Optional::stream).map(Footprint::lines).reduce(CodeLines.NONE, CodeLines::plus);
    }
}
