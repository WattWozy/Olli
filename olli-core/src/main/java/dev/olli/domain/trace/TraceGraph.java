package dev.olli.domain.trace;

import java.util.List;

/**
 * The declared links between specs, test groups and use cases (CORE-01, ADR 0010), and the code they run (ADR 0032).
 *
 * @param orphanTests    test groups in no row, for whatever reason
 * @param orphanUseCases use cases in no row
 */
public record TraceGraph(List<TraceRow> rows, List<TestType> technicalTests, List<TestType> orphanTests,
                         List<CodeType> orphanUseCases) {

    public TraceGraph withRows(List<TraceRow> rows) {
        return new TraceGraph(rows, technicalTests, orphanTests, orphanUseCases);
    }

    /** Rows matching a spec ID, or a simple or qualified class name, including classes the tests run (REL-01). */
    public List<TraceRow> find(String query) {
        return rows.stream().filter(row -> row.mentions(query)).toList();
    }
}
