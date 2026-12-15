package dev.olli.domain.glossary;

import static org.assertj.core.api.Assertions.assertThat;

import dev.olli.domain.finding.Finding;
import dev.olli.domain.finding.Outcome;
import dev.olli.domain.finding.Severity;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class GlossaryAssemblerTest {

    private static final Map<String, Object> STATUS = Map.of(
            "type", "enum", "values", List.of("ISSUED", "PAID"),
            "synonyms", Map.of("PAID", List.of("settled")), "domain", "Invoice.status");

    private static Outcome<Map<String, Glossary>> assemble(Map<String, Object> content) {
        return GlossaryAssembler.assemble(List.of(new RawGlossary("g.yaml", content)));
    }

    private static Outcome<Map<String, Glossary>> withTerm(Map<String, Object> term) {
        return assemble(Map.of("context", "invoicing", "terms", Map.of("invoice.x", term)));
    }

    private static List<String> messages(Outcome<?> outcome) {
        return outcome.findings().stream().map(Finding::message).toList();
    }

    @Test
    void buildsTermsEventsAndFunctions() {
        var outcome = assemble(Map.of(
                "context", "invoicing",
                "terms", Map.of("invoice.status", STATUS, "invoice.amount",
                        Map.of("type", "money", "synonyms", List.of("total"), "domain", "Invoice.amount")),
                "events", Map.of("billing.run", Map.of("synonyms", List.of("monthly"), "domain", "Billing")),
                "functions", Map.of("days_since", Map.of("signature", "(date) -> integer"))));

        assertThat(outcome.findings()).isEmpty();
        Glossary glossary = outcome.value().get("invoicing");
        assertThat(glossary.terms().get("invoice.status")).isEqualTo(new Term("invoice.status", TermType.ENUM,
                List.of("ISSUED", "PAID"), List.of(), Map.of("PAID", List.of("settled")), "Invoice.status"));
        assertThat(glossary.terms().get("invoice.amount").synonyms()).containsExactly("total");
        assertThat(glossary.events()).containsKey("billing.run");
        assertThat(glossary.functions().get("days_since"))
                .isEqualTo(new GlossaryFunction("days_since", List.of(TermType.DATE), TermType.INTEGER));
    }

    @Test
    void functionMayTakeNoOrSeveralParameters() {
        var outcome = assemble(Map.of("context", "c", "functions", Map.of(
                "now", Map.of("signature", "() -> date"),
                "between", Map.of("signature", "(date, date) -> integer"))));

        assertThat(outcome.findings()).isEmpty();
        assertThat(outcome.value().get("c").functions().get("now").parameters()).isEmpty();
        assertThat(outcome.value().get("c").functions().get("between").parameters()).hasSize(2);
    }

    @Test
    void reportsMissingContext() {
        assertThat(messages(assemble(Map.of()))).containsExactly("glossary has no context");
    }

    @Test
    void reportsIncompleteTerm() {
        assertThat(messages(withTerm(Map.of("synonyms", List.of("x")))))
                .containsExactlyInAnyOrder("invoice.x: missing type", "invoice.x: missing domain");
    }

    @Test
    void missingSynonymsIsOnlyAWarning() {
        var outcome = withTerm(Map.of("type", "date", "domain", "Invoice.x"));

        assertThat(messages(outcome)).containsExactly("invoice.x: no synonyms");
        assertThat(outcome.findings().getFirst().severity()).isEqualTo(Severity.WARNING);
        assertThat(outcome.value().get("invoicing").terms()).containsKey("invoice.x");
    }

    @Test
    void reportsUnknownType() {
        assertThat(messages(withTerm(Map.of("type", "colour", "domain", "I.x", "synonyms", List.of("x")))))
                .containsExactly("invoice.x: unknown type 'colour'");
    }

    @Test
    void reportsEnumWithoutValues() {
        assertThat(messages(withTerm(Map.of("type", "enum", "domain", "I.x", "synonyms", Map.of()))))
                .contains("invoice.x: enum has no values");
    }

    @Test
    void reportsSynonymsForUnknownEnumValue() {
        assertThat(messages(withTerm(Map.of("type", "enum", "domain", "I.x", "values", List.of("A"),
                "synonyms", Map.of("B", List.of("bee"))))))
                .containsExactly("invoice.x: synonyms for unknown value 'B'");
    }

    @Test
    void reportsValuesYamlDidNotReadAsText() {
        // YAML reads an unquoted NO as the boolean false.
        assertThat(messages(withTerm(Map.of("type", "enum", "domain", "I.x", "values", List.of("SE", false),
                "synonyms", Map.of("SE", List.of("Sweden"))))))
                .containsExactly("invoice.x: values must be text, quote 'false'");
    }

    @Test
    void reportsBadSignature() {
        assertThat(messages(assemble(Map.of("context", "c", "functions", Map.of(
                "f", Map.of("signature", "date to integer"), "g", Map.of("signature", "(colour) -> date"), "h", Map.of())))))
                .containsExactlyInAnyOrder("f: invalid signature 'date to integer'",
                        "g: invalid signature '(colour) -> date'", "h: missing signature");
    }

    @Test
    void reportsWrongShapes() {
        assertThat(messages(assemble(Map.of("context", "c", "terms", List.of("x"), "events", Map.of("e", "oops")))))
                .containsExactlyInAnyOrder("'terms' must be a mapping", "e: must be a mapping");
    }

    @Test
    void rejectsTwoGlossariesForOneContext() {
        Map<String, Object> content = Map.of("context", "invoicing");
        var outcome = GlossaryAssembler.assemble(
                List.of(new RawGlossary("a.yaml", content), new RawGlossary("b.yaml", content)));

        assertThat(messages(outcome)).containsExactly("context 'invoicing' already has a glossary in a.yaml");
    }
}
