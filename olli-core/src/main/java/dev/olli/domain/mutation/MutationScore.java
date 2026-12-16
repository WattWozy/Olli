package dev.olli.domain.mutation;

import java.util.List;
import java.util.stream.Stream;

/** Which faults in the code it runs a test group noticed. {@link MutationGate} decides whether that is enough. */
public record MutationScore(List<Mutant> killed, List<Mutant> survivors) {

    public MutationScore {
        killed = List.copyOf(killed);
        survivors = List.copyOf(survivors);
    }

    Stream<Mutant> all() {
        return Stream.concat(killed.stream(), survivors.stream());
    }
}
