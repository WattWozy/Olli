package dev.olli.domain.coverage;

import java.util.Collections;
import java.util.Set;
import java.util.TreeSet;

/**
 * The code a test group exercises (CODE-04).
 *
 * @param lines      the lines it runs
 * @param interfaces qualified names of the interfaces it touches: covered code calls them, or covered code
 *                   implements them, including fakes in the tests (ADR 0035)
 */
public record Footprint(CodeLines lines, Set<String> interfaces) {

    public static final Footprint NONE = new Footprint(CodeLines.NONE, Set.of());

    public Footprint {
        interfaces = Collections.unmodifiableSortedSet(new TreeSet<>(interfaces));
    }

    public Footprint plus(Footprint other) {
        Set<String> both = new TreeSet<>(interfaces);
        both.addAll(other.interfaces);
        return new Footprint(lines.plus(other.lines), both);
    }

    /** @param name simple or qualified name of a class or interface */
    public boolean touches(String name) {
        return lines.touches(name)
                || interfaces.stream().anyMatch(found -> found.equals(name) || found.endsWith("." + name));
    }
}
