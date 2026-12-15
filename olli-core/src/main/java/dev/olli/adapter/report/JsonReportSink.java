package dev.olli.adapter.report;

import dev.olli.application.CheckReport;
import dev.olli.application.port.out.ReportSink;
import dev.olli.domain.finding.Finding;
import dev.olli.domain.trace.CodeType;
import dev.olli.domain.trace.TestType;
import dev.olli.domain.trace.TraceRow;
import java.io.PrintStream;
import java.util.List;
import tools.jackson.databind.ObjectWriter;
import tools.jackson.databind.json.JsonMapper;

/** Machine-readable output. The records below are its format, kept apart from the domain model. */
public final class JsonReportSink implements ReportSink {

    record Check(boolean passed, List<Row> specs, List<Technical> technicalTests, List<Problem> findings) {
    }

    record Row(String id, String title, String status, String context, String owner, String source, String file,
               int line, List<String> testGroups, List<String> useCases) {
    }

    record Technical(String name, String reason) {
    }

    record Problem(String severity, String requirement, String file, int line, String message) {
    }

    private final ObjectWriter writer = JsonMapper.builder().build().writerWithDefaultPrettyPrinter();
    private final PrintStream out;

    public JsonReportSink(PrintStream out) {
        this.out = out;
    }

    @Override
    public void check(CheckReport report) {
        out.println(writer.writeValueAsString(new Check(report.passed(), rows(report.graph().rows()),
                report.graph().technicalTests().stream()
                        .map(test -> new Technical(test.name(), test.technicalReason().orElse(""))).toList(),
                report.findings().stream().map(JsonReportSink::problem).toList())));
    }

    @Override
    public void trace(List<TraceRow> rows) {
        out.println(writer.writeValueAsString(rows(rows)));
    }

    private static List<Row> rows(List<TraceRow> rows) {
        return rows.stream().map(row -> {
            var spec = row.spec();
            return new Row(spec.id(), spec.title(), spec.status().label(), spec.context(), spec.owner(), spec.source(),
                    spec.location().file(), spec.location().line(),
                    row.testGroups().stream().map(TestType::name).toList(),
                    row.useCases().stream().map(CodeType::name).toList());
        }).toList();
    }

    private static Problem problem(Finding finding) {
        return new Problem(finding.severity().name(), finding.requirement(), finding.location().file(),
                finding.location().line(), finding.message());
    }
}
