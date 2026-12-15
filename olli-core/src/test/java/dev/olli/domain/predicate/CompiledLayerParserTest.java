package dev.olli.domain.predicate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.olli.domain.predicate.Condition.And;
import dev.olli.domain.predicate.Condition.Comparison;
import dev.olli.domain.predicate.Condition.Not;
import dev.olli.domain.predicate.Condition.Or;
import dev.olli.domain.predicate.Effect.Change;
import dev.olli.domain.predicate.Effect.Unchanged;
import dev.olli.domain.predicate.Expression.Arithmetic;
import dev.olli.domain.predicate.Expression.BooleanLiteral;
import dev.olli.domain.predicate.Expression.DateLiteral;
import dev.olli.domain.predicate.Expression.FunctionCall;
import dev.olli.domain.predicate.Expression.NumberLiteral;
import dev.olli.domain.predicate.Expression.Reference;
import dev.olli.domain.predicate.Expression.TextLiteral;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

class CompiledLayerParserTest {

    private static CompiledLayer parse(String... lines) {
        List<CompiledLine> numbered = new ArrayList<>();
        for (int i = 0; i < lines.length; i++) {
            numbered.add(new CompiledLine(10 + i, lines[i]));
        }
        return CompiledLayerParser.parse(numbered);
    }

    private static Condition given(String condition) {
        return parse("Given " + condition, "When e", "Then x unchanged").given();
    }

    private static List<Effect> then(String effects) {
        return parse("Given a = 1", "When e", "Then " + effects).then();
    }

    private static NumberLiteral number(String value) {
        return new NumberLiteral(new BigDecimal(value));
    }

    private static Comparison is(String name, String number) {
        return new Comparison(new Reference(name), ComparisonOperator.EQUAL, number(number));
    }

    @Test
    void parsesTheInvoicingExample() {
        CompiledLayer layer = parse(
                "Given invoice.status = ISSUED AND days_since(invoice.issued_at) > 30",
                "When  billing.monthly_run",
                "Then  invoice.fees += invoice.amount * 0.05");

        assertThat(layer.given()).isEqualTo(new And(
                new Comparison(new Reference("invoice.status"), ComparisonOperator.EQUAL, new Reference("ISSUED")),
                new Comparison(new FunctionCall("days_since", List.of(new Reference("invoice.issued_at"))),
                        ComparisonOperator.GREATER, number("30"))));
        assertThat(layer.event()).isEqualTo("billing.monthly_run");
        assertThat(layer.then()).containsExactly(new Change("invoice.fees", ChangeOperator.ADD,
                new Arithmetic(ArithmeticOperator.MULTIPLY, new Reference("invoice.amount"), number("0.05"))));
    }

    @Test
    void andBindsTighterThanOr() {
        assertThat(given("a = 1 OR b = 2 AND c = 3"))
                .isEqualTo(new Or(is("a", "1"), new And(is("b", "2"), is("c", "3"))));
    }

    @Test
    void parenthesesGroupConditionsAndArithmetic() {
        assertThat(given("NOT (a = 1 OR b = 2)")).isEqualTo(new Not(new Or(is("a", "1"), is("b", "2"))));
        assertThat(given("(a + 1) * 2 = 4")).isEqualTo(new Comparison(
                new Arithmetic(ArithmeticOperator.MULTIPLY,
                        new Arithmetic(ArithmeticOperator.ADD, new Reference("a"), number("1")), number("2")),
                ComparisonOperator.EQUAL, number("4")));
    }

    @Test
    void subtractionIsLeftAssociative() {
        assertThat(given("a - 1 - 2 = 0")).isEqualTo(new Comparison(
                new Arithmetic(ArithmeticOperator.SUBTRACT,
                        new Arithmetic(ArithmeticOperator.SUBTRACT, new Reference("a"), number("1")), number("2")),
                ComparisonOperator.EQUAL, number("0")));
    }

