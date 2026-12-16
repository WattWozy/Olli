package dev.olli.application;

import dev.olli.domain.mutation.Judgement;
import java.util.Map;

/**
 * @param judgement of the test groups that could be measured
 * @param problems  why the others could not be, by class name
 */
public record MutationReport(int sharedMinimum, Judgement judgement, Map<String, String> problems) {

    public boolean passed() {
        return problems.isEmpty() && judgement.accepted();
    }
}
