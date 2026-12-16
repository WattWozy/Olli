package dev.olli.domain.mutation;

import dev.olli.domain.coverage.CodeLines;

/**
 * A fault that changes nothing observable, so no test can notice it. A person decides this and says why.
 * The code identifies the line, so that the entry survives edits elsewhere and becomes void when the line changes.
 *
 * @param className simple or qualified name of the top-level class
 * @param code      the source line, without indentation
 * @param change    as reported, such as "negated conditional"
 */
public record EquivalentMutant(String className, String code, String change, String reason) {

    public EquivalentMutant {
        require("class", className);
        require("code", code);
        require("change", change);
        require("reason", reason);
    }

    private static void require(String name, String value) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("every entry of mutation.equivalent-mutants needs a " + name);
        }
    }

    boolean matches(Mutant mutant) {
        return CodeLines.isFileOf(mutant.file(), className) && mutant.code().equals(code.strip())
                && mutant.change().equals(change.strip());
    }

    @Override
    public String toString() {
        return className + " '" + code + "' " + change;
    }
}
