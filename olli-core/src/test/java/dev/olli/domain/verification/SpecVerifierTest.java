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

/** SPEC-05 contradictions, SPEC-06 redundancy, SPEC-07 completeness. */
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

    private static List<String> messages(String requirement, Spec... specs) {
        return verify(requirement, specs).stream().map(Finding::message).toList();
    }

    @Test
    void flagsSpecImpliedByAnother() {
        Spec broad = spec("A-1", "age > 30", "fees += 1 AND late = true");
        Spec narrow = spec("A-2", "age > 60 AND status = PAID", "fees += 1");

        assertThat(messages("SPEC-06", broad, narrow)).containsExactly("A-2 is redundant: A-1 already implies it");
        assertThat(messages("SPEC-06", narrow, broad)).containsExactly("A-2 is redundant: A-1 already implies it");
        assertThat(verify("SPEC-06", broad, narrow)).noneMatch(Finding::isError);
    }

    @Test
    void flagsEquivalentSpecsOnce() {
        assertThat(messages("SPEC-06", spec("A-1", "age > 30", "late = true"), spec("A-2", "NOT (age <= 30)", "late = true")))
                .containsExactly("A-2 is redundant: A-1 already implies it");
    }

    @Test
    void specThatSaysMoreIsNotRedundant() {
        Spec first = spec("A-1", "age > 30", "fees += 1");
        assertThat(messages("SPEC-06", first, spec("A-2", "age > 60", "fees += 1 AND late = true"))).isEmpty();
        assertThat(messages("SPEC-06", first, spec("A-2", "age > 20 AND age < 40", "fees += 1"))).isEmpty();
        assertThat(messages("SPEC-06", first, spec("A-2", "age > 60", "fees += 2"))).isEmpty();
    }

    @Test
    void draftDoesNotMakeAnApprovedSpecRedundant() {
        assertThat(messages("SPEC-06", spec("A-1", SpecStatus.DRAFT, "c", "age > 30", "run", "fees += 1"),
                spec("A-2", "age > 60", "fees += 1"))).isEmpty();
    }

    @Test
    void flagsSpecThatCanNeverApply() {
        Spec impossible = spec("A-2", "age > 30 AND age < 31", "fees += 1");

        assertThat(messages("SPEC-06", spec("A-1", "age > 0", "fees += 1"), impossible))
                .containsExactly("A-2 can never apply: its Given is always false");
    }

    @Test
    void hintsAtEnumValuesNoSpecCovers() {
        assertThat(verify("SPEC-07", spec("A-1", "status = ISSUED AND age > 30", "fees += 1")))
                .singleElement().satisfies(finding -> {
                    assertThat(finding.severity()).isEqualTo(Severity.HINT);
                    assertThat(finding.message()).isEqualTo("run: no spec covers status = PAID; status = DISPUTED");
                });
    }

    @Test
    void hintsAtCombinationsAcrossSpecs() {
        assertThat(messages("SPEC-07", spec("A-1", "status = ISSUED", "fees += 1"),
                spec("A-2", "status != ISSUED AND kind = X", "fees += 1")))
                .containsExactly("run: no spec covers status = PAID, kind = Y; status = DISPUTED, kind = Y");
    }

    @Test
    void noHintsWhenEverythingIsCoveredOrNoEnumIsUsed() {
        assertThat(messages("SPEC-07", spec("A-1", "status = ISSUED", "fees += 1"),
                spec("A-2", "NOT status = ISSUED", "fees += 2"))).isEmpty();
        assertThat(messages("SPEC-07", spec("A-1", "age > 1", "fees += 1"))).isEmpty();
    }

    @Test
    void hintsStayReadableWithManyCombinations() {
        Term big = term("big", TermType.ENUM, "V0", "V1", "V2", "V3", "V4", "V5", "V6", "V7", "V8", "V9", "V10", "V11", "V12");
        Glossary glossary = new Glossary("c", Map.of("big", big, "fees", GLOSSARY.terms().get("fees")),
                GLOSSARY.events(), Map.of());

        assertThat(SpecVerifier.verify(List.of(spec("A-1", "big = V0", "fees = 1")), Map.of("c", glossary)))
                .singleElement().satisfies(finding -> assertThat(finding.message())
                        .startsWith("run: no spec covers big = V1;").endsWith("big = V10; and 2 more"));
    }

    @Test
    void saysSoWhenThereAreTooManyCombinations() {
        Map<String, Term> terms = new java.util.HashMap<>();
        StringBuilder given = new StringBuilder("e0 = V0");
        for (int i = 0; i < 70; i++) {
            terms.put("e" + i, term("e" + i, TermType.ENUM, "V0", "V1"));
            given.append(" AND e").append(i).append(" = V0");
        }
        terms.put("fees", GLOSSARY.terms().get("fees"));

        assertThat(SpecVerifier.verify(List.of(spec("A-1", given.toString(), "fees = 1")),
                Map.of("c", new Glossary("c", terms, GLOSSARY.events(), Map.of())))).singleElement()
                .satisfies(finding -> assertThat(finding.message())
                        .isEqualTo("run: more than 1000 combinations of enum values, too many to check"));
    }
}
