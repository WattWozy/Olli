package dev.olli.application.port.out;

import dev.olli.domain.coverage.CodeLines;
import dev.olli.domain.coverage.Footprint;
import java.util.Optional;

/** Runs the tests of the managed project, one group at a time. */
public interface TestGroupRunner {

    /** @param problem why the run does not count, such as a failing test; empty if it passed */
    record Run(Optional<String> problem, Footprint covered) {

        public static Run passed(Footprint covered) {
            return new Run(Optional.empty(), covered);
        }

        public static Run failed(String problem) {
            return new Run(Optional.of(problem), Footprint.NONE);
        }
    }

    Run run(String testGroup);

    /** Every line of the code that can run. Needs compiled code, so call it after a run. */
    CodeLines executableLines();
}
