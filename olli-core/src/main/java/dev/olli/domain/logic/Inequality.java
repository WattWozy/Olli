package dev.olli.domain.logic;

import java.math.BigInteger;
import java.util.Map;
import java.util.Set;

/** {@code sum <= bound}, or {@code sum < bound} if strict. The sum has no constant of its own. */
record Inequality(Map<String, Fraction> sum, Fraction bound, boolean strict) {

    /** {@code left <= right}, or {@code left < right} if strict. */
    static Inequality of(Linear left, Linear right, boolean strict) {
        Linear difference = left.subtract(right);
        return new Inequality(difference.coefficients(), difference.constant().negate(), strict);
    }

    Fraction coefficient(String variable) {
        return sum.getOrDefault(variable, Fraction.ZERO);
    }

    /** For an inequality without variables. */
    boolean holds() {
        return strict ? bound.signum() > 0 : bound.signum() >= 0;
    }

    /**
     * Over whole numbers the bound can be rounded down: {@code 2x < 5} means {@code x <= 2}.
     * This is what makes {@code x > 30 AND x < 31} impossible for an integer.
     */
    Inequality tighten(Set<String> integers) {
        if (sum.isEmpty() || !integers.containsAll(sum.keySet())) {
            return this;
        }
        BigInteger denominators = BigInteger.ONE;
        for (Fraction factor : sum.values()) {
            denominators = denominators.multiply(factor.denominator())
                    .divide(denominators.gcd(factor.denominator()));
        }
        BigInteger gcd = BigInteger.ZERO;
        for (Fraction factor : sum.values()) {
            gcd = gcd.gcd(factor.multiply(Fraction.whole(denominators)).numerator());
        }
        Fraction scale = new Fraction(denominators, gcd);
        Fraction scaled = bound.multiply(scale);
        BigInteger limit = strict ? scaled.ceiling().subtract(BigInteger.ONE) : scaled.floor();
        return new Inequality(new Linear(sum, Fraction.ZERO).multiply(scale).coefficients(),
                Fraction.whole(limit), false);
    }

    /** Adds this upper bound on a variable to a lower bound on it, so that the variable cancels out. */
    Inequality eliminate(String variable, Inequality lower) {
        Linear mine = new Linear(sum, bound).multiply(Fraction.ONE.divide(coefficient(variable)));
        Linear other = new Linear(lower.sum, lower.bound)
                .multiply(Fraction.ONE.divide(lower.coefficient(variable).negate()));
        Linear combined = mine.add(other);
        return new Inequality(combined.coefficients(), combined.constant(), strict || lower.strict);
    }
}
