package dev.olli.domain.logic;

import dev.olli.domain.glossary.Glossary;
import dev.olli.domain.glossary.GlossaryFunction;
import dev.olli.domain.glossary.Term;
import dev.olli.domain.glossary.TermType;
import dev.olli.domain.logic.Satisfiability.Satisfiable;
import dev.olli.domain.logic.Satisfiability.Undecided;
import dev.olli.domain.logic.Satisfiability.Unsatisfiable;
import dev.olli.domain.predicate.ComparisonOperator;
import dev.olli.domain.predicate.Condition.Comparison;
import dev.olli.domain.predicate.Expression;
import dev.olli.domain.predicate.Expression.Arithmetic;
import dev.olli.domain.predicate.Expression.BooleanLiteral;
import dev.olli.domain.predicate.Expression.DateLiteral;
import dev.olli.domain.predicate.Expression.FunctionCall;
import dev.olli.domain.predicate.Expression.NumberLiteral;
import dev.olli.domain.predicate.Expression.Reference;
import dev.olli.domain.predicate.Expression.TextLiteral;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;

/**
 * Decides whether a list of comparisons can all be true together. Numbers and dates become linear
 * inequalities. Enums, booleans and texts take one of finitely many values that matter.
 * A function call is a variable of its own: nothing is known about what it returns, except that equal
 * arguments give equal results.
 */
final class Situation {

    private static final List<String> BOOLEANS = List.of("true", "false");

    /** One side of a comparison between enums, booleans or texts. */
    private record Operand(String text, boolean variable) {
    }

    private record Choice(Operand left, boolean equal, Operand right) {

        private boolean allowedBy(Map<String, String> values) {
            String l = left.variable() ? values.get(left.text()) : left.text();
            String r = right.variable() ? values.get(right.text()) : right.text();
            return l == null || r == null || l.equals(r) == equal;
        }
    }

    private final Glossary glossary;
    private final List<Inequality> inequalities = new ArrayList<>();
    private final List<Choice> choices = new ArrayList<>();
    private final Set<String> integers = new HashSet<>();
    private final Set<String> dates = new HashSet<>();
    private final Map<String, TermType> choiceVariables = new LinkedHashMap<>();
    private final Set<String> texts = new LinkedHashSet<>();
    private final Map<String, FunctionCall> calls = new LinkedHashMap<>();

    Situation(Glossary glossary, List<Comparison> comparisons) {
        this.glossary = glossary;
        comparisons.forEach(this::add);
    }

    static boolean isNumeric(Glossary glossary, Comparison comparison) {
        return isNumeric(glossary, comparison.left()) && isNumeric(glossary, comparison.right());
    }

    Satisfiability solve() {
        Map<String, String> chosen = new HashMap<>();
        if (!choose(List.copyOf(choiceVariables.keySet()), 0, chosen)) {
            return new Unsatisfiable();
        }
        return switch (new LinearSystem(integers).solve(inequalities)) {
            case LinearSystem.Result.Impossible() -> new Unsatisfiable();
            case LinearSystem.Result.Unknown() -> new Undecided();
            case LinearSystem.Result.Solved(var numbers) -> functionsAreConsistent(chosen, numbers)
                    ? new Satisfiable(example(chosen, numbers)) : new Undecided();
        };
    }

    private void add(Comparison comparison) {
        if (!isNumeric(glossary, comparison)) {
            choices.add(new Choice(operand(comparison.left()), comparison.operator() == ComparisonOperator.EQUAL,
                    operand(comparison.right())));
            return;
        }
        Linear left = linear(comparison.left());
        Linear right = linear(comparison.right());
        switch (comparison.operator()) {
            case LESS -> inequalities.add(Inequality.of(left, right, true));
            case LESS_OR_EQUAL -> inequalities.add(Inequality.of(left, right, false));
            case GREATER -> inequalities.add(Inequality.of(right, left, true));
            case GREATER_OR_EQUAL -> inequalities.add(Inequality.of(right, left, false));
            case EQUAL -> {
                inequalities.add(Inequality.of(left, right, false));
                inequalities.add(Inequality.of(right, left, false));
            }
            case NOT_EQUAL -> throw new IllegalArgumentException("split != into < and > first");
        }
    }

    private static boolean isNumeric(Glossary glossary, Expression expression) {
        return switch (expression) {
            case NumberLiteral number -> true;
            case DateLiteral date -> true;
            case Arithmetic arithmetic -> true;
            case TextLiteral text -> false;
            case BooleanLiteral bool -> false;
            case Reference(var name) -> glossary.terms().containsKey(name)
                    && isNumeric(glossary.terms().get(name).type());
            case FunctionCall(var name, var arguments) -> isNumeric(glossary.functions().get(name).returns());
        };
    }

    private static boolean isNumeric(TermType type) {
        return switch (type) {
            case INTEGER, DECIMAL, MONEY, DATE -> true;
            case ENUM, BOOLEAN, TEXT -> false;
        };
    }

    private Linear linear(Expression expression) {
        return switch (expression) {
            case NumberLiteral(var value) -> Linear.constant(Fraction.of(value));
            case DateLiteral(var value) -> Linear.constant(Fraction.of(value.toEpochDay()));
            case Reference(var name) -> number(name, glossary.terms().get(name).type());
            case FunctionCall call -> number(register(call), glossary.functions().get(call.name()).returns());
            case Arithmetic(var operator, var l, var r) -> {
                Linear left = linear(l);
                Linear right = linear(r);
                yield switch (operator) {
                    case ADD -> left.add(right);
                    case SUBTRACT -> left.subtract(right);
                    case MULTIPLY -> left.coefficients().isEmpty()
                            ? right.multiply(left.constant()) : left.multiply(right.constant());
                    case DIVIDE -> left.multiply(Fraction.ONE.divide(right.constant()));
                };
            }
            case TextLiteral text -> throw new IllegalArgumentException("not a number: " + text);
            case BooleanLiteral bool -> throw new IllegalArgumentException("not a number: " + bool);
        };
    }

