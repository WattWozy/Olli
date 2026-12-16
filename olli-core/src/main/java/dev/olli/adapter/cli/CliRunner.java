package dev.olli.adapter.cli;

import dev.olli.adapter.cli.CliArguments.Command;
import dev.olli.application.CheckProject;
import dev.olli.application.CheckReport;
import dev.olli.application.CoverProject;
import dev.olli.application.CoverReport;
import dev.olli.application.ModelRouter;
import dev.olli.application.MutateProject;
import dev.olli.application.MutationReport;
import dev.olli.application.RedFirst;
import dev.olli.application.RedReport;
import dev.olli.application.RoleStatus;
import dev.olli.application.port.out.ReportSink;
import dev.olli.domain.mutation.UngatedUseCase;
import dev.olli.domain.trace.TestType;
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
    private final Supplier<RedFirst> redFirst;
    private final Supplier<MutateProject> mutateProject;
    private final ModelRouter modelRouter;
    private final ReportSink reports;
    private final PrintStream err;

    /** Suppliers are used only when needed, because they need configuration other commands do without. */
    public CliRunner(CheckProject checkProject, Supplier<CoverProject> coverProject, Supplier<RedFirst> redFirst,
                     Supplier<MutateProject> mutateProject, ModelRouter modelRouter, ReportSink reports,
                     PrintStream err) {
        this.checkProject = checkProject;
        this.coverProject = coverProject;
        this.redFirst = redFirst;
        this.mutateProject = mutateProject;
        this.modelRouter = modelRouter;
        this.reports = reports;
        this.err = err;
    }

    public int run(CliArguments arguments) {
        if (arguments.command() == Command.MODELS) {
            return models();
        }
        CheckReport report = checkProject.check();
        return switch (arguments.command()) {
            case CHECK -> {
                reports.check(report);
                yield report.passed() ? OK : FAILED;
            }
            case TRACE -> trace(report, arguments.query());
            case COVER -> cover(report);
            case MUTATE -> mutate(report);
            case UNGATED -> {
                reports.ungated(UngatedUseCase.in(report.graph()));
                yield OK;
            }
            case RED -> red(report, arguments.query());
            case MODELS -> throw new IllegalStateException("handled above, it does not read the project");
        };
    }

    /** A role without a model is fine until something needs it. */
    private int models() {
        List<RoleStatus> roles = modelRouter.status();
        reports.models(roles);
        return roles.stream().allMatch(status -> status.problem().isEmpty()) ? OK : FAILED;
    }

    private int cover(CheckReport report) {
        CoverProject measurement = coverProject.get();
        if (hasBrokenLinks(report)) {
            return FAILED;
        }
        CoverReport result = measurement.cover(report.graph().groupsToMeasure(), this::announce);
        reports.cover(result);
        return result.passed() ? OK : FAILED;
    }

    private int mutate(CheckReport report) {
        MutateProject measurement = mutateProject.get();
        if (hasBrokenLinks(report)) {
            return FAILED;
        }
        MutationReport result = measurement.mutate(report.graph().groupsToMeasure(), this::announce);
        reports.mutate(result);
        return result.passed() ? OK : FAILED;
    }

    /** A low mutation score does not count, because measuring again is how it gets fixed. */
    private boolean hasBrokenLinks(CheckReport report) {
        boolean broken = report.findings().stream()
                .anyMatch(finding -> finding.isError() && !finding.requirement().equals("TEST-06"));
        if (broken) {
            err.println("The trace graph has errors, run 'olli check' and fix them first.");
        }
        return broken;
    }

    private void announce(String testGroup) {
        err.println("Running " + testGroup);
    }

    /** Does not need a graph without errors: a spec whose code is still missing is the normal case. */
    private int red(CheckReport report, String specId) {
        var row = report.graph().rows().stream().filter(found -> found.spec().id().equals(specId)).findFirst();
        if (row.isEmpty()) {
            err.println("no spec " + specId);
            return FAILED;
        }
        List<TestType> groups = row.get().testGroups();
        if (groups.size() != 1) {
            err.println(specId + " has " + groups.size() + " test groups, expected one");
            return FAILED;
        }
        RedReport result = redFirst.get().prove(groups.getFirst().name());
        reports.red(result);
        return result.red() ? OK : FAILED;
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
