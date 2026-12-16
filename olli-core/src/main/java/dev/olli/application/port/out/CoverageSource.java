package dev.olli.application.port.out;

import dev.olli.domain.coverage.StoredCoverage;
import java.util.Optional;

public interface CoverageSource {

    /** What was last measured, if anything. */
    Optional<StoredCoverage> load();
}
