package dev.olli.domain.predicate;

public sealed interface Effect {

    String target();

    record Change(String target, ChangeOperator operator, Expression value) implements Effect {
    }

    record Unchanged(String target) implements Effect {
    }
}
