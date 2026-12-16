package dev.olli.domain.mutation;

import java.util.Map;

/**
 * The scores of the test groups when they were last measured (TEST-06).
 *
 * @param sources fingerprint of the sources that were measured
 * @param scores  by class name of the test group
 */
public record Mutations(String sources, Map<String, MutationScore> scores) {

    public Mutations {
        scores = Map.copyOf(scores);
    }
}
