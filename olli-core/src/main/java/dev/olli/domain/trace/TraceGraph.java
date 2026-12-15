package dev.olli.domain.trace;

import java.util.List;

/** The declared links between specs, test groups and use cases (CORE-01, ADR 0010). */
public record TraceGraph(List<TraceRow> rows, List<TestType> technicalTests) {

    /** Rows matching a spec ID, or a simple or qualified class name (REL-01). */
    public List<TraceRow> find(String query) {
        return rows.stream().filter(row -> row.mentions(query)).toList();
    }
}
