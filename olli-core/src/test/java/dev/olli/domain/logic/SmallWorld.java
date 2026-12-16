package dev.olli.domain.logic;

import dev.olli.domain.predicate.Condition;
import dev.olli.domain.predicate.Expression;
import java.util.Map;

/** A deliberately naive evaluator, independent of the solver, to check the solver against. */
final class SmallWorld {

    private SmallWorld() {
    }

    static boolean holds(Condition condition, Map<String, Object> values) {
        return switch (condition) {
            case Condition.And(var left, var right) -> holds(left, values) && holds(right, values);
            case Condition.Or(var left, var right) -> holds(left, values) || holds(right, values);
            case Condition.Not(var inner) -> !holds(inner, values);
            case Condition.Comparison(var left, var operator, var right) -> {
                Object l = value(left, values);
                Object r = value(right, values);
                yield switch (operator) {
                    case EQUAL -> l.equals(r);
                    case NOT_EQUAL -> !l.equals(r);
                    case LESS -> (Long) l < (Long) r;
                    case LESS_OR_EQUAL -> (Long) l <= (Long) r;
                    case GREATER -> (Long) l > (Long) r;
                    case GREATER_OR_EQUAL -> (Long) l >= (Long) r;
                };
            }
        };
    }

    private static Object value(Expression expression, Map<String, Object> values) {
        return switch (expression) {
            case Expression.NumberLiteral(var number) -> number.longValueExact();
            case Expression.BooleanLiteral(var bool) -> bool;
            case Expression.TextLiteral(var text) -> '"' + text + '"';
            case Expression.Reference(var name) -> values.getOrDefault(name, name);
            case Expression.Arithmetic(var operator, var left, var right) -> {
                long l = (Long) value(left, values);
                long r = (Long) value(right, values);
                yield switch (operator) {
                    case ADD -> l + r;
                    case SUBTRACT -> l - r;
                    case MULTIPLY -> l * r;
                    case DIVIDE -> throw new UnsupportedOperationException();
                };
            }
            default -> throw new UnsupportedOperationException();
        };
    }
}
