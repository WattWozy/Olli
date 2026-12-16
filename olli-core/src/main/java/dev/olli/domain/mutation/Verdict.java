package dev.olli.domain.mutation;

import java.util.List;

/**
 * What the gate says about one test group (TEST-06). Allowed faults are left out of all numbers.
 *
 * @param ownSurvivors    faults it missed on lines that no other spec's tests run
 * @param sharedSurvivors faults it missed on lines that other specs' tests run too
 * @param unnoticed       those shared survivors that every other spec's tests missed too
 * @param allowed         faults it missed that are known to be equivalent
 */
public record Verdict(List<Mutant> ownSurvivors, List<Mutant> sharedSurvivors, List<Mutant> unnoticed,
                      List<Allowed> allowed,
                      int killed, int total, int sharedKilled, int sharedTotal, boolean accepted) {

    public record Allowed(Mutant mutant, String reason) {
    }

    public int percent() {
        return total == 0 ? accepted ? 100 : 0 : percent(killed, total);
    }

    public int sharedPercent() {
        return percent(sharedKilled, sharedTotal);
    }

    /** Rounded down, so a score is never shown as reaching a minimum it misses. */
    static int percent(int killed, int total) {
        return total == 0 ? 100 : (int) (100L * killed / total);
    }
}
