package dev.olli.adapter.report;

import dev.olli.application.CheckReport;
import dev.olli.application.CoverReport;
import dev.olli.application.MutationReport;
import dev.olli.application.RedReport;
import dev.olli.application.RoleStatus;
import dev.olli.application.port.out.ReportSink;
import dev.olli.domain.finding.Finding;
import dev.olli.domain.mutation.UngatedUseCase;
import dev.olli.domain.mutation.Verdict.Allowed;
import dev.olli.domain.trace.CodeType;
import dev.olli.domain.trace.TestType;
import dev.olli.domain.trace.TraceRow;
import java.io.PrintStream;
import java.util.List;
import java.util.stream.Stream;

public final class ConsoleReportSink implements ReportSink {

    private final PrintStream out;

    public ConsoleReportSink(PrintStream out) {
        this.out = out;
    }

    @Override
    public void check(CheckReport report) {
        List<TraceRow> rows = report.graph().rows();
        out.println(String.join(", ",
                count(rows.size(), "spec"),
                count(rows.stream().mapToInt(row -> row.testGroups().size()).sum(), "test group"),
                count(distinctUseCases(rows), "use case")));
        for (Finding finding : report.findings()) {
            out.printf("%-7s %s [%s] %s%n",
                    finding.severity(), finding.location(), finding.requirement(), finding.message());
        }
        List<TestType> technical = report.graph().technicalTests();
        if (!technical.isEmpty()) {
            out.println("Technical tests without a spec:");
            technical.forEach(test -> out.println("  " + test.name() + ": " + test.technicalReason().orElse("")));
        }
        if (!report.graph().sharedCode().isEmpty()) {
            out.println("Code shared by specs:");
            report.graph().sharedCode().forEach(shared -> out.println("  " + shared.file() + " lines "
                    + String.join(", ", shared.lines()) + ": " + String.join(", ", shared.specIds())));
        }
        List<Allowed> allowed = rows.stream().flatMap(row -> row.mutation().stream())
                .flatMap(verdict -> verdict.allowed().stream()).distinct().toList();
        if (!allowed.isEmpty()) {
            out.println("Faults allowed as equivalent:");
            allowed.forEach(found -> out.println("  " + found.mutant() + ": " + found.reason()));
        }
        out.println((report.passed() ? "OK: " : "FAILED: ")
                + count(report.errors(), "error") + ", " + count(report.warnings(), "warning")
                + ", " + count(report.hints(), "hint"));
    }

    @Override
    public void trace(List<TraceRow> rows) {
        for (TraceRow row : rows) {
            out.printf("%s [%s] %s%n", row.spec().id(), row.spec().status().label(), row.spec().title());
            out.println("  spec      " + row.spec().location());
            Stream.concat(
                    row.testGroups().stream().map(test -> "  test      " + test.name() + " (" + test.location() + ")"),
                    row.useCases().stream().map(code -> "  use case  " + code.name() + " (" + code.location() + ")"))
                    .forEach(out::println);
            row.footprint().ifPresent(footprint -> {
                footprint.lines().files().forEach(file -> out.println(
                        "  runs      " + file + " (" + count(footprint.lines().in(file).size(), "line") + ")"));
                footprint.interfaces().forEach(name -> out.println("  touches   " + name));
            });
            row.mutation().ifPresent(verdict -> out.println("  mutation  " + verdict.percent() + "% (" + verdict.killed()
                    + " of " + verdict.total() + "), " + (verdict.accepted() ? "accepted" : "rejected")));
        }
    }

    @Override
    public void cover(CoverReport report) {
        report.problems().forEach((group, problem) -> {
            out.println("FAILED  " + group);
            problem.lines().forEach(line -> out.println("  " + line));
        });
        out.println(report.passed() ? "OK: " + count(report.testGroups(), "test group") + " measured"
                : "FAILED: " + report.problems().size() + " of " + count(report.testGroups(), "test group")
                        + ", no coverage was saved");
    }

    @Override
    public void red(RedReport report) {
        report.details().lines().forEach(line -> out.println("  " + line));
        out.println(switch (report.outcome()) {
            case FAILED -> "OK: " + report.testGroup() + " is red. Check above that it fails for the right reason.";
            case PASSED -> "REJECTED: " + report.testGroup()
                    + " passes against the current code, so it asks for nothing new";
            case NOT_RUN -> "REJECTED: " + report.testGroup() + " did not run, so it is not red";
        });
    }

    @Override
    public void mutate(MutationReport report) {
        report.problems().forEach((group, problem) -> {
            out.println("FAILED  " + group);
            problem.lines().forEach(line -> out.println("  " + line));
        });
        report.judgement().verdicts().forEach((group, verdict) -> {
            out.println((verdict.accepted() ? "OK      " : "FAILED  ") + group
                    + " notices " + verdict.killed() + " of " + count(verdict.total(), "fault"));
            verdict.ownSurvivors().forEach(mutant ->
                    out.println("  not noticed: " + mutant + " (only this spec's tests run the line)"));
            if (verdict.sharedTotal() > 0) {
                out.println("  shared lines: " + verdict.sharedPercent() + "%, minimum " + report.sharedMinimum() + "%");
            }
            verdict.sharedSurvivors().stream().filter(mutant -> !verdict.unnoticed().contains(mutant))
                    .forEach(mutant -> out.println("  not noticed: " + mutant + " (shared line, another spec's tests notice it)"));
            verdict.unnoticed().forEach(mutant -> out.println("  noticed by no spec's tests: " + mutant));
            verdict.allowed().forEach(allowed ->
                    out.println("  allowed as equivalent: " + allowed.mutant() + ": " + allowed.reason()));
        });
        report.judgement().unused().forEach(entry ->
                out.println("Allowed as equivalent but matches no surviving fault, remove it: " + entry));
        out.println((report.passed() ? "OK" : "FAILED")
                + (report.problems().isEmpty() ? "" : ": no scores were saved"));
    }

    @Override
    public void models(List<RoleStatus> roles) {
        for (RoleStatus status : roles) {
            String model = status.route().map(route -> route.provider() + "  " + route.model()).orElse("not configured");
            out.printf("%-7s %-16s  %s%n", status.ready() ? "OK" : status.route().isPresent() ? "PROBLEM" : "-",
                    status.roleName(), model);
            status.problem().ifPresent(problem -> out.println("        " + problem));
        }
    }

    @Override
    public void ungated(List<UngatedUseCase> useCases) {
        if (useCases.isEmpty()) {
            out.println("OK: every use case has mutation-gated tests");
        }
        useCases.forEach(useCase -> {
            out.println(useCase.name() + " (" + useCase.location() + ")");
            useCase.reasons().forEach(reason -> out.println("  " + reason));
        });
    }

    private static long distinctUseCases(List<TraceRow> rows) {
        return rows.stream().flatMap(row -> row.useCases().stream()).map(CodeType::name).distinct().count();
    }

    private static String count(long number, String noun) {
        return number + " " + noun + (number == 1 ? "" : "s");
    }
}
