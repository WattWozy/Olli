package dev.olli.domain.predicate;

import dev.olli.domain.glossary.Event;
import dev.olli.domain.glossary.Glossary;
import dev.olli.domain.glossary.Term;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/** Collects the business words for everything a compiled layer mentions, so that people can search by them. */
public final class Mentions {

    private final Glossary glossary;
    private final Set<String> words = new LinkedHashSet<>();

    private Mentions(Glossary glossary) {
        this.glossary = glossary;
    }

    /** Names and synonyms of the terms, enum values and event used. */
    public static Set<String> in(CompiledLayer layer, Glossary glossary) {
        var mentions = new Mentions(glossary);
        mentions.visit(layer.given());
        Event event = glossary.events().get(layer.event());
        mentions.words.add(event.name());
        mentions.words.addAll(event.synonyms());
        for (Effect effect : layer.then()) {
            mentions.visit(new Expression.Reference(effect.target()), Optional.empty());
            if (effect instanceof Effect.Change change) {
                mentions.visit(change.value(), mentions.term(new Expression.Reference(change.target())));
            }
        }
        return mentions.words;
    }

    private void visit(Condition condition) {
        switch (condition) {
            case Condition.And(var left, var right) -> {
                visit(left);
                visit(right);
            }
            case Condition.Or(var left, var right) -> {
                visit(left);
                visit(right);
            }
            case Condition.Not(var inner) -> visit(inner);
            case Condition.Comparison(var left, var operator, var right) -> {
                visit(left, term(right));
                visit(right, term(left));
            }
        }
    }

    /** @param counterpart the term this is compared with or assigned to, which gives an enum value its meaning */
    private void visit(Expression expression, Optional<Term> counterpart) {
        switch (expression) {
            case Expression.Reference reference -> term(reference).ifPresentOrElse(term -> {
                words.add(term.name());
                words.addAll(term.synonyms());
            }, () -> {
                words.add(reference.name());
                counterpart.ifPresent(term ->
                        words.addAll(term.valueSynonyms().getOrDefault(reference.name(), List.of())));
            });
            case Expression.Arithmetic(var operator, var left, var right) -> {
                visit(left, Optional.empty());
                visit(right, Optional.empty());
            }
            case Expression.FunctionCall(var name, var arguments) ->
                    arguments.forEach(argument -> visit(argument, Optional.empty()));
            default -> {
                // literals are not vocabulary
            }
        }
    }

    private Optional<Term> term(Expression expression) {
        return expression instanceof Expression.Reference(var name)
                ? Optional.ofNullable(glossary.terms().get(name)) : Optional.empty();
    }
}
