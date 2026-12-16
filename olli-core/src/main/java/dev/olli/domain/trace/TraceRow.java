package dev.olli.domain.trace;

import dev.olli.domain.coverage.CodeLines;
import dev.olli.domain.spec.Spec;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;

/**
 * One spec and everything that belongs to it. A healthy row has one test group and one use case.
 *
 * @param footprint the code its tests run (CODE-04), empty if that is not known
 */
public record TraceRow(Spec spec, List<TestType> testGroups, List<CodeType> useCases, Optional<CodeLines> footprint) {

    public TraceRow(Spec spec, List<TestType> testGroups, List<CodeType> useCases) {
        this(spec, testGroups, useCases, Optional.empty());
    }

    public TraceRow withFootprint(CodeLines lines) {
        return new TraceRow(spec, testGroups, useCases, Optional.of(lines));
    }

    boolean mentions(String query) {
        return spec.id().equals(query)
                || footprint.filter(lines -> lines.touches(query)).isPresent()
                || Stream.concat(testGroups.stream().map(TestType::name), useCases.stream().map(CodeType::name))
                        .anyMatch(name -> name.equals(query) || name.endsWith("." + query));
    }
}