    private Linear number(String variable, TermType type) {
        if (type == TermType.INTEGER || type == TermType.DATE) {
            integers.add(variable);
        }
        if (type == TermType.DATE) {
            dates.add(variable);
        }
        return Linear.variable(variable);
    }

    private Operand operand(Expression expression) {
        return switch (expression) {
            case BooleanLiteral(var value) -> new Operand(String.valueOf(value), false);
            case TextLiteral(var value) -> {
                texts.add('"' + value + '"');
                yield new Operand('"' + value + '"', false);
            }
            case Reference(var name) -> {
                Term term = glossary.terms().get(name);
                // A name that is not a term is an enum value.
                yield term == null ? new Operand(name, false) : choice(name, term.type());
            }
            case FunctionCall call -> choice(register(call), glossary.functions().get(call.name()).returns());
            default -> throw new IllegalArgumentException("not a choice: " + expression);
        };
    }

    private Operand choice(String variable, TermType type) {
        choiceVariables.put(variable, type);
        return new Operand(variable, true);
    }

    /** Names a call so that calls with equal arguments share one variable. */
    private String register(FunctionCall call) {
        List<String> arguments = call.arguments().stream()
                .map(argument -> argument instanceof DateLiteral(var date) ? date.toString()
                        : isNumeric(glossary, argument) ? linear(argument).toString() : operand(argument).text())
                .toList();
        String name = call.name() + "(" + String.join(", ", arguments) + ")";
        calls.put(name, call);
        return name;
    }

    private boolean choose(List<String> variables, int index, Map<String, String> values) {
        if (choices.stream().anyMatch(choice -> !choice.allowedBy(values))) {
            return false;
        }
        if (index == variables.size()) {
            return true;
        }
        String variable = variables.get(index);
        for (String value : valuesOf(variable)) {
            values.put(variable, value);
            if (choose(variables, index + 1, values)) {
                return true;
            }
        }
        values.remove(variable);
        return false;
    }

    private List<String> valuesOf(String variable) {
        return switch (choiceVariables.get(variable)) {
            case BOOLEAN -> BOOLEANS;
            case ENUM -> glossary.terms().get(variable).values();
            default -> {
                // Any text not mentioned is as good as any other. One per variable is enough for all of them to
                // differ, and every variable may take each of them, because two unknown texts can be equal.
                List<String> values = new ArrayList<>(texts);
                choiceVariables.forEach((name, type) -> {
                    if (type == TermType.TEXT) {
                        values.add("(any other text for " + name + ")");
                    }
                });
                yield values;
            }
        };
    }

    /** Calls were solved as unrelated variables. Different results are only possible for different arguments. */
    private boolean functionsAreConsistent(Map<String, String> chosen, Map<String, Fraction> numbers) {
        List<String> names = List.copyOf(calls.keySet());
        for (int i = 0; i < names.size(); i++) {
            for (int j = i + 1; j < names.size(); j++) {
                FunctionCall first = calls.get(names.get(i));
                FunctionCall second = calls.get(names.get(j));
                if (first.name().equals(second.name())
                        && differ(names.get(i), names.get(j), chosen, numbers)
                        && !canHaveDifferentArguments(first, second, chosen, numbers)) {
                    return false;
                }
            }
        }
        return true;
    }

    private static boolean differ(String first, String second, Map<String, String> chosen,
                                  Map<String, Fraction> numbers) {
        Object left = chosen.containsKey(first) ? chosen.get(first) : numbers.get(first);
        Object right = chosen.containsKey(second) ? chosen.get(second) : numbers.get(second);
        return left != null && right != null && !left.equals(right);
    }

    private boolean canHaveDifferentArguments(FunctionCall first, FunctionCall second, Map<String, String> chosen,
                                              Map<String, Fraction> numbers) {
        GlossaryFunction function = glossary.functions().get(first.name());
        for (int i = 0; i < function.parameters().size(); i++) {
            Expression left = first.arguments().get(i);
            Expression right = second.arguments().get(i);
            if (isNumeric(function.parameters().get(i))) {
                Optional<Fraction> l = linear(left).evaluate(numbers);
                Optional<Fraction> r = linear(right).evaluate(numbers);
                if (l.isEmpty() || r.isEmpty()) {
                    // An argument without a value is unrestricted, unless it is the same expression.
                    if (!linear(left).equals(linear(right))) {
                        return true;
                    }
                } else if (!l.equals(r)) {
                    return true;
                }
            } else {
                Operand l = operand(left);
                Operand r = operand(right);
                String leftValue = l.variable() ? chosen.get(l.text()) : l.text();
                String rightValue = r.variable() ? chosen.get(r.text()) : r.text();
                if (leftValue != null && rightValue != null && !leftValue.equals(rightValue)) {
                    return true;
                }
            }
        }
        return false;
    }

    private Map<String, String> example(Map<String, String> chosen, Map<String, Fraction> numbers) {
        Map<String, String> example = new TreeMap<>(chosen);
        numbers.forEach((name, value) -> example.put(name, dates.contains(name)
                ? LocalDate.ofEpochDay(value.numerator().longValueExact()).toString() : value.toString()));
        return example;
    }
}
