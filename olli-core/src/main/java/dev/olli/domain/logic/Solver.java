package dev.olli.domain.logic;

import dev.olli.domain.glossary.Glossary;
import dev.olli.domain.logic.Satisfiability.Satisfiable;
import dev.olli.domain.logic.Satisfiability.Undecided;
import dev.olli.domain.logic.Satisfiability.Unsatisfiable;
import dev.olli.domain.predicate.ComparisonOperator;
import dev.olli.domain.predicate.Condition;
import dev.olli.domain.predicate.Condition.Comparison;
import java.util.ArrayList;
import java.util.List;

/**
 * Proves whether a condition can be true (ADR 0026). Splits it into alternatives without OR and NOT, and
 * checks each as a {@link Situation}. Expects conditions that passed the vocabulary and type checks.
 */
public final class Solver {

    private static final int MAX_ALTERNATIVES = 10_000;

    private record Pending(Condition condition, boolean negated, Pending next) {
    }

    private record Found(Comparison comparison, Found next) {
    }

    private final Glossary glossary;
    private int alternatives;
    private boolean undecided;

    public Solver(Glossary glossary) {
        this.glossary = glossary;
    }

    public Satisfiability solve(Condition condition) {
        alternatives = 0;
        undecided = false;
        Satisfiable example = explore(new Pending(condition, false, null), null);
        if (example != null) {
            return example;
        }
        return undecided ? new Undecided() : new Unsatisfiable();
    }

    /** @return an example, or null if this branch has none */
    private Satisfiable explore(Pending pending, Found found) {
        if (pending == null) {
            return check(found);
        }
        boolean negated = pending.negated();
        Pending rest = pending.next();
        return switch (pending.condition()) {
            case Condition.Not(var inner) -> explore(new Pending(inner, !negated, rest), found);
            case Condition.And(var left, var right) -> negated
                    ? either(new Pending(left, true, rest), new Pending(right, true, rest), found)
                    : explore(new Pending(left, false, new Pending(right, false, rest)), found);
            case Condition.Or(var left, var right) -> negated
                    ? explore(new Pending(left, true, new Pending(right, true, rest)), found)
                    : either(new Pending(left, false, rest), new Pending(right, false, rest), found);
            case Comparison comparison -> compare(comparison, negated, rest, found);
        };
    }

    private Satisfiable either(Pending first, Pending second, Found found) {
        Satisfiable example = explore(first, found);
        return example != null || alternatives > MAX_ALTERNATIVES ? example : explore(second, found);
    }

    private Satisfiable compare(Comparison comparison, boolean negated, Pending rest, Found found) {
        ComparisonOperator operator = negated ? negate(comparison.operator()) : comparison.operator();
        if (operator == ComparisonOperator.NOT_EQUAL && Situation.isNumeric(glossary, comparison)) {
            return either(
                    new Pending(with(comparison, ComparisonOperator.GREATER), false, rest),
                    new Pending(with(comparison, ComparisonOperator.LESS), false, rest), found);
        }
        return explore(rest, new Found(with(comparison, operator), found));
    }

    private Satisfiable check(Found found) {
        if (++alternatives > MAX_ALTERNATIVES) {
            undecided = true;
            return null;
        }
        List<Comparison> comparisons = new ArrayList<>();
        for (Found current = found; current != null; current = current.next()) {
            comparisons.add(current.comparison());
        }
        Satisfiability result = new Situation(glossary, comparisons).solve();
        if (result instanceof Undecided) {
            undecided = true;
        }
        return result instanceof Satisfiable example ? example : null;
    }

    private static Comparison with(Comparison comparison, ComparisonOperator operator) {
        return new Comparison(comparison.left(), operator, comparison.right());
    }

    private static ComparisonOperator negate(ComparisonOperator operator) {
        return switch (operator) {
            case EQUAL -> ComparisonOperator.NOT_EQUAL;
            case NOT_EQUAL -> ComparisonOperator.EQUAL;
            case LESS -> ComparisonOperator.GREATER_OR_EQUAL;
            case LESS_OR_EQUAL -> ComparisonOperator.GREATER;
            case GREATER -> ComparisonOperator.LESS_OR_EQUAL;
            case GREATER_OR_EQUAL -> ComparisonOperator.LESS;
        };
    }
}
