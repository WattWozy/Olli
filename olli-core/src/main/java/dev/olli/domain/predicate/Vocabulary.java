package dev.olli.domain.predicate;

import dev.olli.domain.glossary.Glossary;
import dev.olli.domain.glossary.GlossaryFunction;
import dev.olli.domain.glossary.Term;
import dev.olli.domain.glossary.TermType;
import dev.olli.domain.predicate.Expression.Arithmetic;
import dev.olli.domain.predicate.Expression.FunctionCall;
import dev.olli.domain.predicate.Expression.Reference;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/** Checks that a compiled layer uses only words its glossary defines (SPEC-04). */
public final class Vocabulary {

    private final Glossary glossary;

    public Vocabulary(Glossary glossary) {
        this.glossary = glossary;
    }

    public List<String> problemsIn(CompiledLayer layer) {
        Set<String> problems = new LinkedHashSet<>();
        check(layer.given(), problems);
        if (!glossary.events().containsKey(layer.event())) {
            problems.add("undefined event: " + layer.event());
        }
        layer.then().forEach(effect -> check(effect, problems));
        return List.copyOf(problems);
    }

    private void check(Condition condition, Set<String> problems) {
        switch (condition) {
            case Condition.And(var left, var right) -> {
                check(left, problems);
                check(right, problems);
            }
            case Condition.Or(var left, var right) -> {
                check(left, problems);
                check(right, problems);
            }
            case Condition.Not(var inner) -> check(inner, problems);
            case Condition.Comparison(var left, var operator, var right) -> {
                boolean equality = operator == ComparisonOperator.EQUAL || operator == ComparisonOperator.NOT_EQUAL;
                Optional<Term> leftEnum = enumTerm(left);
                Optional<Term> rightEnum = enumTerm(right);
                if (leftEnum.isPresent()) {
                    checkEnum(leftEnum.get(), equality, right, problems);
                } else if (rightEnum.isPresent()) {
                    checkEnum(rightEnum.get(), equality, left, problems);
                } else {
                    check(left, problems);
                    check(right, problems);
                }
            }
        }
    }

    private void check(Effect effect, Set<String> problems) {
        Term target = glossary.terms().get(effect.target());
        if (target == null) {
            problems.add("undefined term: " + effect.target());
        }
        if (effect instanceof Effect.Change(var name, var operator, var value)) {
            if (target != null && target.type() == TermType.ENUM) {
                checkEnum(target, operator == ChangeOperator.SET, value, problems);
            } else {
                check(value, problems);
            }
        }
    }

    private void checkEnum(Term term, boolean equality, Expression other, Set<String> problems) {
        if (!equality) {
            problems.add(notAnEnumOperation(term));
        } else if (other instanceof Reference(var name) && !glossary.terms().containsKey(name)) {
            if (!term.values().contains(name)) {
                problems.add("undefined value: " + term.name() + " has no '" + name + "'");
            }
        } else if (!enumTerm(other).equals(Optional.of(term))) {
            problems.add(term.name() + " must be compared with one of its values");
        }
    }

    private void check(Expression expression, Set<String> problems) {
        switch (expression) {
            case Reference(var name) -> {
                Term term = glossary.terms().get(name);
                if (term == null) {
                    problems.add("undefined term: " + name);
                } else if (term.type() == TermType.ENUM) {
                    problems.add(notAnEnumOperation(term));
                }
            }
            case Arithmetic(var operator, var left, var right) -> {
                check(left, problems);
                check(right, problems);
            }
            case FunctionCall(var name, var arguments) -> checkCall(name, arguments, problems);
            default -> {
                // literals use no vocabulary
            }
        }
    }

    private void checkCall(String name, List<Expression> arguments, Set<String> problems) {
        GlossaryFunction function = glossary.functions().get(name);
        if (function == null) {
            problems.add("undefined function: " + name);
        } else if (function.parameters().size() != arguments.size()) {
            problems.add(name + " expects " + function.parameters().size() + " argument(s), got " + arguments.size());
        }
        arguments.forEach(argument -> check(argument, problems));
    }

    private Optional<Term> enumTerm(Expression expression) {
        return expression instanceof Reference(var name)
                ? Optional.ofNullable(glossary.terms().get(name)).filter(term -> term.type() == TermType.ENUM)
                : Optional.empty();
    }

    private static String notAnEnumOperation(Term term) {
        return term.name() + " is an enum: use = or !=";
    }
}
