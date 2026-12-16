package dev.olli.domain.coverage;

import dev.olli.domain.finding.SourceLocation;

/** @param upToDate false if a source file changed since the measurement, so line numbers may be wrong */
public record StoredCoverage(Coverage coverage, SourceLocation location, boolean upToDate) {
}
