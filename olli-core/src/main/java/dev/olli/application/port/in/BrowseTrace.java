package dev.olli.application.port.in;

/** Read-only access to the trace graph for user interfaces (REL-01, ADR 0028). */
public interface BrowseTrace {

    TraceView browse(TraceQuery query);

    CheckStatus status();

    /** Reads the project again. Until then, answers describe the project as it was last read. */
    void refresh();
}
