package dev.olli.domain.spec;

import java.util.List;

/** The half of a spec that people read and sign off (SPEC-03). */
public record BusinessLayer(List<String> given, List<String> when, List<String> then) {
}
