package dev.olli.domain.trace;

import dev.olli.domain.trace.CodeType.Kind;
import dev.olli.domain.trace.CodeType.Supertype;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/** Finds classes that implement an input port: an interface in a {@code port.in} package (ADR 0020). */
final class InputPorts {

    private static final String PACKAGE = ".port.in.";

    private final Map<String, CodeType> types = new HashMap<>();

    InputPorts(List<CodeType> code) {
        code.forEach(type -> types.putIfAbsent(type.name(), type));
    }

    /** The input port this class implements, directly or through its supertypes. */
    Optional<String> implementedBy(CodeType type) {
        // Types inside a port package describe the port, such as its commands and results.
        if (type.kind() != Kind.CLASS || isInPortPackage(type.name())) {
            return Optional.empty();
        }
        return find(type, new HashSet<>());
    }

    private Optional<String> find(CodeType type, Set<String> visited) {
        if (!visited.add(type.name())) {
            return Optional.empty();
        }
        for (Supertype supertype : type.supertypes()) {
            Optional<String> known = supertype.candidates().stream().filter(types::containsKey).findFirst();
            Optional<String> port = known.or(() -> supertype.candidates().stream()
                            .filter(InputPorts::isInPortPackage).findFirst())
                    .filter(name -> supertype.isInterface() && isInPortPackage(name))
                    .or(() -> known.flatMap(name -> find(types.get(name), visited)));
            if (port.isPresent()) {
                return port;
            }
        }
        return Optional.empty();
    }

    private static boolean isInPortPackage(String name) {
        return ("." + name).contains(PACKAGE);
    }
}
