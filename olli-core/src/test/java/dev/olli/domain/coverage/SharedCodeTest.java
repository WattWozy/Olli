package dev.olli.domain.coverage;

import static org.assertj.core.api.Assertions.assertThat;

import dev.olli.domain.finding.Finding;
import dev.olli.domain.finding.Severity;
import dev.olli.domain.finding.SourceLocation;
import dev.olli.domain.spec.BusinessLayer;
import dev.olli.domain.spec.Spec;
import dev.olli.domain.spec.SpecStatus;
import dev.olli.domain.trace.TraceRow;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.Test;

/** Code exercised by several specs (CODE-06). */
class SharedCodeTest {

    private static final SourceLocation HERE = new SourceLocation("f", 1);
    private static final CodeLines EXECUTABLE = new CodeLines(Map.of("A.java", Set.of(1, 2, 3, 4, 5), "B.java", Set.of(1)));

    private static TraceRow row(String id, Integer... linesOfA) {
        return new TraceRow(new Spec(id, "T", "c", "o", SpecStatus.APPROVED, "s",
                new BusinessLayer(List.of("g"), List.of("w"), List.of("t")), Optional.empty(), HERE), List.of(), List.of())
                .withFootprint(new Footprint(new CodeLines(Map.of("A.java", Set.of(linesOfA))), Set.of()));
    }

    @Test
    void groupsLinesByTheSpecsThatRunThem() {
        var rows = List.of(row("INV-1", 1, 2, 3), row("INV-2", 1, 2, 4), row("INV-3", 1));

        assertThat(SharedCode.in(rows, EXECUTABLE)).containsExactly(
                new SharedCode("A.java", List.of("1"), List.of("INV-1", "INV-2", "INV-3")),
                new SharedCode("A.java", List.of("2"), List.of("INV-1", "INV-2")));
    }

    @Test
    void codeOfOneSpecOrOfUnmeasuredSpecsIsNotShared() {
        var unmeasured = row("INV-2", 1);
        var rows = List.of(row("INV-1", 1), new TraceRow(unmeasured.spec(), List.of(), List.of()));

        assertThat(SharedCode.in(rows, EXECUTABLE)).isEmpty();
    }

    @Test
    void conflictingSpecsThatRunTheSameCodeAreALikelyContradiction() {
        var conflict = Finding.error("SPEC-05", HERE, "INV-2 contradicts INV-1 on x").about(List.of("INV-2", "INV-1"));
        var rows = List.of(row("INV-1", 1, 2, 3), row("INV-2", 2, 3, 4), row("INV-3", 1, 2));

        assertThat(SharedCode.conflicts(rows, EXECUTABLE, List.of(conflict))).singleElement().satisfies(finding -> {
            assertThat(finding.severity()).isEqualTo(Severity.WARNING);
            assertThat(finding.requirement()).isEqualTo("CODE-06");
            assertThat(finding.location()).isEqualTo(new SourceLocation("A.java", 2));
            assertThat(finding.message())
                    .isEqualTo("likely contradiction in the code: INV-2 and INV-1 conflict and both run lines 2-3");
            assertThat(finding.subjects()).containsExactly("INV-2", "INV-1");
        });
    }

    @Test
    void conflictsWithoutSharedCodeAndOtherFindingsAreLeftAlone() {
        var conflict = Finding.error("SPEC-05", HERE, "m").about(List.of("INV-2", "INV-1"));
        var other = Finding.warning("SPEC-06", HERE, "m").about(List.of("INV-2", "INV-1"));

        assertThat(SharedCode.conflicts(List.of(row("INV-1", 1), row("INV-2", 2)), EXECUTABLE, List.of(conflict))).isEmpty();
        assertThat(SharedCode.conflicts(List.of(row("INV-1", 1), row("INV-2", 1)), EXECUTABLE, List.of(other))).isEmpty();
    }
}
