package dev.olli.application.port;

import dev.olli.domain.finding.Outcome;
import dev.olli.domain.trace.DeclaredTypes;

public interface DeclaredLinkSource {

    Outcome<DeclaredTypes> load();
}
