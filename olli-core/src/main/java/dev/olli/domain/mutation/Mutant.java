package dev.olli.domain.mutation;

/**
 * A deliberate fault in the code.
 *
 * @param id     the same in every run and for every test group, even among similar faults on one line
 * @param change what was changed, such as "negated conditional"
 * @param code   the source line it was put into, without indentation
 */
public record Mutant(String id, String file, int line, String change, String code) {

    @Override
    public String toString() {
        return file + ":" + line + " " + change;
    }
}
