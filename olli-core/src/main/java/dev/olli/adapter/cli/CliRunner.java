package dev.olli.adapter.cli;

import dev.olli.application.CheckProject;
import dev.olli.application.CheckReport;
import dev.olli.application.port.out.ReportSink;
import dev.olli.domain.trace.TraceRow;
import java.io.PrintStream;
import java.util.List;

/** Runs a command and turns its result into an exit code for CI. */
public final class CliRunner {

    public static final int OK = 0;
    public static final int FAILED = 1;
    public static final int PROBLEM = 2;

    private final CheckProject checkProject;
    private final ReportSink reports;
    private final PrintStream err;

    public CliRunner(CheckProject checkProject, ReportSink reports, PrintStream err) {
        this.checkProject = checkProject;
        this.reports = reports;
        this.err = err;
    }

    public int run(CliArguments arguments) {
        CheckReport report = checkProject.check();
        return switch (arguments.command()) {
            case CHECK -> {
                reports.check(report);
                yield report.passed() ? OK : FAILED;
            }
            case TRACE -> trace(report, arguments.query());
        };
    }

    private int trace(CheckReport report, String query) {
        if (!report.passed()) {
            err.println("The trace graph has errors and may be incomplete, run 'olli check'.");
        }
        List<TraceRow> rows = report.graph().find(query);
        reports.trace(rows);
        if (rows.isEmpty()) {
            err.println("nothing matches '" + query + "'");
            return FAILED;
        }
        return OK;
    }
}
