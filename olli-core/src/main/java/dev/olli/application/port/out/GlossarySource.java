package dev.olli.application.port.out;

import dev.olli.domain.finding.Outcome;
import dev.olli.domain.glossary.RawGlossary;
import java.util.List;

public interface GlossarySource {

    Outcome<List<RawGlossary>> load();
}
