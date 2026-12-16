package dev.olli.adapter.report;

import dev.olli.application.CheckReport;
import dev.olli.application.CoverReport;
import dev.olli.application.ModelRoute;
import dev.olli.application.MutationReport;
import dev.olli.application.RedReport;
import dev.olli.application.RoleStatus;
import dev.olli.application.port.out.ReportSink;
import dev.olli.domain.coverage.Footprint;
import dev.olli.domain.finding.Finding;
import dev.olli.domain.mutation.Mutant;
import dev.olli.domain.mutation.UngatedUseCase;
import dev.olli.domain.mutation.Verdict;
import dev.olli.domain.mutation.Verdict.Allowed;
import dev.olli.domain.trace.CodeType;
import dev.olli.domain.trace.TestType;
import dev.olli.domain.trace.TraceRow;
import java.io.PrintStream;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import tools.jackson.databind.ObjectWriter;
import tools.jackson.databind.json.JsonMapper;

/** Machine-readable output. The records below are its format, kept apart from the domain model. */
public final class JsonReportSink implements ReportSink {

    record Check(boolean passed, List<Row> specs, List<Technical> technicalTests, List<Shared> sharedCode,
                 List<Equivalent> equivalentMutants, List<Problem> findings) {
    }

    record Shared(String file, List<String> lines, List<String> specs) {
    }

    record Row(String id, String title, String status, String context, String owner, String source, String file,
               int line, List<String> testGroups, List<String> useCases, List<Covered> footprint,
               Collection<String> interfaces, Integer mutationScore, Boolean mutationGated) {
    }

    /** The code a spec's tests run in one file; the whole list is null if it is not known, like the interfaces and the score. */
    record Covered(String file, Collection<Integer> lines) {
    }

    record Mutate(boolean passed, int sharedMinimum, List<Scored> testGroups, Map<String, String> problems) {
    }

    record Scored(String name, boolean accepted, int score, int killed, int total, List<Survivor> survivors,
                  List<Equivalent> equivalentMutants) {
    }

    /** @param shared whether other specs' tests run the line too */
    record Survivor(String file, int line, String change, boolean shared, boolean noticedByOthers) {
    }

    record Equivalent(String file, int line, String change, String reason) {
    }

    record Role(String role, String provider, String model, boolean ready, String problem) {
    }

    record Ungated(String name, String file, int line, List<String> reasons) {
    }

    record Red(boolean red, String testGroup, String outcome, String details) {
    }

    record Cover(boolean passed, int testGroups, Map<String, String> problems) {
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
                report.graph().sharedCode().stream()
                        .map(shared -> new Shared(shared.file(), shared.lines(), shared.specIds())).toList(),
                report.graph().rows().stream().flatMap(row -> row.mutation().stream())
                        .flatMap(verdict -> verdict.allowed().stream()).distinct().map(JsonReportSink::equivalent).toList(),
                report.findings().stream().map(JsonReportSink::problem).toList())));
    }

    @Override
    public void trace(List<TraceRow> rows) {
        out.println(writer.writeValueAsString(rows(rows)));
    }

    @Override
    public void cover(CoverReport report) {
        out.println(writer.writeValueAsString(new Cover(report.passed(), report.testGroups(), report.problems())));
    }

    @Override
    public void red(RedReport report) {
        out.println(writer.writeValueAsString(
                new Red(report.red(), report.testGroup(), report.outcome().name(), report.details())));
    }

    @Override
    public void mutate(MutationReport report) {
        List<Scored> groups = report.judgement().verdicts().entrySet().stream().map(entry -> {
            Verdict verdict = entry.getValue();
            return new Scored(entry.getKey(), verdict.accepted(), verdict.percent(), verdict.killed(), verdict.total(),
                    Stream.concat(verdict.ownSurvivors().stream().map(mutant -> survivor(mutant, false, false)),
                            verdict.sharedSurvivors().stream().map(mutant ->
                                    survivor(mutant, true, !verdict.unnoticed().contains(mutant)))).toList(),
                    verdict.allowed().stream().map(JsonReportSink::equivalent).toList());
        }).toList();
        out.println(writer.writeValueAsString(
                new Mutate(report.passed(), report.sharedMinimum(), groups, report.problems())));
    }

    private static Survivor survivor(Mutant mutant, boolean shared, boolean noticed) {
        return new Survivor(mutant.file(), mutant.line(), mutant.change(), shared, noticed);
    }

    private static Equivalent equivalent(Allowed allowed) {
        Mutant mutant = allowed.mutant();
        return new Equivalent(mutant.file(), mutant.line(), mutant.change(), allowed.reason());
    }

    @Override
    public void models(List<RoleStatus> roles) {
        out.println(writer.writeValueAsString(roles.stream().map(status -> new Role(status.roleName(),
                status.route().map(ModelRoute::provider).orElse(null), status.route().map(ModelRoute::model).orElse(null),
                status.ready(), status.problem().orElse(null))).toList()));
    }

    @Override
    public void ungated(List<UngatedUseCase> useCases) {
        out.println(writer.writeValueAsString(useCases.stream().map(useCase -> new Ungated(useCase.name(),
                useCase.location().file(), useCase.location().line(), useCase.reasons())).toList()));
    }

    private static List<Row> rows(List<TraceRow> rows) {
        return rows.stream().map(row -> {
            var spec = row.spec();
            return new Row(spec.id(), spec.title(), spec.status().label(), spec.context(), spec.owner(), spec.source(),
                    spec.location().file(), spec.location().line(),
                    row.testGroups().stream().map(TestType::name).toList(),
                    row.useCases().stream().map(CodeType::name).toList(),
                    row.footprint().map(Footprint::lines).map(lines -> lines.files().stream()
                            .map(file -> new Covered(file, lines.in(file))).toList()).orElse(null),
                    row.footprint().map(Footprint::interfaces).orElse(null),
                    row.mutation().map(Verdict::percent).orElse(null),
                    row.mutation().map(Verdict::accepted).orElse(null));
        }).toList();
    }

    private static Problem problem(Finding finding) {
        return new Problem(finding.severity().name(), finding.requirement(), finding.location().file(),
                finding.location().line(), finding.message());
    }
}
