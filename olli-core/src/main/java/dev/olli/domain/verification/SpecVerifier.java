package dev.olli.domain.verification;

import dev.olli.domain.finding.Finding;
import dev.olli.domain.finding.Severity;
import dev.olli.domain.glossary.Glossary;
import dev.olli.domain.logic.Satisfiability;
import dev.olli.domain.logic.Satisfiability.Satisfiable;
import dev.olli.domain.logic.Satisfiability.Undecided;
import dev.olli.domain.logic.Satisfiability.Unsatisfiable;
import dev.olli.domain.logic.Solver;
import dev.olli.domain.predicate.ArithmeticOperator;
import dev.olli.domain.predicate.CompiledLayer;
import dev.olli.domain.predicate.ComparisonOperator;
import dev.olli.domain.predicate.Condition;
import dev.olli.domain.predicate.Effect;
import dev.olli.domain.predicate.Expression;
import dev.olli.domain.spec.Spec;
import dev.olli.domain.spec.SpecStatus;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/** Compares specs with each other by proof, not by guess (SPEC-05, ADR 0026). */
public final class SpecVerifier {

    /** A spec that can be compared: not deprecated, with a usable compiled layer. */
    private record Rule(Spec spec, CompiledLayer layer) {

        private boolean answersTheSameEventAs(Rule other) {
            return spec.context().equals(other.spec.context()) && layer.event().equals(other.layer.event());
        }
    }

    private final Map<String, Glossary> glossaries;
    private final List<Finding> findings = new ArrayList<>();

    private SpecVerifier(Map<String, Glossary> glossaries) {
        this.glossaries = glossaries;
    }

    public static List<Finding> verify(List<Spec> specs, Map<String, Glossary> glossaries) {
        var verifier = new SpecVerifier(glossaries);
        List<Rule> rules = specs.stream()
                .filter(spec -> spec.status() != SpecStatus.DEPRECATED && spec.compiled().isPresent())
                .map(spec -> new Rule(spec, spec.compiled().get())).toList();
        for (int later = 1; later < rules.size(); later++) {
            for (Rule earlier : rules.subList(0, later)) {
                if (rules.get(later).answersTheSameEventAs(earlier)) {
                    verifier.checkContradiction(earlier, rules.get(later));
                }
            }
        }
        return List.copyOf(verifier.findings);
    }

    /** Two specs contradict if, in some situation both describe, they leave a term with different values. */
    private void checkContradiction(Rule earlier, Rule later) {
        Condition overlap = new Condition.And(earlier.layer().given(), later.layer().given());
        for (Effect first : earlier.layer().then()) {
            for (Effect second : later.layer().then()) {
                if (!first.target().equals(second.target())) {
                    continue;
                }
                String names = later.spec().id() + " contradicts " + earlier.spec().id() + " on " + first.target();
                switch (solve(later, new Condition.And(overlap, different(first, second)))) {
                    case Satisfiable(var example) -> findings.add(new Finding(severity(earlier, later), "SPEC-05",
                            later.spec().location(), names + ", " + describe(example)));
                    case Undecided() -> findings.add(Finding.warning("SPEC-05", later.spec().location(),
                            "cannot decide whether " + names));
                    case Unsatisfiable() -> { }
                }
            }
        }
    }

    private Satisfiability solve(Rule rule, Condition condition) {
        return new Solver(glossaries.get(rule.spec().context())).solve(condition);
    }

    private static Condition different(Effect first, Effect second) {
        return new Condition.Comparison(outcome(first), ComparisonOperator.NOT_EQUAL, outcome(second));
    }

    /** The value a term has afterwards, in terms of the values before. */
    private static Expression outcome(Effect effect) {
        Expression before = new Expression.Reference(effect.target());
        return switch (effect) {
            case Effect.Unchanged unchanged -> before;
            case Effect.Change(var target, var operator, var value) -> switch (operator) {
                case SET -> value;
                case ADD -> new Expression.Arithmetic(ArithmeticOperator.ADD, before, value);
                case SUBTRACT -> new Expression.Arithmetic(ArithmeticOperator.SUBTRACT, before, value);
            };
        };
    }

    private static Severity severity(Rule first, Rule second) {
        boolean approved = first.spec().status() == SpecStatus.APPROVED && second.spec().status() == SpecStatus.APPROVED;
        return approved ? Severity.ERROR : Severity.WARNING;
    }

    private static String describe(Map<String, String> example) {
        return example.isEmpty() ? "in every situation" : "for example when " + example.entrySet().stream()
                .map(entry -> entry.getKey() + " = " + entry.getValue()).collect(Collectors.joining(", "));
    }
}
