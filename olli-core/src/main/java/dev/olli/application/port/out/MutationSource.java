package dev.olli.application.port.out;

import dev.olli.domain.mutation.StoredMutations;
import java.util.Optional;

public interface MutationSource {

    /** What was last measured, if anything. */
    Optional<StoredMutations> load();
}
