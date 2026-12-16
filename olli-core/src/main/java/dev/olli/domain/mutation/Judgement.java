package dev.olli.domain.mutation;

import java.util.List;
import java.util.Map;

/**
 * @param verdicts by class name of the test group
 * @param unused   allowed faults that no longer survive anywhere
 */
public record Judgement(Map<String, Verdict> verdicts, List<EquivalentMutant> unused) {

    public boolean accepted() {
        return verdicts.values().stream().allMatch(Verdict::accepted);
    }
}
