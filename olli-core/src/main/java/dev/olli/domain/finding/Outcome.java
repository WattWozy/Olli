package dev.olli.domain.finding;

import java.util.List;

/** Whatever could be read, plus the problems met on the way. */
public record Outcome<T>(T value, List<Finding> findings) {

    public Outcome {
        findings = List.copyOf(findings);
    }
}
