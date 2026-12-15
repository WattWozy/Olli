package dev.olli.domain.verification;

import static org.assertj.core.api.Assertions.assertThat;

import dev.olli.domain.finding.Finding;
import dev.olli.domain.finding.Severity;
import dev.olli.domain.finding.SourceLocation;
import dev.olli.domain.glossary.Event;
import dev.olli.domain.glossary.Glossary;
import dev.olli.domain.glossary.GlossaryFunction;
import dev.olli.domain.glossary.Term;
import dev.olli.domain.glossary.TermType;
import dev.olli.domain.predicate.CompiledLayerParser;
import dev.olli.domain.predicate.CompiledLine;
import dev.olli.domain.spec.BusinessLayer;
import dev.olli.domain.spec.Spec;
import dev.olli.domain.spec.SpecStatus;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;

/** SPEC-05: contradictions. */
class SpecVerifierTest {

    private static final Glossary GLOSSARY = new Glossary("c", Map.of(
            "status", term("status", TermType.ENUM, "ISSUED", "PAID", "DISPUTED"),
            "kind", term("kind", TermType.ENUM, "X", "Y"),
            "amount", term("amount", TermType.MONEY), "fees", term("fees", TermType.MONEY),
            "age", term("age", TermType.INTEGER), "late", term("late", TermType.BOOLEAN)),
            Map.of("run", new Event("run", List.of(), "R"), "stop", new Event("stop", List.of(), "S")),
            Map.of("odd", new GlossaryFunction("odd", List.of(TermType.INTEGER), TermType.BOOLEAN)));

    private static Term term(String name, TermType type, String... values) {
        return new Term(name, type, List.of(values), List.of(), Map.of(), name);
    }

    private static Spec spec(String id, SpecStatus status, String context, String given, String when, String then) {
        return new Spec(id, "T", context, "o", status, "s", new BusinessLayer(List.of(), List.of(), List.of()),
                Optional.of(CompiledLayerParser.parse(List.of(new CompiledLine(1, "Given " + given),
                        new CompiledLine(2, "When " + when), new CompiledLine(3, "Then " + then)))),
                new SourceLocation(id, 1));
    }

    private static Spec spec(String id, String given, String then) {
        return spec(id, SpecStatus.APPROVED, "c", given, "run", then);
    }

    private static List<Finding> verify(String requirement, Spec... specs) {
        return SpecVerifier.verify(List.of(specs), Map.of("c", GLOSSARY, "other", GLOSSARY)).stream()
                .filter(finding -> finding.requirement().equals(requirement)).toList();
    }

    private static List<Finding> contradictions(Spec... specs) {
        return verify("SPEC-05", specs);
    }

    @Test
    void flagsOverlapWithDifferentOutcomes() {
        assertThat(contradictions(
                spec("A-1", "status != PAID AND age > 30", "fees += amount * 0.05"),
                spec("A-2", "status = DISPUTED AND age > 30", "fees unchanged")))
                .singleElement().satisfies(finding -> {
                    assertThat(finding.severity()).isEqualTo(Severity.ERROR);
                    assertThat(finding.location().file()).isEqualTo("A-2");
                    assertThat(finding.message()).isEqualTo("A-2 contradicts A-1 on fees, for example when "
                            + "age = 31, amount = 1, status = DISPUTED");
                });
    }

    @Test
    void acceptsSituationsThatCannotOverlap() {
        assertThat(contradictions(spec("A-1", "status = ISSUED", "fees += 1"),
                spec("A-2", "status = DISPUTED", "fees unchanged"))).isEmpty();
        assertThat(contradictions(spec("A-1", "age > 30", "late = true"),
                spec("A-2", "age <= 30", "late = false"))).isEmpty();
    }

    @Test
    void acceptsOutcomesThatAgreeWhereverTheyOverlap() {
        assertThat(contradictions(spec("A-1", "age > 30", "fees += amount * 0.05"),
                spec("A-2", "age > 60", "fees += amount / 20"))).isEmpty();
        assertThat(contradictions(spec("A-1", "age > 1", "fees = 0"),
                spec("A-2", "fees = 0", "fees unchanged"))).isEmpty();
    }

    @Test
    void ignoresSpecsAboutOtherThings() {
        Spec first = spec("A-1", "age > 1", "fees = 0");
        assertThat(contradictions(first, spec("A-2", "age > 1", "late = true"))).as("other term").isEmpty();
        assertThat(contradictions(first, spec("A-2", SpecStatus.APPROVED, "c", "age > 1", "stop", "fees = 1")))
                .as("other event").isEmpty();
        assertThat(contradictions(first, spec("A-2", SpecStatus.APPROVED, "other", "age > 1", "run", "fees = 1")))
                .as("other context").isEmpty();
        assertThat(contradictions(first, spec("A-2", SpecStatus.DEPRECATED, "c", "age > 1", "run", "fees = 1")))
                .as("deprecated").isEmpty();
    }

    @Test
    void contradictionWithADraftIsAWarning() {
        assertThat(contradictions(spec("A-1", "age > 1", "fees = 0"),
                spec("A-2", SpecStatus.DRAFT, "c", "age > 1", "run", "fees = 1")))
                .singleElement().satisfies(finding -> assertThat(finding.severity()).isEqualTo(Severity.WARNING));
    }

    @Test
    void reportsEachTermTheSpecsDisagreeOn() {
        assertThat(contradictions(spec("A-1", "age > 1", "fees = 0 AND late = true AND status = PAID"),
                spec("A-2", "age > 5", "fees = 1 AND late = false AND status = PAID"))).hasSize(2);
    }

    @Test
    void warnsWhenItCannotDecide() {
        assertThat(contradictions(spec("A-1", "age = 1 AND odd(age) = true", "fees = 0"),
                spec("A-2", "odd(1) = false", "fees = 1"))).singleElement().satisfies(finding -> {
                    assertThat(finding.severity()).isEqualTo(Severity.WARNING);
                    assertThat(finding.message()).isEqualTo("cannot decide whether A-2 contradicts A-1 on fees");
                });
    }

    @Test
    void ignoresSpecsWithoutAUsableCompiledLayer() {
        Spec broken = new Spec("A-2", "T", "c", "o", SpecStatus.APPROVED, "s",
                new BusinessLayer(List.of(), List.of(), List.of()), Optional.empty(), new SourceLocation("f", 1));
        assertThat(contradictions(spec("A-1", "age > 1", "fees = 0"), broken)).isEmpty();
    }
}
