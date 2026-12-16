package dev.olli.application.port.out;

import dev.olli.domain.coverage.Coverage;

public interface CoverageStore extends CoverageSource {

    /** Fingerprint of the sources as they are now. */
    String sources();

    void save(Coverage coverage);
}
