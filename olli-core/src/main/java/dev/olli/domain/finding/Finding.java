package dev.olli.domain.finding;

/** A broken rule, tied to the requirement that defines it. */
public record Finding(Severity severity, String requirement, SourceLocation location, String message) {

    public static Finding error(String requirement, SourceLocation location, String message) {
        return new Finding(Severity.ERROR, requirement, location, message);
    }

    public static Finding warning(String requirement, SourceLocation location, String message) {
        return new Finding(Severity.WARNING, requirement, location, message);
    }

    public static Finding hint(String requirement, SourceLocation location, String message) {
        return new Finding(Severity.HINT, requirement, location, message);
    }

    public boolean isError() {
        return severity == Severity.ERROR;
    }
}
