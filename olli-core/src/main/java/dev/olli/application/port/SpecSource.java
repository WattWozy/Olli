package dev.olli.application.port;

import dev.olli.domain.finding.Outcome;
import dev.olli.domain.spec.RawScenario;
import java.util.List;

public interface SpecSource {

    Outcome<List<RawScenario>> load();
}
