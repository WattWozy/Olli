package dev.olli.application.port.in;

/** Points from a step of a spec to a line in a test group or use case (ADR 0031). */
public record LineLink(Column column, String id, int line) {
}
