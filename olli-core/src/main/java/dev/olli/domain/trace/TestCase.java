package dev.olli.domain.trace;

/** @param active false if the test is disabled */
public record TestCase(String name, int line, boolean active) {
}
