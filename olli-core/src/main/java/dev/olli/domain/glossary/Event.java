package dev.olli.domain.glossary;

import java.util.List;

public record Event(String name, List<String> synonyms, String domain) {
}
