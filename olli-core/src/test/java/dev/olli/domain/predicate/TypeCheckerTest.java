package dev.olli.domain.predicate;

import static org.assertj.core.api.Assertions.assertThat;

import dev.olli.domain.glossary.Glossary;
import dev.olli.domain.glossary.GlossaryFunction;
import dev.olli.domain.glossary.Term;
import dev.olli.domain.glossary.TermType;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

/** SPEC-04: terms are used according to their glossary type (ADR 0025). */
class TypeCheckerTest {

    /** One term per type, named after it: {@code money}, {@code date} and so on. */
    private static final Map<String, Term> TERMS = Arrays.stream(TermType.values())
            .map(type -> new Term(type.name().toLowerCase(), type,
                    type == TermType.ENUM ? List.of("A") : List.of(), List.of(), Map.of(), "X"))
            .collect(Collectors.toMap(Term::name, Function.identity()));
    private static final Glossary GLOSSARY = new Glossary("c", TERMS, Map.of(), Map.of(
            "days_since", new GlossaryFunction("days_since", List.of(TermType.DATE), TermType.INTEGER),
            "tax", new GlossaryFunction("tax", List.of(TermType.MONEY, TermType.DECIMAL), TermType.MONEY)));

    private static List<String> check(String given, String then) {
        return new TypeChecker(GLOSSARY).problemsIn(CompiledLayerParser.parse(List.of(
                new CompiledLine(1, "Given " + given), new CompiledLine(2, "When e"), new CompiledLine(3, "Then " + then))));
    }

    private static List<String> given(String condition) {
        return check(condition, "money unchanged");
    }

    private static List<String> then(String effects) {
        return check("money > 0", effects);
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "money > 100", "money >= money * 0.5", "money + 10 < money - 1.5", "-money < 0", "money / 3 = 1",
            "integer > 30.5", "integer < decimal", "integer * 2 + decimal = 4", "days_since(date) > 30",
            "date >= 2026-12-15", "date = date", "boolean = true", "boolean != boolean", "text = \"x\"",
            "enum = A", "A != enum", "enum = enum", "tax(money, 0.2) > tax(5, integer)",
            "NOT (money > 1 OR date < 2026-01-01)", "1 = 1"})
    void acceptsWellTypedConditions(String condition) {
        assertThat(given(condition)).isEmpty();
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "date > 30                | cannot compare date (date) with 30 (number)",
            "money = date             | cannot compare money (money) with date (date)",
            "money > integer          | cannot compare money (money) with integer (integer)",
            "money > days_since(date) | cannot compare money (money) with days_since(...) (integer)",
            "boolean = 1              | cannot compare boolean (boolean) with 1 (number)",
            "text = true              | cannot compare text (text) with true (boolean)",
            "boolean > false          | boolean (boolean) can only be compared with = or !=",
            "text < \"b\"             | text (text) can only be compared with = or !=",
            "date + 30 > 2026-01-01   | cannot calculate with date (date)",
            "-boolean = 1             | cannot calculate with boolean (boolean)",
            "text * 2 = 4             | cannot calculate with text (text)",
            "money + integer > 1      | cannot combine money (money) with integer (integer)",
            "money - (decimal * 2) = 0 | cannot combine money (money) with calculation (decimal)",
            "days_since(money) > 1    | days_since expects date as argument 1, got money (money)",
            "tax(money, date) > 1     | tax expects decimal as argument 2, got date (date)"})
    void rejectsIllTypedConditions(String condition, String problem) {
        assertThat(given(condition)).containsExactly(problem);
    }

    @ParameterizedTest
    @ValueSource(strings = {"money += money * 0.05", "money = 0", "integer += 1", "integer = integer * 2",
            "decimal -= integer / 2", "date = 2026-12-15", "boolean = true", "text = \"x\"", "enum = A",
            "date unchanged AND enum unchanged"})
    void acceptsWellTypedEffects(String effects) {
        assertThat(then(effects)).isEmpty();
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "money = date          | cannot set money (money) to date (date)",
            "money += integer      | cannot set money (money) to integer (integer)",
            "integer = 1.5         | cannot set integer (integer) to 1.5 (number)",
            "integer = integer / 2 | cannot set integer (integer) to calculation (decimal)",
            "integer = integer * 0.5 | cannot set integer (integer) to calculation (decimal)",
            "integer += decimal    | cannot set integer (integer) to decimal (decimal)",
            "boolean = 0           | cannot set boolean (boolean) to 0 (number)",
            "date += 30            | += and -= need a number, date is a date",
            "text -= \"x\"         | += and -= need a number, text is a text"})
    void rejectsIllTypedEffects(String effects, String problem) {
        assertThat(then(effects)).containsExactly(problem);
    }

    @Test
    void reportsTheCauseOnlyOnce() {
        assertThat(given("date + 1 > money")).containsExactly("cannot calculate with date (date)");
        assertThat(given("date > 30 AND date > 30")).hasSize(1);
        assertThat(then("money = date * 2")).containsExactly("cannot calculate with date (date)");
    }
}
