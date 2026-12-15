package dev.olli.application.port.in;

/** @param id a spec ID, or the qualified name of a test group or use case */
public record Selection(Column column, String id) {
}
