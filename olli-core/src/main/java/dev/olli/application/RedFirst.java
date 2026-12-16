package dev.olli.application;

import dev.olli.application.port.out.TestGroupRunner;

/** Checks that a test group fails against the current code, before code is written for it (TEST-05). */
public final class RedFirst {

    private final TestGroupRunner runner;

    public RedFirst(TestGroupRunner runner) {
        this.runner = runner;
    }

    public RedReport prove(String testGroup) {
        TestGroupRunner.Run run = runner.run(testGroup);
        return new RedReport(testGroup, run.outcome(), run.details());
    }
}
