package dev.olli.domain.logic;

import java.util.Map;

/** Whether some situation makes a condition true. */
public sealed interface Satisfiability {

    /** @param example values that make the condition true; terms not listed may have any value */
    record Satisfiable(Map<String, String> example) implements Satisfiability {
    }

    /** Proven: no situation makes the condition true. */
    record Unsatisfiable() implements Satisfiability {
    }

    /** Neither an example nor a proof was found. */
    record Undecided() implements Satisfiability {
    }
}
