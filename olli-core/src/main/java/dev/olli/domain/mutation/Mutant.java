package dev.olli.domain.mutation;

/** A deliberate fault in the code. @param change what was changed, such as "negated conditional" */
public record Mutant(String file, int line, String change) {

    @Override
    public String toString() {
        return file + ":" + line + " " + change;
    }
}
