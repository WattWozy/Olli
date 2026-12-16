package dev.olli.domain.mutation;

import static org.assertj.core.api.Assertions.assertThat;

import dev.olli.domain.finding.SourceLocation;
import dev.olli.domain.spec.BusinessLayer;
import dev.olli.domain.spec.Spec;
import dev.olli.domain.spec.SpecStatus;
import dev.olli.domain.trace.CodeType;
import dev.olli.domain.trace.CodeType.Kind;
import dev.olli.domain.trace.TestType;
import dev.olli.domain.trace.TraceGraph;
import dev.olli.domain.trace.TraceRow;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

/** REL-01: which use cases lack mutation-gated tests? */
class UngatedUseCaseTest {

    private static final SourceLocation HERE = new SourceLocation("f", 1);
    private static final CodeType BILLING = useCase("Billing");
    private static final Verdict ACCEPTED = new Verdict(List.of(), List.of(), List.of(), List.of(), 1, 1, 0, 0, true);
    private static final Verdict REJECTED = new Verdict(List.of(), List.of(), List.of(), List.of(), 0, 1, 0, 0, false);

    private static CodeType useCase(String name) {
        return new CodeType(name, HERE, Optional.empty(), true, Kind.CLASS, List.of(), List.of());
    }

    private static TraceRow row(String id, SpecStatus status, boolean tested, CodeType useCase) {
        var spec = new Spec(id, "T", "c", "o", status, "s",
                new BusinessLayer(List.of("g"), List.of("w"), List.of("t")), Optional.empty(), HERE);
        return new TraceRow(spec, tested ? List.of(new TestType("T" + id, HERE, Optional.of(List.of(id)), Optional.empty(),
                List.of())) : List.of(), List.of(useCase));
    }

    private static List<UngatedUseCase> ungated(List<CodeType> orphans, TraceRow... rows) {
        return UngatedUseCase.in(new TraceGraph(List.of(rows), List.of(), List.of(), orphans, List.of()));
    }

    @Test
    void aUseCaseIsGatedOnlyIfTheTestsOfAllItsSpecsAre() {
        var gated = row("INV-1", SpecStatus.APPROVED, true, BILLING).withMutation(ACCEPTED);

        assertThat(ungated(List.of(), gated)).isEmpty();
        assertThat(ungated(List.of(), gated, row("INV-2", SpecStatus.APPROVED, true, BILLING).withMutation(REJECTED),
                row("INV-3", SpecStatus.APPROVED, true, BILLING), row("INV-4", SpecStatus.APPROVED, false, BILLING)))
                .containsExactly(new UngatedUseCase("Billing", HERE, List.of("INV-2: its tests fail the gate",
                        "INV-3: no current mutation score", "INV-4: no test group")));
    }

    @Test
    void aDraftDoesNotUngateAUseCaseButCannotGateItEither() {
        var gated = row("INV-1", SpecStatus.APPROVED, true, BILLING).withMutation(ACCEPTED);
        var draft = row("INV-2", SpecStatus.DRAFT, true, BILLING);

        assertThat(ungated(List.of(), gated, draft)).isEmpty();
        assertThat(ungated(List.of(useCase("Lost")), draft)).extracting(UngatedUseCase::name, UngatedUseCase::reasons)
                .containsExactly(org.assertj.core.groups.Tuple.tuple("Billing", List.of("no approved spec")),
                        org.assertj.core.groups.Tuple.tuple("Lost", List.of("no approved spec")));
    }
}
