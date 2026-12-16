package dev.olli.domain.mutation;

import dev.olli.domain.finding.Finding;
import dev.olli.domain.finding.Outcome;
import dev.olli.domain.spec.SpecStatus;
import dev.olli.domain.trace.TestType;
import dev.olli.domain.trace.TraceGraph;
import dev.olli.domain.trace.TraceRow;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * Each approved spec's test group has to notice enough faults (TEST-06, ADR 0037).
 *
 * @param minimum percentage of faults to notice
 */
public record MutationGate(int minimum) {

    private static final int MAX = 100;

    public MutationGate {
        if (minimum < 0 || minimum > MAX) {
            throw new IllegalArgumentException("mutation.minimum-score has to be between 0 and 100, not " + minimum);
        }
    }

    public boolean accepts(MutationScore score) {
        return score.total() > 0 && score.percent() >= minimum;
    }

    public Outcome<TraceGraph> apply(TraceGraph graph, Optional<StoredMutations> stored) {
        if (stored.isEmpty()) {
            return new Outcome<>(graph, List.of());
        }
        Map<String, MutationScore> scores = stored.get().mutations().scores();
        if (!stored.get().upToDate() || !scores.keySet().containsAll(graph.groupsToMeasure())) {
            return new Outcome<>(graph, List.of(Finding.warning("TEST-06", stored.get().location(),
                    "mutation scores are out of date and not used, run 'olli mutate'")));
        }
        List<Finding> findings = new ArrayList<>();
        List<TraceRow> rows = graph.rows().stream()
                .map(row -> row.spec().status() == SpecStatus.APPROVED ? gated(row, scores, findings) : row).toList();
        return new Outcome<>(graph.withRows(rows), findings);
    }

    private TraceRow gated(TraceRow row, Map<String, MutationScore> scores, List<Finding> findings) {
        for (TestType group : row.testGroups()) {
            MutationScore score = scores.get(group.name());
            if (!accepts(score)) {
                findings.add(Finding.error("TEST-06", group.location(), problem(group.name(), score))
                        .about(List.of(group.name(), row.spec().id())));
            }
        }
        // Several groups for one spec are an error already, so there is no score to choose.
        return row.testGroups().size() == 1 ? row.withMutation(scores.get(row.testGroups().getFirst().name())) : row;
    }

    private String problem(String group, MutationScore score) {
        if (score.total() == 0) {
            return group + " runs no code that can be mutated, so its tests cannot be judged";
        }
        return "mutation score of " + group + " is " + score.percent() + "%, below " + minimum
                + "%: its tests do not notice "
                + score.survivors().stream().map(Mutant::toString).collect(Collectors.joining("; "));
    }
}
