package dev.olli.domain.trace;

import dev.olli.domain.finding.SourceLocation;
import java.util.List;
import java.util.Optional;

/**
 * A top-level class in the test roots and what it declares.
 *
 * @param specIds     empty if there is no {@code @Spec}
 * @param activeTests test methods that are not disabled
 */
public record TestType(String name, SourceLocation location, Optional<List<String>> specIds,
                       Optional<String> technicalReason, int tests, int activeTests) {
}
