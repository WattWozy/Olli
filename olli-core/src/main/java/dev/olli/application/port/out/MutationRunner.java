package dev.olli.application.port.out;

import dev.olli.domain.mutation.MutationScore;

/** Puts faults into the managed project's code and runs one test group against each. */
public interface MutationRunner {

    sealed interface Run {

        record Scored(MutationScore score) implements Run {
        }

        record Failed(String problem) implements Run {
        }
    }

    Run run(String testGroup);
}
