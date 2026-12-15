package dev.olli.application;

import dev.olli.domain.finding.Finding;
import dev.olli.domain.finding.Severity;
import dev.olli.domain.trace.TraceGraph;
import java.util.List;

public record CheckReport(TraceGraph graph, List<Finding> findings) {

    public long errors() {
        return count(Severity.ERROR);
    }

    public long warnings() {
        return count(Severity.WARNING);
    }

    public long hints() {
        return count(Severity.HINT);
    }

    public boolean passed() {
        return errors() == 0;
    }

    private long count(Severity severity) {
        return findings.stream().filter(finding -> finding.severity() == severity).count();
    }
}
