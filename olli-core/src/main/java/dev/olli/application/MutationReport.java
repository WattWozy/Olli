package dev.olli.application;

import dev.olli.domain.mutation.MutationGate;
import dev.olli.domain.mutation.MutationScore;
import java.util.Map;

/**
 * @param scores   by class name of the test group
 * @param problems why test groups could not be measured, by class name
 */
public record MutationReport(MutationGate gate, Map<String, MutationScore> scores, Map<String, String> problems) {

    public boolean passed() {
        return problems.isEmpty() && scores.values().stream().allMatch(gate::accepts);
    }
}
