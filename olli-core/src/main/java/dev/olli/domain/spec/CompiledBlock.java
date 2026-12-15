package dev.olli.domain.spec;

import dev.olli.domain.predicate.CompiledLine;
import java.util.List;

/** A {@code # compiled} comment block as read (ADR 0013). */
public record CompiledBlock(int line, List<CompiledLine> lines) {
}
