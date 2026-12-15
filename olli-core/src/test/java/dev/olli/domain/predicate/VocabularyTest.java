package dev.olli.domain.predicate;

import static org.assertj.core.api.Assertions.assertThat;

import dev.olli.domain.glossary.Event;
import dev.olli.domain.glossary.Glossary;
import dev.olli.domain.glossary.GlossaryFunction;
import dev.olli.domain.glossary.Term;
import dev.olli.domain.glossary.TermType;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** SPEC-04: every term in a compiled layer exists in the glossary. */
class VocabularyTest {

    private static final Glossary GLOSSARY = new Glossary("invoicing",
            Map.of("invoice.status", term("invoice.status", TermType.ENUM, "ISSUED", "PAID"),
                    "order.status", term("order.status", TermType.ENUM, "OPEN"),
                    "invoice.amount", term("invoice.amount", TermType.MONEY),
                    "invoice.issued_at", term("invoice.issued_at", TermType.DATE)),
            Map.of("billing.run", new Event("billing.run", List.of(), "Billing")),
            Map.of("days_since", new GlossaryFunction("days_since", List.of(TermType.DATE), TermType.INTEGER)));

    private static Term term(String name, TermType type, String... values) {
        return new Term(name, type, List.of(values), List.of(), Map.of(), name);
    }

    private static List<String> check(String given, String when, String then) {
        return new Vocabulary(GLOSSARY).problemsIn(CompiledLayerParser.parse(List.of(
                new CompiledLine(1, "Given " + given), new CompiledLine(2, "When " + when),
                new CompiledLine(3, "Then " + then))));
    }

    private static List<String> checkGiven(String given) {
        return check(given, "billing.run", "invoice.amount unchanged");
    }

    @Test
    void acceptsKnownVocabulary() {
        assertThat(check("invoice.status = ISSUED AND NOT (PAID = invoice.status OR days_since(invoice.issued_at) > 30)",
                "billing.run", "invoice.amount += invoice.amount * 0.05 AND invoice.status = PAID")).isEmpty();
    }

    @Test
    void rejectsUndefinedTerm() {
        assertThat(checkGiven("client.vip = true")).containsExactly("undefined term: client.vip");
        assertThat(check("invoice.amount > 0", "billing.run", "client.vip = true AND client.tier unchanged"))
                .containsExactly("undefined term: client.vip", "undefined term: client.tier");
    }

    @Test
    void reportsEachProblemOnce() {
        assertThat(checkGiven("client.vip = true OR client.vip = false")).containsExactly("undefined term: client.vip");
    }

    @Test
    void rejectsUndefinedEventAndFunction() {
        assertThat(check("age(invoice.issued_at) > 1", "billing.stop", "invoice.amount unchanged"))
                .containsExactly("undefined function: age", "undefined event: billing.stop");
    }

    @Test
    void rejectsWrongNumberOfArguments() {
        assertThat(checkGiven("days_since() > 1")).containsExactly("days_since expects 1 argument(s), got 0");
    }

    @Test
    void rejectsUndefinedEnumValue() {
        assertThat(checkGiven("invoice.status = LOST")).containsExactly("undefined value: invoice.status has no 'LOST'");
        assertThat(check("invoice.amount > 0", "billing.run", "invoice.status = LOST"))
                .containsExactly("undefined value: invoice.status has no 'LOST'");
    }

    @Test
    void rejectsEnumUsedAsSomethingElse() {
        assertThat(checkGiven("invoice.status > ISSUED")).containsExactly("invoice.status is an enum: use = or !=");
        assertThat(checkGiven("invoice.status = 3")).containsExactly("invoice.status must be compared with one of its values");
        assertThat(checkGiven("invoice.status = order.status"))
                .containsExactly("invoice.status must be compared with one of its values");
        assertThat(checkGiven("invoice.status + 1 = 3")).containsExactly("invoice.status is an enum: use = or !=");
        assertThat(check("invoice.amount > 0", "billing.run", "invoice.status += 1"))
                .containsExactly("invoice.status is an enum: use = or !=");
    }
}
