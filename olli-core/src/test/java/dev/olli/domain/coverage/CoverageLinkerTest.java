package dev.olli.domain.coverage;

import static org.assertj.core.api.Assertions.assertThat;

import dev.olli.domain.finding.Finding;
import dev.olli.domain.finding.Outcome;
import dev.olli.domain.finding.Severity;
import dev.olli.domain.finding.SourceLocation;
import dev.olli.domain.spec.BusinessLayer;
import dev.olli.domain.spec.Spec;
import dev.olli.domain.spec.SpecStatus;
import dev.olli.domain.trace.CodeType;
import dev.olli.domain.trace.CodeType.Kind;
import dev.olli.domain.trace.TestCase;
import dev.olli.domain.trace.TestType;
import dev.olli.domain.trace.TraceGraph;
import dev.olli.domain.trace.TraceRow;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.Test;

/** Derived mapping and orphan code (CODE-04, CODE-05). */
class CoverageLinkerTest {

    private static final SourceLocation STORE = new SourceLocation("coverage.json", 1);
    private static final CodeLines EXECUTABLE = lines(Map.of("Billing.java", Set.of(5, 6), "Invoice.java", Set.of(2, 3)));

    private static CodeLines lines(Map<String, Set<Integer>> byFile) {
        return new CodeLines(byFile);
    }

    private static TraceRow row(String id, SpecStatus status, String test) {
        var spec = new Spec(id, "T", "c", "o", status, "s",
                new BusinessLayer(List.of("g"), List.of("w"), List.of("t")), Optional.empty(), new SourceLocation("f", 1));
        return new TraceRow(spec,
                List.of(new TestType(test, new SourceLocation("T.java", 1), Optional.of(List.of(id)), Optional.empty(),
                        List.of(new TestCase("t", 1, true)))),
                List.of(new CodeType("Billing", new SourceLocation("Billing.java", 4), Optional.of(List.of(id)), true,
                        Kind.CLASS, List.of(), List.of())));
    }

    private static Outcome<TraceGraph> link(StoredCoverage coverage, TraceRow... rows) {
        return CoverageLinker.link(new TraceGraph(List.of(rows), List.of(), List.of(), List.of(), List.of()), Optional.ofNullable(coverage),
                List.of());
    }

    private static StoredCoverage coverage(boolean upToDate, Map<String, CodeLines> footprints) {
        Map<String, Footprint> measured = new HashMap<>();
        footprints.forEach((group, lines) -> measured.put(group, new Footprint(lines, Set.of("shop.Orders"))));
        return new StoredCoverage(new Coverage("hash", EXECUTABLE, measured), STORE, upToDate);
    }

    @Test
    void theLinesATestGroupRunsBecomeTheFootprintOfItsSpec() {
        var outcome = link(coverage(true, Map.of("a.T", EXECUTABLE)), row("INV-1", SpecStatus.APPROVED, "a.T"));

        assertThat(outcome.findings()).isEmpty();
        assertThat(outcome.value().rows().getFirst().footprint())
                .hasValueSatisfying(footprint -> assertThat(footprint.lines()).isEqualTo(EXECUTABLE));
        assertThat(outcome.value().find("Invoice")).hasSize(1);
        assertThat(outcome.value().find("Order")).isEmpty();
        assertThat(outcome.value().find("Orders")).as("an interface the code uses").hasSize(1);
        assertThat(outcome.value().find("shop.Orders")).hasSize(1);
    }

    @Test
    void withoutCoverageNothingIsClaimed() {
        var outcome = link(null, row("INV-1", SpecStatus.APPROVED, "a.T"));

        assertThat(outcome.findings()).isEmpty();
        assertThat(outcome.value().rows().getFirst().footprint()).isEmpty();
    }

    @Test
    void outdatedCoverageIsNotUsed() {
        var outcome = link(coverage(false, Map.of("a.T", EXECUTABLE)), row("INV-1", SpecStatus.APPROVED, "a.T"));

        assertThat(outcome.findings()).singleElement().satisfies(finding -> {
            assertThat(finding.severity()).isEqualTo(Severity.WARNING);
            assertThat(finding.message()).contains("out of date").contains("olli cover");
        });
        assertThat(outcome.value().rows().getFirst().footprint()).isEmpty();
    }

    /** Approving a spec changes no source, but its tests have not been run yet. */
    @Test
    void coverageThatMissesAnApprovedSpecIsOutdated() {
        var outcome = link(coverage(true, Map.of("a.T", EXECUTABLE)),
                row("INV-1", SpecStatus.APPROVED, "a.T"), row("INV-2", SpecStatus.APPROVED, "a.New"));

        assertThat(outcome.findings()).extracting(Finding::message).singleElement().asString().contains("out of date");
    }

    @Test
    void listsCodeThatNoSpecsTestsRun() {
        var outcome = link(coverage(true, Map.of("a.T", lines(Map.of("Billing.java", Set.of(5, 6), "Invoice.java", Set.of(2))))),
                row("INV-1", SpecStatus.APPROVED, "a.T"));

        assertThat(outcome.findings()).singleElement().satisfies(finding -> {
            assertThat(finding.severity()).isEqualTo(Severity.HINT);
            assertThat(finding.requirement()).isEqualTo("CODE-05");
            assertThat(finding.location()).isEqualTo(new SourceLocation("Invoice.java", 3));
            assertThat(finding.message()).isEqualTo("orphan code: no approved spec's tests run lines 3");
        });
    }

    @Test
    void codeRunOnlyForADraftIsStillOrphanCode() {
        var outcome = link(coverage(true, Map.of("a.T", lines(Map.of("Billing.java", Set.of(5, 6))), "a.Draft", EXECUTABLE)),
                row("INV-1", SpecStatus.APPROVED, "a.T"), row("INV-2", SpecStatus.DRAFT, "a.Draft"));

        assertThat(outcome.findings()).extracting(Finding::requirement).containsExactly("CODE-05");
        assertThat(outcome.value().rows().getLast().footprint()).isEmpty();
    }

    /** The declared link says one thing and the coverage another. */
    @Test
    void warnsIfTheTestsNeverRunTheDeclaredUseCase() {
        var outcome = link(coverage(true, Map.of("a.T", lines(Map.of("Invoice.java", Set.of(2, 3))))),
                row("INV-1", SpecStatus.APPROVED, "a.T"));

        assertThat(outcome.findings()).filteredOn(finding -> finding.severity() == Severity.WARNING)
                .singleElement().satisfies(finding -> {
                    assertThat(finding.requirement()).isEqualTo("CODE-04");
                    assertThat(finding.message()).isEqualTo("the tests of INV-1 never run its use case Billing");
                    assertThat(finding.subjects()).containsExactly("INV-1", "Billing");
                });
    }
}
