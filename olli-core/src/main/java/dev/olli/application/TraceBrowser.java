package dev.olli.application;

import dev.olli.application.port.in.BrowseTrace;
import dev.olli.application.port.in.CheckStatus;
import dev.olli.application.port.in.CheckStatus.Group;
import dev.olli.application.port.in.CheckStatus.Group.Kind;
import dev.olli.application.port.in.CheckStatus.Problem;
import dev.olli.application.port.in.TraceQuery;
import dev.olli.application.port.in.TraceView;
import dev.olli.application.port.out.SourceText;
import dev.olli.application.port.out.StepLinks;
import dev.olli.domain.finding.Finding;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/** Answers questions about the last project state that was read. */
public final class TraceBrowser implements BrowseTrace {

    private final CheckProject checkProject;
    private final SourceText sourceText;
    private final StepLinks stepLinks;
    private volatile TraceIndex index;

    public TraceBrowser(CheckProject checkProject, SourceText sourceText, StepLinks stepLinks) {
        this.checkProject = checkProject;
        this.sourceText = sourceText;
        this.stepLinks = stepLinks;
        refresh();
    }

    @Override
    public void refresh() {
        index = new TraceIndex(checkProject.check(), sourceText, stepLinks);
    }

    @Override
    public TraceView browse(TraceQuery query) {
        return index.browse(query);
    }

    @Override
    public CheckStatus status() {
        TraceIndex current = index;
        CheckReport report = current.report();
        List<Group> groups = new ArrayList<>();
        for (Kind kind : Kind.values()) {
            List<Problem> problems = report.findings().stream().filter(finding -> kindOf(finding) == kind)
                    .map(finding -> problem(finding, current)).toList();
            if (!problems.isEmpty()) {
                groups.add(new Group(kind, problems));
            }
        }
        return new CheckStatus(report.passed(), report.errors(), report.warnings(), report.hints(), groups);
    }

    private static Kind kindOf(Finding finding) {
        return switch (finding.requirement()) {
            case "SPEC-05" -> Kind.CONTRADICTIONS;
            case "TEST-01", "CODE-01", "REL-03" -> Kind.ORPHANS;
            default -> Kind.OTHER;
        };
    }

    private static Problem problem(Finding finding, TraceIndex index) {
        return new Problem(finding.severity().name(), finding.requirement(), finding.location().toString(),
                finding.message(), finding.subjects().stream().map(index::find).filter(Objects::nonNull).toList());
    }
}
