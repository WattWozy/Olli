package dev.olli.domain.finding;

import java.util.List;

/**
 * A broken rule, tied to the requirement that defines it.
 *
 * @param subjects the spec IDs and class names it is about
 */
public record Finding(Severity severity, String requirement, SourceLocation location, String message,
                      List<String> subjects) {

    public Finding(Severity severity, String requirement, SourceLocation location, String message) {
        this(severity, requirement, location, message, List.of());
    }

    public Finding about(List<String> subjects) {
        return new Finding(severity, requirement, location, message, List.copyOf(subjects));
    }

    public Finding about(String subject) {
        return about(List.of(subject));
    }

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
