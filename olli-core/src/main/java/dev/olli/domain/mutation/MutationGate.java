package dev.olli.domain.mutation;

import dev.olli.domain.finding.Finding;
import dev.olli.domain.finding.Outcome;
import dev.olli.domain.finding.SourceLocation;
import dev.olli.domain.mutation.Verdict.Allowed;
import dev.olli.domain.spec.SpecStatus;
import dev.olli.domain.trace.TestType;
import dev.olli.domain.trace.TraceGraph;
import dev.olli.domain.trace.TraceRow;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Judges the test group of each approved spec (TEST-06, ADR 0037). On lines only its own tests run, it has to notice
 * every fault, because nothing else will. On lines several specs' tests run, it has to notice a minimum share, and
 * every fault has to be noticed by at least one of them.
 *
 * @param sharedMinimum percentage of faults to notice on shared lines
 * @param equivalents   faults that no test can notice
 */
public record MutationGate(int sharedMinimum, List<EquivalentMutant> equivalents) {

    private static final int MAX = 100;

    public MutationGate {
        if (sharedMinimum < 0 || sharedMinimum > MAX) {
            throw new IllegalArgumentException(
                    "mutation.shared-minimum-score has to be between 0 and 100, not " + sharedMinimum);
        }
        equivalents = List.copyOf(equivalents);
    }

    /** @param scores of the test groups of all approved specs, since together they decide which lines are shared */
    public Judgement judge(Map<String, MutationScore> scores) {
        Map<SourceLocation, Integer> groupsByLine = new HashMap<>();
        scores.values().forEach(score -> score.all().map(MutationGate::line).distinct()
                .forEach(line -> groupsByLine.merge(line, 1, Integer::sum)));
        Set<SourceLocation> shared = groupsByLine.entrySet().stream().filter(line -> line.getValue() > 1)
                .map(Map.Entry::getKey).collect(Collectors.toSet());
        Set<String> noticed = scores.values().stream().flatMap(score -> score.killed().stream()).map(Mutant::id)
                .collect(Collectors.toSet());
        List<Mutant> unnoticed = new ArrayList<>(scores.values().stream().flatMap(score -> score.survivors().stream())
                .filter(mutant -> !noticed.contains(mutant.id())).distinct().toList());
        Map<String, String> reasons = new HashMap<>();
        List<EquivalentMutant> unused = new ArrayList<>();
        for (EquivalentMutant entry : equivalents) {
            unnoticed.stream().filter(entry::matches).findFirst().ifPresentOrElse(mutant -> {
                unnoticed.remove(mutant);
                reasons.put(mutant.id(), entry.reason());
            }, () -> unused.add(entry));
        }
        Map<String, Verdict> verdicts = new LinkedHashMap<>();
        scores.forEach((group, score) -> verdicts.put(group, judge(score, shared, unnoticed, reasons)));
        return new Judgement(verdicts, unused);
    }

    private static SourceLocation line(Mutant mutant) {
        return new SourceLocation(mutant.file(), mutant.line());
    }

    /** @param reasons why a fault is allowed, by its ID */
    private Verdict judge(MutationScore score, Set<SourceLocation> shared, List<Mutant> unnoticed,
                          Map<String, String> reasons) {
        List<Allowed> allowed = score.survivors().stream().filter(mutant -> reasons.containsKey(mutant.id()))
                .map(mutant -> new Allowed(mutant, reasons.get(mutant.id()))).toList();
        Map<Boolean, List<Mutant>> survivors = score.survivors().stream()
                .filter(mutant -> !reasons.containsKey(mutant.id()))
                .collect(Collectors.partitioningBy(mutant -> shared.contains(line(mutant))));
        List<Mutant> ownSurvivors = survivors.get(false);
        List<Mutant> sharedSurvivors = survivors.get(true);
        List<Mutant> missedByAll = sharedSurvivors.stream().filter(unnoticed::contains).toList();
        int killed = score.killed().size();
        int sharedKilled = (int) score.killed().stream().filter(mutant -> shared.contains(line(mutant))).count();
        int sharedTotal = sharedKilled + sharedSurvivors.size();
        boolean mutable = score.all().findAny().isPresent();
        return new Verdict(ownSurvivors, sharedSurvivors, missedByAll, allowed,
                killed, killed + ownSurvivors.size() + sharedSurvivors.size(), sharedKilled, sharedTotal,
                mutable && ownSurvivors.isEmpty() && missedByAll.isEmpty()
                        && Verdict.percent(sharedKilled, sharedTotal) >= sharedMinimum);
    }

