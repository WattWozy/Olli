package dev.olli.domain.trace;

import dev.olli.domain.finding.SourceLocation;
import java.util.List;
import java.util.Optional;

/**
 * A top-level class in the test roots and what it declares.
 *
 * @param specIds empty if there is no {@code @Spec}
 */
public record TestType(String name, SourceLocation location, Optional<List<String>> specIds,
                       Optional<String> technicalReason, List<TestCase> cases) {

    public int tests() {
        return cases.size();
    }

    /** Test methods that are not disabled. */
    public int activeTests() {
        return (int) cases.stream().filter(TestCase::active).count();
    }
}
