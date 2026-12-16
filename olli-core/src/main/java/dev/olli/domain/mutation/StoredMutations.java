package dev.olli.domain.mutation;

import dev.olli.domain.finding.SourceLocation;

/** @param upToDate false if a source file changed since the measurement */
public record StoredMutations(Mutations mutations, SourceLocation location, boolean upToDate) {
}
