package dev.olli.domain.spec;

import dev.olli.domain.finding.SourceLocation;
import dev.olli.domain.predicate.CompiledLayer;
import java.util.Optional;

/**
 * One scenario with its metadata and both layers (SPEC-01 to SPEC-03, ADR 0008).
 *
 * @param compiled present only if it passed the vocabulary and type checks
 */
public record Spec(String id, String title, String context, String owner, SpecStatus status, String source,
                   BusinessLayer business, Optional<CompiledLayer> compiled, SourceLocation location) {
}
