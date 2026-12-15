package dev.olli.domain.verification;

import dev.olli.domain.finding.Finding;
import dev.olli.domain.finding.SourceLocation;
import dev.olli.domain.glossary.Glossary;
import dev.olli.domain.glossary.Term;
import dev.olli.domain.glossary.TermType;
import dev.olli.domain.logic.Satisfiability.Unsatisfiable;
import dev.olli.domain.logic.Solver;
import dev.olli.domain.predicate.ComparisonOperator;
import dev.olli.domain.predicate.Condition;
import dev.olli.domain.predicate.Expression;
import dev.olli.domain.predicate.Expression.Reference;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/** Lists combinations of enum values that no spec for an event covers, like gaps in a decision table (SPEC-07). */
final class Completeness {

    private static final int MAX_COMBINATIONS = 1_000;
    private static final int MAX_SHOWN = 10;

    private record Cell(Term term, String value) {

        private Condition condition() {
            return new Condition.Comparison(
                    new Reference(term.name()), ComparisonOperator.EQUAL, new Reference(value));
        }
    }

    private final Glossary glossary;

    Completeness(Glossary glossary) {
        this.glossary = glossary;
    }

    List<Finding> hints(SourceLocation location, String event, List<Condition> givens) {
        Set<Term> terms = new LinkedHashSet<>();
        givens.forEach(given -> collectEnums(given, terms));
        if (terms.isEmpty()) {
            return List.of();
        }
        // Capped at each step, because the product of many enums does not fit in a long.
        long size = terms.stream().mapToLong(term -> term.values().size())
                .reduce(1, (product, values) -> Math.min(product * values, MAX_COMBINATIONS + 1));
        if (size > MAX_COMBINATIONS) {
            return List.of(Finding.hint("SPEC-07", location,
                    event + ": more than " + MAX_COMBINATIONS + " combinations of enum values, too many to check"));
        }
        List<String> gaps = combinations(List.copyOf(terms)).stream()
                .filter(combination -> givens.stream().noneMatch(given -> covers(given, combination)))
                .map(combination -> combination.stream()
                        .map(cell -> cell.term().name() + " = " + cell.value()).collect(Collectors.joining(", ")))
                .toList();
        if (gaps.isEmpty()) {
            return List.of();
        }
        String shown = gaps.stream().limit(MAX_SHOWN).collect(Collectors.joining("; "));
        String more = gaps.size() > MAX_SHOWN ? "; and " + (gaps.size() - MAX_SHOWN) + " more" : "";
        return List.of(Finding.hint("SPEC-07", location, event + ": no spec covers " + shown + more));
    }

    /** Covered means the spec applies in at least one situation with these values, not in all of them. */
    private boolean covers(Condition given, List<Cell> combination) {
        Condition condition = given;
        for (Cell cell : combination) {
            condition = new Condition.And(condition, cell.condition());
        }
        return !(new Solver(glossary).solve(condition) instanceof Unsatisfiable);
    }

    private static List<List<Cell>> combinations(List<Term> terms) {
        List<List<Cell>> combinations = List.of(List.of());
        for (Term term : terms) {
            List<List<Cell>> longer = new ArrayList<>();
            for (List<Cell> combination : combinations) {
                for (String value : term.values()) {
                    List<Cell> extended = new ArrayList<>(combination);
                    extended.add(new Cell(term, value));
                    longer.add(extended);
                }
            }
            combinations = longer;
        }
        return combinations;
    }

    private void collectEnums(Condition condition, Set<Term> terms) {
        switch (condition) {
            case Condition.And(var left, var right) -> {
                collectEnums(left, terms);
                collectEnums(right, terms);
            }
            case Condition.Or(var left, var right) -> {
                collectEnums(left, terms);
                collectEnums(right, terms);
            }
            case Condition.Not(var inner) -> collectEnums(inner, terms);
            case Condition.Comparison(var left, var operator, var right) -> {
                addEnum(left, terms);
                addEnum(right, terms);
            }
        }
    }

    private void addEnum(Expression expression, Set<Term> terms) {
        if (expression instanceof Reference(var name) && glossary.terms().get(name) instanceof Term term
                && term.type() == TermType.ENUM) {
            terms.add(term);
        }
    }
}
