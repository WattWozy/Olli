package dev.olli.domain.mutation;

import dev.olli.domain.finding.SourceLocation;
import dev.olli.domain.spec.SpecStatus;
import dev.olli.domain.trace.CodeType;
import dev.olli.domain.trace.TraceGraph;
import dev.olli.domain.trace.TraceRow;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

/** A use case whose tests have not passed the mutation gate (REL-01, TEST-06). @param reasons one per spec */
public record UngatedUseCase(String name, SourceLocation location, List<String> reasons) {

    /** A use case counts as gated if the tests of all its approved specs are, and it has at least one. */
    public static List<UngatedUseCase> in(TraceGraph graph) {
        return Stream.concat(graph.rows().stream().flatMap(row -> row.useCases().stream()), graph.orphanUseCases().stream())
                .distinct().map(useCase -> new UngatedUseCase(useCase.name(), useCase.location(), reasons(useCase, graph)))
                .filter(useCase -> !useCase.reasons().isEmpty()).toList();
    }

    private static List<String> reasons(CodeType useCase, TraceGraph graph) {
        List<TraceRow> approved = graph.rows().stream().filter(row -> row.useCases().contains(useCase))
                .filter(row -> row.spec().status() == SpecStatus.APPROVED).toList();
        if (approved.isEmpty()) {
            return List.of("no approved spec");
        }
        List<String> reasons = new ArrayList<>();
        for (TraceRow row : approved) {
            if (row.testGroups().isEmpty()) {
                reasons.add(row.spec().id() + ": no test group");
            } else if (row.mutation().isEmpty()) {
                reasons.add(row.spec().id() + ": no current mutation score");
            } else if (!row.mutation().get().accepted()) {
                reasons.add(row.spec().id() + ": its tests fail the gate");
            }
        }
        return reasons;
    }
}
