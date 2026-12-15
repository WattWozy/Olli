package dev.olli.application;

import dev.olli.domain.finding.Finding;
import dev.olli.domain.trace.TraceGraph;
import java.util.List;

public record CheckReport(TraceGraph graph, List<Finding> findings) {

    public long errors() {
        return findings.stream().filter(Finding::isError).count();
    }

    public long warnings() {
        return findings.size() - errors();
    }

    public boolean passed() {
        return errors() == 0;
    }
}
