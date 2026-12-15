package dev.olli.domain.spec;

import dev.olli.domain.finding.SourceLocation;
import java.util.List;

/** A scenario as read, before validation. Tag levels run from feature to scenario; inner levels win. */
public record RawScenario(SourceLocation location, String title, List<List<String>> tagLevels,
                          BusinessLayer business, List<CompiledBlock> compiled) {
}
