package dev.olli.application;

import dev.olli.application.port.out.TestGroupRunner.Outcome;

/** @param details what the failing run printed */
public record RedReport(String testGroup, Outcome outcome, String details) {

    public boolean red() {
        return outcome == Outcome.FAILED;
    }
}
