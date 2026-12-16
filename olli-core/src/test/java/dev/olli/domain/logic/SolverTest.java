package dev.olli.domain.logic;

import static org.assertj.core.api.Assertions.assertThat;

import dev.olli.domain.glossary.Glossary;
import dev.olli.domain.glossary.GlossaryFunction;
import dev.olli.domain.glossary.Term;
import dev.olli.domain.glossary.TermType;
import dev.olli.domain.logic.Satisfiability.Satisfiable;
import dev.olli.domain.logic.Satisfiability.Undecided;
import dev.olli.domain.logic.Satisfiability.Unsatisfiable;
import dev.olli.domain.predicate.CompiledLayerParser;
import dev.olli.domain.predicate.CompiledLine;
import dev.olli.domain.predicate.Condition;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class SolverTest {

    private static final Glossary GLOSSARY = glossary();

    private static Glossary glossary() {
        Map<String, Term> terms = new HashMap<>();
        for (String name : List.of("i", "j", "k")) {
            terms.put(name, term(name, TermType.INTEGER));
        }
        terms.put("m", term("m", TermType.MONEY));
        terms.put("n", term("n", TermType.MONEY));
        terms.put("d", term("d", TermType.DATE));
        terms.put("e", term("e", TermType.DATE));
        terms.put("b", term("b", TermType.BOOLEAN));
        terms.put("c", term("c", TermType.BOOLEAN));
        terms.put("t", term("t", TermType.TEXT));
        terms.put("u", term("u", TermType.TEXT));
        terms.put("v", term("v", TermType.TEXT));
        terms.put("s", term("s", TermType.ENUM, "A", "B", "C"));
        return new Glossary("x", terms, Map.of(), Map.of(
                "days_since", new GlossaryFunction("days_since", List.of(TermType.DATE), TermType.INTEGER),
                "odd", new GlossaryFunction("odd", List.of(TermType.INTEGER), TermType.BOOLEAN),
                "rank", new GlossaryFunction("rank", List.of(TermType.BOOLEAN), TermType.INTEGER)));
    }

    private static Term term(String name, TermType type, String... values) {
        return new Term(name, type, List.of(values), List.of(), Map.of(), name);
    }

    private static Condition condition(String text) {
        return CompiledLayerParser.parse(List.of(new CompiledLine(1, "Given " + text),
                new CompiledLine(2, "When e"), new CompiledLine(3, "Then x unchanged"))).given();
    }

    private static Satisfiability solve(String text) {
        return new Solver(GLOSSARY).solve(condition(text));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "i = 1", "i != 1", "i > 30 AND i < 32", "m > 0 AND m < 0.01", "i = 1 OR i = 2 AND i = 3",
            "NOT (i = 1 AND i = 2)", "s != A AND s != B", "b = true AND c != b", "t = \"x\" AND u != t",
            "t != \"x\" AND t != \"y\"", "d > 2026-01-01 AND d < 2026-01-03", "m * 0.05 != 0",
            "i + j = 10 AND i - j = 4", "days_since(d) > 30 AND days_since(e) < 3", "m / 3 = 1", "1 = 1",
            "odd(i) = true AND odd(j) = false", "odd(1) = true AND odd(2) = false", "m = n AND n = 5",
            "t = u", "t = u AND t != \"x\"", "t = u AND u != v", "t != u AND u != v AND t != v",
            "m = n", "i + j = k", "m = n + 5 AND d < e", "i = j + k AND j > 3", "m != n"})
    void findsAnExample(String text) {
        assertThat(solve(text)).isInstanceOf(Satisfiable.class);
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "i = 1 AND i = 2", "i > 30 AND i < 31", "2 * i = 1", "m > 0 AND m < 0", "s = A AND s = B",
            "s != A AND s != B AND s != C", "b != true AND b != false", "b = c AND c = true AND b = false",
            "t = \"x\" AND t = \"y\"", "t = u AND u = \"x\" AND t != \"x\"", "d > 2026-01-01 AND d < 2026-01-02",
            "d < e AND e < d", "m < n AND n < m + 0", "m + 1 = m", "i + j = 10 AND i > 5 AND j > 5",
            "days_since(d) > 30 AND days_since(d) <= 30", "1 = 2", "NOT (i = 1 OR i != 1)",
            "odd(i) = true AND odd(i + 0) = false", "m / 3 = 1 AND m != 3",
            "t = u AND u = v AND t != v", "t = u AND NOT (u = t)"})
    void provesThatNoneExists(String text) {
        assertThat(solve(text)).isInstanceOf(Unsatisfiable.class);
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "i = 1 AND j = 1 AND odd(i) = true AND odd(j) = false",
            "rank(b) = 1 AND rank(c) = 2 AND rank(true) = 3"})
    void admitsWhenItCannotTell(String text) {
        assertThat(solve(text)).isInstanceOf(Undecided.class);
    }

    @Test
    void givesUpOnEnormousConditions() {
        String clause = "(i = 1 OR j = 2 OR k = 3)";
        String text = "i > 5 AND j > 5 AND k > 5" + (" AND " + clause).repeat(20);

        assertThat(solve(text)).isInstanceOf(Undecided.class);
    }

    @Test
    void examplesAreReadable() {
        assertThat(solve("days_since(d) > 30 AND s = B AND m > 0.5 AND e = 2026-12-15 AND t = \"x\" AND b = true"))
                .isEqualTo(new Satisfiable(Map.of("days_since(d)", "31", "s", "B", "m", "1", "e", "2026-12-15",
                        "t", "\"x\"", "b", "true")));
        assertThat(solve("m = 0.25")).isEqualTo(new Satisfiable(Map.of("m", "0.25")));
        assertThat(solve("m * 3 = 1")).isEqualTo(new Satisfiable(Map.of("m", "1/3")));
    }

    /** Compares the solver with exhaustive search over a small world on many random conditions. */
    @Test
    void agreesWithBruteForce() {
        Random random = new Random(42);
        int satisfiable = 0;
        int unsatisfiable = 0;
        for (int round = 0; round < 6000; round++) {
            boolean bounded = round % 3 > 0;
            Condition condition = condition(randomCondition(random, 3)
                    + (bounded ? " AND i >= -4 AND i <= 4 AND j >= -4 AND j <= 4" : ""));
            boolean expected = bruteForce(condition);
            switch (new Solver(GLOSSARY).solve(condition)) {
                case Satisfiable(var example) -> {
                    satisfiable++;
                    // Without bounds, the example may lie outside the small world. It still has to hold.
                    assertThat(expected || !bounded).as("%s claimed satisfiable", condition).isTrue();
                    Map<String, Object> values = new HashMap<>(Map.of("i", 0L, "j", 0L, "s", "A", "b", true,
                            "t", "\"x\"", "u", "\"x\""));
                    example.forEach((name, value) -> values.put(name, switch (name) {
                        case "i", "j" -> Long.valueOf(value);
                        case "b" -> Boolean.valueOf(value);
                        default -> value;
                    }));
                    assertThat(SmallWorld.holds(condition, values)).as("%s with %s", condition, values).isTrue();
                }
                case Unsatisfiable() -> {
                    unsatisfiable++;
                    assertThat(expected).as("%s claimed unsatisfiable", condition).isFalse();
                }
                case Undecided() -> { }
            }
        }
        assertThat(satisfiable).isGreaterThan(500);
        assertThat(unsatisfiable).isGreaterThan(500);
        assertThat(satisfiable + unsatisfiable).as("decided").isGreaterThan(5850);
    }

    /** Only "x" appears in conditions, and two variables need no more than two other texts. */
    private static final List<String> TEXTS = List.of("\"x\"", "p", "q");

    private static boolean bruteForce(Condition condition) {
        for (long i = -4; i <= 4; i++) {
            for (long j = -4; j <= 4; j++) {
                for (String s : List.of("A", "B", "C")) {
                    for (boolean b : List.of(true, false)) {
                        for (String t : TEXTS) {
                            for (String u : TEXTS) {
                                if (SmallWorld.holds(condition, Map.of("i", i, "j", j, "s", s, "b", b, "t", t, "u", u))) {
                                    return true;
                                }
                            }
                        }
                    }
                }
            }
        }
        return false;
    }

    private static String randomCondition(Random random, int depth) {
        if (depth > 0 && random.nextInt(5) > 0) {
            String left = randomCondition(random, depth - 1);
            String right = randomCondition(random, depth - 1);
            return switch (random.nextInt(5)) {
                case 0 -> "(" + left + " OR " + right + ")";
                case 1 -> "NOT (" + left + ")";
                default -> "(" + left + " AND " + right + ")";
            };
        }
        List<String> operators = new ArrayList<>(List.of("=", "!=", "<", "<=", ">", ">="));
        return switch (random.nextInt(7)) {
            case 0 -> "s " + operators.get(random.nextInt(2)) + " " + "ABC".charAt(random.nextInt(3));
            case 1 -> "b " + operators.get(random.nextInt(2)) + " " + random.nextBoolean();
            case 2 -> "i " + operators.get(random.nextInt(6)) + " " + (random.nextInt(9) - 4);
            case 3 -> "j " + operators.get(random.nextInt(6)) + " " + (random.nextInt(9) - 4);
            case 4 -> "t " + operators.get(random.nextInt(2)) + " u";
            case 5 -> (random.nextBoolean() ? "t " : "u ") + operators.get(random.nextInt(2)) + " \"x\"";
            default -> (random.nextInt(5) - 2) + " * i + " + (random.nextInt(5) - 2) + " * j "
                    + operators.get(random.nextInt(6)) + " " + (random.nextInt(9) - 4);
        };
    }
}
