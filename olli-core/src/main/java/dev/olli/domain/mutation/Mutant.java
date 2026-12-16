package dev.olli.domain.mutation;

/**
 * A deliberate fault in the code.
 *
 * @param change what was changed, such as "negated conditional"
 * @param code   the source line it was put into, without indentation
 */
public record Mutant(String file, int line, String change, String code) {

    @Override
    public String toString() {
        return file + ":" + line + " " + change;
    }
}
