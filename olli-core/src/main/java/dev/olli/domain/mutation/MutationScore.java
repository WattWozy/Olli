package dev.olli.domain.mutation;

import java.util.List;

/**
 * How many faults in the code it runs a test group notices.
 *
 * @param survivors the faults it did not notice
 */
public record MutationScore(int killed, int total, List<Mutant> survivors) {

    public MutationScore {
        survivors = List.copyOf(survivors);
    }

    /** Rounded down, so a score is never shown as reaching a minimum it misses. */
    public int percent() {
        return total == 0 ? 0 : (int) (100L * killed / total);
    }
}
