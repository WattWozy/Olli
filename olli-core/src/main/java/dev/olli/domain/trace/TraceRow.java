package dev.olli.domain.trace;

import dev.olli.domain.coverage.Footprint;
import dev.olli.domain.mutation.Verdict;
import dev.olli.domain.spec.Spec;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;

/**
 * One spec and everything that belongs to it. A healthy row has one test group and one use case.
 *
 * @param footprint the code its tests run (CODE-04), empty if that is not known
 * @param mutation  how well its tests notice faults (TEST-06), empty if that is not known
 */
public record TraceRow(Spec spec, List<TestType> testGroups, List<CodeType> useCases, Optional<Footprint> footprint,
                       Optional<Verdict> mutation) {

    public TraceRow(Spec spec, List<TestType> testGroups, List<CodeType> useCases) {
        this(spec, testGroups, useCases, Optional.empty(), Optional.empty());
    }

    public TraceRow withFootprint(Footprint measured) {
        return new TraceRow(spec, testGroups, useCases, Optional.of(measured), mutation);
    }

    public TraceRow withMutation(Verdict verdict) {
        return new TraceRow(spec, testGroups, useCases, footprint, Optional.of(verdict));
    }

    boolean mentions(String query) {
        return spec.id().equals(query)
                || footprint.filter(found -> found.touches(query)).isPresent()
                || Stream.concat(testGroups.stream().map(TestType::name), useCases.stream().map(CodeType::name))
                        .anyMatch(name -> name.equals(query) || name.endsWith("." + query));
    }
}
