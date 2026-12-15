package dev.olli.domain.glossary;

import java.util.Map;

/** The vocabulary of one bounded context (GLOS-01). */
public record Glossary(String context, Map<String, Term> terms, Map<String, Event> events,
                       Map<String, GlossaryFunction> functions) {
}
