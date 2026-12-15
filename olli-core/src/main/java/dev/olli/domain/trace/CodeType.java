package dev.olli.domain.trace;

import dev.olli.domain.finding.SourceLocation;
import java.util.List;
import java.util.Optional;

/** A top-level type in the code roots. It is a use case if it declares {@code @UseCase} or {@code @Spec}. */
public record CodeType(String name, SourceLocation location, Optional<List<String>> specIds, boolean useCase) {
}
