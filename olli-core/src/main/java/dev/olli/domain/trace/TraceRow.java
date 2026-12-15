package dev.olli.domain.trace;

import dev.olli.domain.spec.Spec;
import java.util.List;
import java.util.stream.Stream;

/** One spec and everything declared to belong to it. A healthy row has one test group and one use case. */
public record TraceRow(Spec spec, List<TestType> testGroups, List<CodeType> useCases) {

    boolean mentions(String query) {
        return spec.id().equals(query)
                || Stream.concat(testGroups.stream().map(TestType::name), useCases.stream().map(CodeType::name))
                        .anyMatch(name -> name.equals(query) || name.endsWith("." + query));
    }
}
