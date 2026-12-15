package dev.olli.domain.predicate;

public sealed interface Condition {

    record Comparison(Expression left, ComparisonOperator operator, Expression right) implements Condition {
    }

    record And(Condition left, Condition right) implements Condition {
    }

    record Or(Condition left, Condition right) implements Condition {
    }

    record Not(Condition condition) implements Condition {
    }
}
