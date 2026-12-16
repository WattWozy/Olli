package dev.olli.application.port.out;

import dev.olli.domain.coverage.CodeLines;
import dev.olli.domain.coverage.Footprint;

/** Runs the tests of the managed project, one group at a time. */
public interface TestGroupRunner {

    /** NOT_RUN covers everything that keeps the tests from starting, such as code that does not compile. */
    enum Outcome { PASSED, FAILED, NOT_RUN }

    /** @param details why it did not pass, for people to read; empty if it passed */
    record Run(Outcome outcome, String details, Footprint covered) {

        public static Run passed(Footprint covered) {
            return new Run(Outcome.PASSED, "", covered);
        }

        public static Run failed(String details, Footprint covered) {
            return new Run(Outcome.FAILED, details, covered);
        }

        public static Run notRun(String details) {
            return new Run(Outcome.NOT_RUN, details, Footprint.NONE);
        }
    }

    Run run(String testGroup);

    /** Every line of the code that can run. Needs compiled code, so call it after a run. */
    CodeLines executableLines();
}
