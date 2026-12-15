package dev.olli.domain.logic;

import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.stream.Collectors;

/** A sum of variables with coefficients, plus a constant. Zero coefficients are dropped. */
record Linear(Map<String, Fraction> coefficients, Fraction constant) {

    static Linear constant(Fraction value) {
        return new Linear(Map.of(), value);
    }

    static Linear variable(String name) {
        return new Linear(Map.of(name, Fraction.ONE), Fraction.ZERO);
    }

    Linear add(Linear other) {
        Map<String, Fraction> sum = new TreeMap<>(coefficients);
        other.coefficients.forEach((name, factor) -> sum.merge(name, factor, Fraction::add));
        sum.values().removeIf(factor -> factor.signum() == 0);
        return new Linear(sum, constant.add(other.constant));
    }

    Linear multiply(Fraction factor) {
        if (factor.signum() == 0) {
            return constant(Fraction.ZERO);
        }
        Map<String, Fraction> product = new TreeMap<>();
        coefficients.forEach((name, coefficient) -> product.put(name, coefficient.multiply(factor)));
        return new Linear(product, constant.multiply(factor));
    }

    Linear subtract(Linear other) {
        return add(other.multiply(Fraction.ONE.negate()));
    }

    /** The value, or empty if a variable has none. */
    Optional<Fraction> evaluate(Map<String, Fraction> values) {
        Fraction result = constant;
        for (var entry : coefficients.entrySet()) {
            Fraction value = values.get(entry.getKey());
            if (value == null) {
                return Optional.empty();
            }
            result = result.add(entry.getValue().multiply(value));
        }
        return Optional.of(result);
    }

    /** The same text for equal expressions, however they were written. */
    @Override
    public String toString() {
        if (coefficients.isEmpty()) {
            return constant.toString();
        }
        String sum = new TreeMap<>(coefficients).entrySet().stream()
                .map(entry -> entry.getValue().equals(Fraction.ONE) ? entry.getKey()
                        : entry.getValue() + " * " + entry.getKey())
                .collect(Collectors.joining(" + "));
        return constant.signum() == 0 ? sum : sum + " + " + constant;
    }
}
