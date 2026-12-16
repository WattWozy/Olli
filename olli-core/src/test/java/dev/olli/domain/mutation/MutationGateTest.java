package dev.olli.domain.mutation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.olli.domain.finding.Finding;
import dev.olli.domain.finding.Outcome;
import dev.olli.domain.finding.Severity;
import dev.olli.domain.finding.SourceLocation;
import dev.olli.domain.spec.BusinessLayer;
import dev.olli.domain.spec.Spec;
import dev.olli.domain.spec.SpecStatus;
import dev.olli.domain.trace.TestType;
import dev.olli.domain.trace.TraceGraph;
import dev.olli.domain.trace.TraceRow;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/** TEST-06. Line 1 is run by one group only, unless a test says otherwise. */
class MutationGateTest {

    private static final SourceLocation TEST = new SourceLocation("T.java", 3);
    private static final MutationGate GATE = new MutationGate(80, List.of());
    private static final EquivalentMutant ALLOWED =
            new EquivalentMutant("shop.Invoice", "code 1", "negated conditional", "both branches do the same");

    private static Mutant on(int line) {
        return new Mutant("src/shop/Invoice.java", line, "negated conditional", "code " + line);
    }

    private static List<Mutant> times(int count, int line) {
        return Collections.nCopies(count, on(line));
    }

    private static MutationScore score(List<Mutant> killed, List<Mutant> survivors) {
        return new MutationScore(killed, survivors);
    }

    private static TraceRow row(String id, SpecStatus status, String group) {
        var spec = new Spec(id, "T", "c", "o", status, "s",
                new BusinessLayer(List.of("g"), List.of("w"), List.of("t")), Optional.empty(), new SourceLocation("f", 1));
        return new TraceRow(spec, List.of(new TestType(group, TEST, Optional.of(List.of(id)), Optional.empty(), List.of())),
                List.of());
    }

    private static Outcome<TraceGraph> apply(MutationGate gate, StoredMutations stored, TraceRow... rows) {
        return gate.apply(new TraceGraph(List.of(rows), List.of(), List.of(), List.of(), List.of()), Optional.ofNullable(stored));
    }

    private static StoredMutations stored(Map<String, MutationScore> scores) {
        return new StoredMutations(new Mutations("hash", scores), new SourceLocation("mutation.json", 1), true);
    }

    /** One approved spec, so it alone runs every line. */
    private static Outcome<TraceGraph> alone(MutationGate gate, MutationScore score) {
        return apply(gate, stored(Map.of("a.T", score)), row("INV-1", SpecStatus.APPROVED, "a.T"));
    }

    /** Two approved specs that both run line 2. The second one notices everything. */
    private static Outcome<TraceGraph> shared(MutationScore score) {
        Map<String, MutationScore> scores = new LinkedHashMap<>();
        scores.put("a.T", score);
        scores.put("a.U", score(times(10, 2), List.of()));
        return apply(GATE, stored(scores), row("INV-1", SpecStatus.APPROVED, "a.T"), row("INV-2", SpecStatus.APPROVED, "a.U"));
    }

    @Test
    void aGroupThatNoticesEverythingPasses() {
        var outcome = alone(GATE, score(times(3, 1), List.of()));

        assertThat(outcome.findings()).isEmpty();
        assertThat(outcome.value().rows().getFirst().mutation()).hasValueSatisfying(verdict -> {
            assertThat(verdict.accepted()).isTrue();
            assertThat(verdict.percent()).isEqualTo(100);
        });
    }

    /** 99% is not enough where no other spec's tests could notice. */
    @Test
    void oneSurvivorOnALineOfOneSpecFails() {
        var outcome = alone(GATE, score(times(99, 1), times(1, 1)));

        assertThat(outcome.findings()).singleElement().satisfies(finding -> {
            assertThat(finding.severity()).isEqualTo(Severity.ERROR);
            assertThat(finding.requirement()).isEqualTo("TEST-06");
            assertThat(finding.location()).isEqualTo(TEST);
            assertThat(finding.message()).isEqualTo("a.T does not notice faults in code that only INV-1 covers: "
                    + "src/shop/Invoice.java:1 negated conditional");
            assertThat(finding.subjects()).containsExactly("a.T", "INV-1");
        });
        assertThat(outcome.value().rows().getFirst().mutation().orElseThrow().accepted()).isFalse();
    }

    @Test
    void sharedLinesNeedTheMinimum() {
        assertThat(shared(score(times(4, 2), times(1, 2))).findings()).isEmpty();
        assertThat(shared(score(times(799, 2), times(201, 2))).findings()).singleElement().satisfies(finding -> {
            assertThat(finding.severity()).isEqualTo(Severity.ERROR);
            assertThat(finding.message()).startsWith("a.T notices 79% of the faults in code shared with other specs, "
                    + "below 80%: src/shop/Invoice.java:2 negated conditional");
        });
    }