    public Outcome<TraceGraph> apply(TraceGraph graph, Optional<StoredMutations> stored) {
        if (stored.isEmpty()) {
            return new Outcome<>(graph, List.of());
        }
        SourceLocation location = stored.get().location();
        Map<String, MutationScore> scores = stored.get().mutations().scores();
        List<String> groups = graph.groupsToMeasure();
        if (!stored.get().upToDate() || !scores.keySet().containsAll(groups)) {
            return new Outcome<>(graph, List.of(Finding.warning("TEST-06", location,
                    "mutation scores are out of date and not used, run 'olli mutate'")));
        }
        Map<String, MutationScore> current = new LinkedHashMap<>();
        groups.forEach(group -> current.put(group, scores.get(group)));
        Judgement judgement = judge(current);
        List<Finding> findings = new ArrayList<>();
        List<TraceRow> rows = graph.rows().stream().map(row -> row.spec().status() == SpecStatus.APPROVED
                ? gated(row, judgement.verdicts(), findings) : row).toList();
        findings.addAll(missedByAll(rows));
        judgement.unused().forEach(entry -> findings.add(Finding.warning("TEST-06", location,
                "mutation.equivalent-mutants in olli.yaml: " + entry + " matches no surviving fault, remove it")));
        return new Outcome<>(graph.withRows(rows), findings);
    }

    /** One finding per fault, at the code, since it is nobody's fault in particular. */
    private static List<Finding> missedByAll(List<TraceRow> rows) {
        Map<Mutant, List<TraceRow>> rowsByMutant = new LinkedHashMap<>();
        rows.forEach(row -> row.mutation().ifPresent(verdict -> verdict.unnoticed().forEach(mutant ->
                rowsByMutant.computeIfAbsent(mutant, key -> new ArrayList<>()).add(row))));
        List<Finding> findings = new ArrayList<>();
        rowsByMutant.forEach((mutant, found) -> findings.add(Finding.error("TEST-06", line(mutant),
                "no spec's tests notice this fault in shared code: " + mutant.change() + found.stream()
                        .map(row -> row.spec().id()).collect(Collectors.joining(", ", " (", ")")))
                .about(found.stream().flatMap(row ->
                        Stream.of(row.testGroups().getFirst().name(), row.spec().id())).toList())));
        return findings;
    }

    private TraceRow gated(TraceRow row, Map<String, Verdict> verdicts, List<Finding> findings) {
        for (TestType group : row.testGroups()) {
            problems(group.name(), row.spec().id(), verdicts.get(group.name())).forEach(problem -> findings.add(
                    Finding.error("TEST-06", group.location(), problem).about(List.of(group.name(), row.spec().id()))));
        }
        // Several groups for one spec are an error already, so there is no verdict to choose.
        return row.testGroups().size() == 1 ? row.withMutation(verdicts.get(row.testGroups().getFirst().name())) : row;
    }

    private List<String> problems(String group, String specId, Verdict verdict) {
        if (verdict.accepted()) {
            return List.of();
        }
        List<String> problems = new ArrayList<>();
        if (!verdict.ownSurvivors().isEmpty()) {
            problems.add(group + " does not notice faults in code that only " + specId + " covers: "
                    + list(verdict.ownSurvivors()));
        }
        if (verdict.sharedPercent() < sharedMinimum) {
            problems.add(group + " notices " + verdict.sharedPercent() + "% of the faults in code shared with other specs, "
                    + "below " + sharedMinimum + "%: " + list(verdict.sharedSurvivors()));
        }
        if (verdict.total() == 0 && verdict.allowed().isEmpty()) {
            problems.add(group + " runs no code that can be mutated, so its tests cannot be judged");
        }
        return problems;
    }

    private static String list(List<Mutant> mutants) {
        return mutants.stream().map(Mutant::toString).collect(Collectors.joining("; "));
    }
}
