package dev.olli.domain.trace;

import dev.olli.domain.coverage.SharedCode;
import java.util.List;

/**
 * The declared links between specs, test groups and use cases (CORE-01, ADR 0010), and the code they run (ADR 0032).
 *
 * @param orphanTests    test groups in no row, for whatever reason
 * @param orphanUseCases use cases in no row
 * @param sharedCode     code run by the tests of several specs, empty if coverage is not known
 */
public record TraceGraph(List<TraceRow> rows, List<TestType> technicalTests, List<TestType> orphanTests,
                         List<CodeType> orphanUseCases, List<SharedCode> sharedCode) {

    public TraceGraph withCoverage(List<TraceRow> rows, List<SharedCode> sharedCode) {
        return new TraceGraph(rows, technicalTests, orphanTests, orphanUseCases, sharedCode);
    }

    /** Rows matching a spec ID, or a simple or qualified class name, including classes and interfaces the tests touch (REL-01). */
    public List<TraceRow> find(String query) {
        return rows.stream().filter(row -> row.mentions(query)).toList();
    }
}
