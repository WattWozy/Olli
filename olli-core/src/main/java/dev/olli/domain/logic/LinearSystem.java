package dev.olli.domain.logic;

import java.math.BigInteger;
import java.util.ArrayDeque;
import java.util.Collection;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;

/**
 * Solves linear inequalities by Fourier-Motzkin elimination: variables are removed one by one, which keeps
 * the system solvable exactly if it was, and then given values in reverse order.
 */
final class LinearSystem {

    sealed interface Result {

        record Solved(Map<String, Fraction> values) implements Result {
        }

        record Impossible() implements Result {
        }

        /** Too large, or solvable with fractions but no whole-number solution was found. */
        record Unknown() implements Result {
        }
    }

    private static final int MAX_INEQUALITIES = 2_000;

    private record Step(String variable, List<Inequality> bounds) {
    }

    private final Set<String> integers;

    LinearSystem(Set<String> integers) {
        this.integers = integers;
    }

    Result solve(Collection<Inequality> inequalities) {
        Set<Inequality> system = new LinkedHashSet<>();
        for (Inequality inequality : inequalities) {
            if (!add(inequality, system)) {
                return new Result.Impossible();
            }
        }
        Deque<Step> steps = new ArrayDeque<>();
        for (Optional<String> next = cheapest(system); next.isPresent(); next = cheapest(system)) {
            String variable = next.get();
            List<Inequality> bounds = system.stream().filter(i -> i.sum().containsKey(variable)).toList();
            steps.push(new Step(variable, bounds));
            bounds.forEach(system::remove);
            for (Inequality upper : bounds) {
                for (Inequality lower : bounds) {
                    if (upper.coefficient(variable).signum() > 0 && lower.coefficient(variable).signum() < 0
                            && !add(upper.eliminate(variable, lower), system)) {
                        return new Result.Impossible();
                    }
                }
            }
            if (system.size() > MAX_INEQUALITIES) {
                return new Result.Unknown();
            }
        }
        return assign(steps);
    }

    /** @return false if the inequality can never hold */
    private boolean add(Inequality inequality, Set<Inequality> system) {
        Inequality tight = inequality.tighten(integers);
        if (tight.sum().isEmpty()) {
            return tight.holds();
        }
        system.add(tight);
        return true;
    }

    private static Optional<String> cheapest(Set<Inequality> system) {
        Set<String> variables = new TreeSet<>();
        system.forEach(inequality -> variables.addAll(inequality.sum().keySet()));
        return variables.stream().min(Comparator.comparingLong(variable -> {
            long uppers = system.stream().filter(i -> i.coefficient(variable).signum() > 0).count();
            long lowers = system.stream().filter(i -> i.coefficient(variable).signum() < 0).count();
            return uppers * lowers;
        }));
    }

    private Result assign(Deque<Step> steps) {
        Map<String, Fraction> values = new HashMap<>();
        for (Step step : steps) {
            Range range = new Range();
            for (Inequality bound : step.bounds()) {
                // A variable that lost its last inequality during elimination has no step, so any value will do.
                bound.sum().keySet().stream().filter(name -> !name.equals(step.variable()))
                        .forEach(name -> values.putIfAbsent(name, Fraction.ZERO));
                Fraction factor = bound.coefficient(step.variable());
                Linear rest = new Linear(bound.sum(), Fraction.ZERO)
                        .subtract(Linear.variable(step.variable()).multiply(factor));
                Fraction limit = bound.bound().add(rest.evaluate(values).orElseThrow().negate()).divide(factor);
                range.restrict(limit, bound.strict(), factor.signum() > 0);
            }
            Optional<Fraction> value = range.pick(integers.contains(step.variable()));
            if (value.isEmpty()) {
                return new Result.Unknown();
            }
            values.put(step.variable(), value.get());
        }
        return new Result.Solved(values);
    }

    private static final class Range {

        private Fraction lower;
        private boolean lowerStrict;
        private Fraction upper;
        private boolean upperStrict;

        private void restrict(Fraction limit, boolean strict, boolean isUpper) {
            if (isUpper) {
                int order = upper == null ? -1 : limit.compareTo(upper);
                upperStrict = order < 0 ? strict : upperStrict || order == 0 && strict;
                upper = order < 0 ? limit : upper;
            } else {
                int order = lower == null ? 1 : limit.compareTo(lower);
                lowerStrict = order > 0 ? strict : lowerStrict || order == 0 && strict;
                lower = order > 0 ? limit : lower;
            }
        }

        private boolean contains(Fraction value) {
            int aboveLower = lower == null ? 1 : value.compareTo(lower);
            int belowUpper = upper == null ? 1 : upper.compareTo(value);
            return (lowerStrict ? aboveLower > 0 : aboveLower >= 0) && (upperStrict ? belowUpper > 0 : belowUpper >= 0);
        }

        /** Prefers zero, then a whole number near a bound, because the value ends up in a message. */
        private Optional<Fraction> pick(boolean integer) {
            if (contains(Fraction.ZERO)) {
                return Optional.of(Fraction.ZERO);
            }
            Fraction whole = Fraction.whole(lower == null
                    ? upperStrict ? upper.ceiling().subtract(BigInteger.ONE) : upper.floor()
                    : lowerStrict ? lower.floor().add(BigInteger.ONE) : lower.ceiling());
            if (contains(whole)) {
                return Optional.of(whole);
            }
            return integer ? Optional.empty() : Optional.of(lower.add(upper).divide(Fraction.of(2)));
        }
    }
}
