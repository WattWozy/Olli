package dev.olli.application;

import dev.olli.domain.finding.Finding;
import dev.olli.domain.finding.Severity;
import dev.olli.domain.glossary.Glossary;
import dev.olli.domain.trace.TraceGraph;
import java.util.List;
import java.util.Map;

public record CheckReport(TraceGraph graph, Map<String, Glossary> glossaries, List<Finding> findings) {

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
