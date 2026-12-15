package dev.olli.domain.glossary;

import java.util.Map;

/** A glossary file as read, before validation. */
public record RawGlossary(String file, Map<String, Object> content) {
}
