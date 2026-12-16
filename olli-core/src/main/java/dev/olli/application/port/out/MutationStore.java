package dev.olli.application.port.out;

import dev.olli.domain.mutation.Mutations;

public interface MutationStore extends MutationSource {

    /** Fingerprint of the sources as they are now. */
    String sources();

    void save(Mutations mutations);
}
