package dev.olli.domain.predicate;

import java.util.List;

/** The machine-checked half of a spec (SPEC-03). */
public record CompiledLayer(Condition given, String event, List<Effect> then) {
}
