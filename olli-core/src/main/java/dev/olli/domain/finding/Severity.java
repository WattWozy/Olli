package dev.olli.domain.finding;

/** Only errors fail the build. A hint is something to consider, not something wrong. */
public enum Severity {
    ERROR, WARNING, HINT
}
