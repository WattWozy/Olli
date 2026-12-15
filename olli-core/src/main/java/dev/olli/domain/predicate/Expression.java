package dev.olli.domain.predicate;

import java.math.BigDecimal;
import java.math.MathContext;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public sealed interface Expression {

    /** A glossary term or an enum value; only the glossary can tell which. */
    record Reference(String name) implements Expression {
    }

    record NumberLiteral(BigDecimal value) implements Expression {
    }

    record DateLiteral(LocalDate value) implements Expression {
    }

    record TextLiteral(String value) implements Expression {
    }

    record BooleanLiteral(boolean value) implements Expression {
    }

    record FunctionCall(String name, List<Expression> arguments) implements Expression {
    }

    record Arithmetic(ArithmeticOperator operator, Expression left, Expression right) implements Expression {
    }

    /** The numeric value, if this expression mentions no term. */
    default Optional<BigDecimal> constant() {
        return switch (this) {
            case NumberLiteral number -> Optional.of(number.value());
            case Arithmetic(var operator, var left, var right) -> left.constant().flatMap(
                    l -> right.constant().map(r -> switch (operator) {
                        case ADD -> l.add(r);
                        case SUBTRACT -> l.subtract(r);
                        case MULTIPLY -> l.multiply(r);
                        case DIVIDE -> l.divide(r, MathContext.DECIMAL128);
                    }));
            default -> Optional.empty();
        };
    }
}
