package dev.olli.adapter.report;

import dev.olli.application.CheckReport;
import dev.olli.application.CoverReport;
import dev.olli.application.MutationReport;
import dev.olli.application.RedReport;
import dev.olli.application.port.out.ReportSink;
import dev.olli.domain.finding.Finding;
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
            row.mutation().ifPresent(score -> out.println(
                    "  mutation  " + score.percent() + "% (" + score.killed() + " of " + score.total() + ")"));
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
        report.scores().forEach((group, score) -> {
            out.println((report.gate().accepts(score) ? "OK      " : "FAILED  ") + score.percent() + "% " + group
                    + " notices " + score.killed() + " of " + count(score.total(), "fault"));
            score.survivors().forEach(mutant -> out.println("  not noticed: " + mutant));
        });
        out.println((report.passed() ? "OK: " : "FAILED: ") + "minimum score " + report.gate().minimum() + "%"
                + (report.problems().isEmpty() ? "" : ", no scores were saved"));
    }

    private static long distinctUseCases(List<TraceRow> rows) {
        return rows.stream().flatMap(row -> row.useCases().stream()).map(CodeType::name).distinct().count();
    }

    private static String count(long number, String noun) {
        return number + " " + noun + (number == 1 ? "" : "s");
    }
}
