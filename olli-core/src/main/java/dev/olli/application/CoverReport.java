package dev.olli.application;

import java.util.Map;

/** @param problems why test groups could not be measured, by class name */
public record CoverReport(int testGroups, Map<String, String> problems) {

    public boolean passed() {
        return problems.isEmpty();
    }
}
