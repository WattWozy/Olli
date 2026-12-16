package dev.olli.domain.coverage;

import dev.olli.domain.finding.Finding;
import dev.olli.domain.finding.Outcome;
import dev.olli.domain.finding.SourceLocation;
import dev.olli.domain.spec.SpecStatus;
import dev.olli.domain.trace.CodeType;
import dev.olli.domain.trace.TestType;
import dev.olli.domain.trace.TraceGraph;
import dev.olli.domain.trace.TraceRow;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** Adds derived links to the declared ones: the code each approved spec's tests run (CODE-04 to CODE-06). */
public final class CoverageLinker {

    private CoverageLinker() {
    }

    /** The test groups whose coverage counts: those of approved specs. */
    public static List<String> groupsToMeasure(TraceGraph graph) {
        return graph.rows().stream().filter(CoverageLinker::isApproved)
                .flatMap(row -> row.testGroups().stream()).map(TestType::name).distinct().toList();
    }

    /** @param specFindings tells which specs conflict (SPEC-05) */
    public static Outcome<TraceGraph> link(TraceGraph graph, Optional<StoredCoverage> stored, List<Finding> specFindings) {
        if (stored.isEmpty()) {
            return new Outcome<>(graph, List.of());
        }
        Coverage coverage = stored.get().coverage();
        if (!stored.get().upToDate() || !coverage.footprints().keySet().containsAll(groupsToMeasure(graph))) {
            return new Outcome<>(graph, List.of(Finding.warning("CODE-04", stored.get().location(),
                    "coverage is out of date and not used, run 'olli cover'")));
        }
        List<TraceRow> rows = graph.rows().stream()
                .map(row -> isApproved(row) ? row.withFootprint(footprint(row, coverage.footprints())) : row).toList();
        List<Finding> findings = new ArrayList<>();
        rows.forEach(row -> row.footprint().ifPresent(footprint -> checkUseCases(row, footprint, findings)));
        findings.addAll(orphanCode(rows, coverage.executable()));
        findings.addAll(SharedCode.conflicts(rows, coverage.executable(), specFindings));
        return new Outcome<>(graph.withCoverage(rows, SharedCode.in(rows, coverage.executable())), findings);
    }

    private static boolean isApproved(TraceRow row) {
        return row.spec().status() == SpecStatus.APPROVED;
    }

    private static Footprint footprint(TraceRow row, Map<String, Footprint> footprints) {
        return row.testGroups().stream().map(group -> footprints.get(group.name())).reduce(Footprint.NONE, Footprint::plus);
    }

    private static void checkUseCases(TraceRow row, Footprint footprint, List<Finding> findings) {
        if (row.testGroups().isEmpty()) {
            return;
        }
        for (CodeType useCase : row.useCases()) {
            if (!footprint.lines().files().contains(useCase.location().file())) {
                findings.add(Finding.warning("CODE-04", useCase.location(), "the tests of " + row.spec().id()
                        + " never run its use case " + useCase.name()).about(List.of(row.spec().id(), useCase.name())));
            }
        }
    }

    private static List<Finding> orphanCode(List<TraceRow> rows, CodeLines executable) {
        CodeLines run = rows.stream().flatMap(row -> row.footprint().stream()).map(Footprint::lines)
                .reduce(CodeLines.NONE, CodeLines::plus);
        CodeLines orphans = executable.minus(run);
        return orphans.files().stream().map(file -> Finding.hint("CODE-05",
                new SourceLocation(file, orphans.in(file).first()), "orphan code: no approved spec's tests run lines "
                        + String.join(", ", orphans.ranges(file, executable)))).toList();
    }
}