    @Test
    void parsesLiterals() {
        assertThat(given("a = -5")).isEqualTo(is("a", "-5"));
        assertThat(given("a = true")).isEqualTo(
                new Comparison(new Reference("a"), ComparisonOperator.EQUAL, new BooleanLiteral(true)));
        assertThat(given("a = \"x y\"")).isEqualTo(
                new Comparison(new Reference("a"), ComparisonOperator.EQUAL, new TextLiteral("x y")));
        assertThat(given("a = 2026-12-15")).isEqualTo(new Comparison(
                new Reference("a"), ComparisonOperator.EQUAL, new DateLiteral(LocalDate.of(2026, 12, 15))));
    }

    @ParameterizedTest
    @CsvSource({"=,EQUAL", "!=,NOT_EQUAL", "<,LESS", "<=,LESS_OR_EQUAL", ">,GREATER", ">=,GREATER_OR_EQUAL"})
    void parsesComparisonOperators(String symbol, ComparisonOperator operator) {
        assertThat(((Comparison) given("a " + symbol + " 1")).operator()).isEqualTo(operator);
    }

    @Test
    void parsesSeveralEffects() {
        assertThat(then("a = 1 AND b -= 2 AND c unchanged")).containsExactly(
                new Change("a", ChangeOperator.SET, number("1")),
                new Change("b", ChangeOperator.SUBTRACT, number("2")),
                new Unchanged("c"));
    }

    @Test
    void joinsContinuationLines() {
        assertThat(parse("Given a = 1", "  AND b = 2", "", "When e", "Then x unchanged").given())
                .isEqualTo(new And(is("a", "1"), is("b", "2")));
    }

    @ParameterizedTest
    @ValueSource(strings = {"a", "a =", "a = 1 b = 2", "a = 1 AND", "(a = 1", "a = 1 = 2", "f(a = 1", "a ~ 1",
            "a = \"open", "a = 2026-13-45", "AND = 1", "a b", "1.2.3 = a"})
    void rejectsMalformedConditions(String condition) {
        assertThatThrownBy(() -> given(condition)).isInstanceOf(PredicateSyntaxException.class);
    }

    @ParameterizedTest
    @ValueSource(strings = {"a", "a > 1", "1 = a", "a += ", "a unchanged b unchanged", "a changed"})
    void rejectsMalformedEffects(String effects) {
        assertThatThrownBy(() -> then(effects)).isInstanceOf(PredicateSyntaxException.class);
    }

    @ParameterizedTest
    @ValueSource(strings = {"a * b = 1", "a / b = 1", "1 / a = 1", "a / 0 = 1", "a / (1 - 1) = 1", "a * f(b) = 1"})
    void rejectsNonLinearArithmetic(String condition) {
        assertThatThrownBy(() -> given(condition)).isInstanceOf(PredicateSyntaxException.class);
    }

    @Test
    void acceptsConstantFactorsOnEitherSide() {
        assertThat(given("2 * a / 4 = (1 + 1) * a")).isInstanceOf(Comparison.class);
    }

    @Test
    void reportsTheLineOfTheError() {
        assertThatThrownBy(() -> parse("Given a = 1", "When e", "Then a ?"))
                .isInstanceOfSatisfying(PredicateSyntaxException.class, e -> assertThat(e.line()).isEqualTo(12));
    }

    @Test
    void rejectsMissingRepeatedAndStrayClauses() {
        assertThatThrownBy(() -> parse("Given a = 1", "Then a = 2")).hasMessage("missing When");
        assertThatThrownBy(() -> parse("Given a = 1", "Given a = 2", "When e", "Then a = 2"))
                .hasMessage("more than one Given");
        assertThatThrownBy(() -> parse("a = 1", "When e")).hasMessage("expected Given, When or Then");
        assertThatThrownBy(() -> parse("Given a = 1", "When e f", "Then a = 2")).hasMessageContaining("unexpected 'f'");
    }
}
