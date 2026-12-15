package dev.olli.domain.glossary;

import java.util.List;
import java.util.Map;

/**
 * Business synonyms → canonical term → type → domain element (GLOS-02).
 * Enums have synonyms per value, other types per term.
 */
public record Term(String name, TermType type, List<String> values, List<String> synonyms,
                   Map<String, List<String>> valueSynonyms, String domain) {
}
