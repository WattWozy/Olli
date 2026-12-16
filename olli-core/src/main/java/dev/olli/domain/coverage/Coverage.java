package dev.olli.domain.coverage;

import java.util.Map;

/**
 * What the test groups ran when they were last measured (CODE-04).
 *
 * @param sources    fingerprint of the sources that were measured
 * @param executable every line that can run
 * @param footprints the lines each test group ran, by its class name
 */
public record Coverage(String sources, CodeLines executable, Map<String, CodeLines> footprints) {

    public Coverage {
        footprints = Map.copyOf(footprints);
    }
}
