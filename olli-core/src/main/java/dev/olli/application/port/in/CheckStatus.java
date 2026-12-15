package dev.olli.application.port.in;

import java.util.List;

/** What {@code olli check} reports. Groups without problems are left out. */
public record CheckStatus(boolean passed, long errors, long warnings, long hints, List<Group> groups) {

    public record Group(Kind kind, List<Problem> problems) {

        public enum Kind { CONTRADICTIONS, ORPHANS, OTHER }
    }

    /** @param about the items concerned, if they can be shown */
    public record Problem(String severity, String requirement, String location, String message,
                          List<Selection> about) {
    }
}