    /** Killed faults on shared lines must not hide survivors elsewhere, and the other way round. */
    @Test
    void bothRulesApplyToTheirOwnLines() {
        var findings = shared(score(Stream.concat(times(50, 1).stream(), times(1, 2).stream()).toList(),
                List.of(on(1), on(2)))).findings();

        assertThat(findings).extracting(Finding::message).hasSize(2)
                .anyMatch(message -> message.contains("only INV-1 covers")).anyMatch(message -> message.contains("50%"));
    }

    /** A draft's tests are not judged, so they do not make a line shared either. */
    @Test
    void onlyApprovedSpecsCount() {
        var outcome = apply(GATE, stored(Map.of("a.T", score(times(9, 1), times(1, 1)), "a.D", score(times(1, 1), times(5, 1)))),
                row("INV-1", SpecStatus.APPROVED, "a.T"), row("INV-2", SpecStatus.DRAFT, "a.D"));

        assertThat(outcome.findings()).extracting(Finding::message).singleElement().asString().contains("only INV-1 covers");
    }

    @Test
    void anAllowedEquivalentMutantDoesNotCountAndIsShown() {
        var outcome = alone(new MutationGate(80, List.of(ALLOWED)), score(times(1, 1), times(1, 1)));

        assertThat(outcome.findings()).isEmpty();
        var verdict = outcome.value().rows().getFirst().mutation().orElseThrow();
        assertThat(verdict.percent()).isEqualTo(100);
        assertThat(verdict.allowed()).singleElement().satisfies(allowed -> {
            assertThat(allowed.mutant()).isEqualTo(on(1));
            assertThat(allowed.reason()).isEqualTo("both branches do the same");
        });
    }

    /** Otherwise one reason could excuse every similar fault on the line. */
    @Test
    void eachEntryAllowsOneMutant() {
        var score = score(List.of(), times(2, 1));

        assertThat(alone(new MutationGate(80, List.of(ALLOWED)), score).findings()).hasSize(1);
        assertThat(alone(new MutationGate(80, List.of(ALLOWED, ALLOWED)), score).findings()).isEmpty();
    }

    @Test
    void anEntryAppliesToEveryGroupThatRunsTheLine() {
        Map<String, MutationScore> scores = Map.of("a.T", score(List.of(), times(1, 1)), "a.U", score(List.of(), times(1, 1)));

        assertThat(apply(new MutationGate(80, List.of(ALLOWED)), stored(scores), row("INV-1", SpecStatus.APPROVED, "a.T"),
                row("INV-2", SpecStatus.APPROVED, "a.U")).findings()).isEmpty();
    }

    /** When the line changes or a test starts to notice the fault, the reason is void. */
    @Test
    void warnsAboutAnEntryThatMatchesNothing() {
        var other = new EquivalentMutant("shop.Invoice", "changed code", "negated conditional", "r");
        var outcome = alone(new MutationGate(80, List.of(other)), score(times(1, 1), times(1, 1)));

        assertThat(outcome.findings()).filteredOn(finding -> finding.severity() == Severity.WARNING).singleElement()
                .satisfies(finding -> assertThat(finding.message()).contains("matches no surviving fault").contains("changed code"));
        assertThat(outcome.findings()).filteredOn(Finding::isError).hasSize(1);
    }

    @Test
    void aGroupWithNothingToMutateFails() {
        assertThat(alone(GATE, score(List.of(), List.of())).findings()).extracting(Finding::message).singleElement()
                .asString().contains("runs no code that can be mutated");
    }

    @Test
    void outdatedOrIncompleteScoresAreNotUsed() {
        var current = stored(Map.of("a.T", score(List.of(), times(1, 1))));
        var outdated = new StoredMutations(current.mutations(), current.location(), false);

        for (StoredMutations unusable : List.of(outdated, stored(Map.of()))) {
            var outcome = apply(GATE, unusable, row("INV-1", SpecStatus.APPROVED, "a.T"));
            assertThat(outcome.findings()).singleElement().satisfies(finding -> {
                assertThat(finding.severity()).isEqualTo(Severity.WARNING);
                assertThat(finding.message()).contains("out of date").contains("olli mutate");
            });
            assertThat(outcome.value().rows().getFirst().mutation()).isEmpty();
        }
        assertThat(apply(GATE, null, row("INV-1", SpecStatus.APPROVED, "a.T")).findings()).isEmpty();
    }

    @Test
    void rejectsAnInvalidMinimumAndEntriesWithoutAReason() {
        assertThatThrownBy(() -> new MutationGate(101, List.of())).hasMessageContaining("101");
        assertThatThrownBy(() -> new MutationGate(-1, List.of())).hasMessageContaining("-1");
        assertThatThrownBy(() -> new EquivalentMutant("A", "x", "y", " ")).hasMessageContaining("reason");
        assertThatThrownBy(() -> new EquivalentMutant("A", null, "y", "r")).hasMessageContaining("code");
    }
}
