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
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;

/** TEST-06. */
class MutationGateTest {

    private static final SourceLocation TEST = new SourceLocation("T.java", 3);
    private static final Mutant SURVIVOR = new Mutant("Invoice.java", 29, "changed conditional boundary");

    private static Outcome<TraceGraph> apply(SpecStatus status, StoredMutations stored) {
        var spec = new Spec("INV-1", "T", "c", "o", status, "s",
                new BusinessLayer(List.of("g"), List.of("w"), List.of("t")), Optional.empty(), new SourceLocation("f", 1));
        var row = new TraceRow(spec, List.of(new TestType("a.T", TEST, Optional.of(List.of("INV-1")), Optional.empty(),
                List.of())), List.of());
        return new MutationGate(80).apply(new TraceGraph(List.of(row), List.of(), List.of(), List.of(), List.of()),
                Optional.ofNullable(stored));
    }

    private static StoredMutations scored(int killed, int total) {
        return new StoredMutations(new Mutations("hash", Map.of("a.T", new MutationScore(killed, total, List.of(SURVIVOR)))),
                new SourceLocation("mutation.json", 1), true);
    }

    @Test
    void aGroupThatReachesTheMinimumPassesAndShowsItsScore() {
        var outcome = apply(SpecStatus.APPROVED, scored(8, 10));

        assertThat(outcome.findings()).isEmpty();
        assertThat(outcome.value().rows().getFirst().mutation().orElseThrow().percent()).isEqualTo(80);
    }

    /** 79.9% is not 80%. */
    @Test
    void aGroupBelowTheMinimumFailsTheBuild() {
        assertThat(apply(SpecStatus.APPROVED, scored(799, 1000)).findings()).singleElement().satisfies(finding -> {
            assertThat(finding.severity()).isEqualTo(Severity.ERROR);
            assertThat(finding.requirement()).isEqualTo("TEST-06");
            assertThat(finding.location()).isEqualTo(TEST);
            assertThat(finding.message()).isEqualTo("mutation score of a.T is 79%, below 80%:"
                    + " its tests do not notice Invoice.java:29 changed conditional boundary");
            assertThat(finding.subjects()).containsExactly("a.T", "INV-1");
        });
    }

    @Test
    void aGroupWithNothingToMutateFails() {
        assertThat(apply(SpecStatus.APPROVED, scored(0, 0)).findings()).extracting(Finding::message).singleElement()
                .asString().contains("runs no code that can be mutated");
    }

    @Test
    void onlyApprovedSpecsAreGated() {
        assertThat(apply(SpecStatus.DRAFT, scored(0, 10)).findings()).isEmpty();
    }

    @Test
    void outdatedOrIncompleteScoresAreNotUsed() {
        var current = scored(1, 10);
        var outdated = new StoredMutations(current.mutations(), current.location(), false);
        var incomplete = new StoredMutations(new Mutations("hash", Map.of()), current.location(), true);

        for (StoredMutations stored : List.of(outdated, incomplete)) {
            var outcome = apply(SpecStatus.APPROVED, stored);
            assertThat(outcome.findings()).singleElement().satisfies(finding -> {
                assertThat(finding.severity()).isEqualTo(Severity.WARNING);
                assertThat(finding.message()).contains("out of date").contains("olli mutate");
            });
            assertThat(outcome.value().rows().getFirst().mutation()).isEmpty();
        }
        assertThat(apply(SpecStatus.APPROVED, null).findings()).isEmpty();
    }

    @Test
    void theMinimumIsAPercentage() {
        assertThatThrownBy(() -> new MutationGate(101)).hasMessageContaining("101");
        assertThatThrownBy(() -> new MutationGate(-1)).hasMessageContaining("-1");
    }
}
