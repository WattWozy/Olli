package dev.olli.domain.trace;

import dev.olli.domain.finding.SourceLocation;
import java.util.List;
import java.util.Optional;

/** A type in the code roots. It is a use case if it declares {@code @UseCase} or {@code @Spec}. */
public record CodeType(String name, SourceLocation location, Optional<List<String>> specIds, boolean useCase,
                       Kind kind, List<Supertype> supertypes, List<String> methods) {

    /** CLASS covers everything that can be instantiated, including records and enums. */
    public enum Kind { CLASS, ABSTRACT_CLASS, INTERFACE }

    /**
     * @param candidates  qualified names the supertype could have, since source alone may not settle it
     * @param isInterface whether it is known to be an interface from how it is declared
     */
    public record Supertype(List<String> candidates, boolean isInterface) {
    }
}
