package dev.olli.adapter.cli;

import dev.olli.application.CheckProject;
import dev.olli.application.CheckReport;
import dev.olli.application.CoverProject;
import dev.olli.application.CoverReport;
import dev.olli.application.port.out.ReportSink;
import dev.olli.domain.coverage.CoverageLinker;
import dev.olli.domain.trace.TraceRow;
import java.io.PrintStream;
import java.util.List;
import java.util.function.Supplier;

/** Runs a command and turns its result into an exit code for CI. */
public final class CliRunner {

    public static final int OK = 0;
    public static final int FAILED = 1;
    public static final int PROBLEM = 2;

    private final CheckProject checkProject;
    private final Supplier<CoverProject> coverProject;
    private final ReportSink reports;
    private final PrintStream err;

    /** @param coverProject created only when needed, because it needs configuration other commands do without */
    public CliRunner(CheckProject checkProject, Supplier<CoverProject> coverProject, ReportSink reports,
                     PrintStream err) {
        this.checkProject = checkProject;
        this.coverProject = coverProject;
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
            case COVER -> cover(report);
        };
    }

    private int cover(CheckReport report) {
        CoverProject measurement = coverProject.get();
        if (!report.passed()) {
            err.println("The trace graph has errors, run 'olli check' and fix them first.");
            return FAILED;
        }
        CoverReport result = measurement.cover(CoverageLinker.groupsToMeasure(report.graph()),
                group -> err.println("Running " + group));
        reports.cover(result);
        return result.passed() ? OK : FAILED;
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
