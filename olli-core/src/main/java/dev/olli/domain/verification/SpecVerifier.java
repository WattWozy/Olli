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

/** Compares specs with each other by proof, not by guess (SPEC-05 to SPEC-07, ADRs 0026 and 0027). */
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
                .map(spec -> new Rule(spec, spec.compiled().get()))
                .filter(verifier::canApply).toList();
        for (int later = 1; later < rules.size(); later++) {
            for (Rule earlier : rules.subList(0, later)) {
                if (rules.get(later).answersTheSameEventAs(earlier)) {
                    verifier.checkContradiction(earlier, rules.get(later));
                    verifier.checkRedundancy(earlier, rules.get(later));
                }
            }
        }
        List<Rule> remaining = new ArrayList<>(rules);
        while (!remaining.isEmpty()) {
            Rule first = remaining.getFirst();
            List<Rule> sameEvent = remaining.stream().filter(first::answersTheSameEventAs).toList();
            verifier.findings.addAll(new Completeness(glossaries.get(first.spec().context()))
                    .hints(first.spec().location(), first.layer().event(),
                            sameEvent.stream().map(rule -> rule.layer().given()).toList()));
            remaining.removeAll(sameEvent);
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
                            later.spec().location(), names + ", " + describe(example))
                            .about(List.of(later.spec().id(), earlier.spec().id())));
                    case Undecided() -> findings.add(Finding.warning("SPEC-05", later.spec().location(),
                            "cannot decide whether " + names).about(List.of(later.spec().id(), earlier.spec().id())));
                    case Unsatisfiable() -> { }
                }
            }
        }
    }

    /** A Given that is always false would make a spec agree with everything, so it is reported and left out. */
    private boolean canApply(Rule rule) {
        if (solve(rule, rule.layer().given()) instanceof Unsatisfiable) {
            findings.add(Finding.warning("SPEC-06", rule.spec().location(),
                    rule.spec().id() + " can never apply: its Given is always false").about(rule.spec().id()));
            return false;
        }
        return true;
    }

    private void checkRedundancy(Rule earlier, Rule later) {
        if (implies(earlier, later)) {
            reportRedundant(later, earlier);
        } else if (implies(later, earlier)) {
            reportRedundant(earlier, later);
        }
    }

    private void reportRedundant(Rule rule, Rule because) {
        findings.add(Finding.warning("SPEC-06", rule.spec().location(),
                rule.spec().id() + " is redundant: " + because.spec().id() + " already implies it")
                .about(rule.spec().id()));
    }

    /** Whether the general rule applies whenever the special one does, with at least the same outcome. */
    private boolean implies(Rule general, Rule special) {
        if (special.spec().status() == SpecStatus.APPROVED && general.spec().status() != SpecStatus.APPROVED) {
            return false;
        }
        Condition given = special.layer().given();
        return isImpossible(special, new Condition.And(given, new Condition.Not(general.layer().given())))
                && special.layer().then().stream().allMatch(effect -> general.layer().then().stream()
                        .filter(other -> other.target().equals(effect.target()))
                        .anyMatch(other -> isImpossible(special, new Condition.And(given, different(effect, other)))));
    }

    /** Undecided counts as possible, so redundancy is only ever reported when proven. */
    private boolean isImpossible(Rule rule, Condition condition) {
        return solve(rule, condition) instanceof Unsatisfiable;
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
