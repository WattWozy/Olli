package dev.olli.application;

import dev.olli.application.port.out.CoverageStore;
import dev.olli.application.port.out.TestGroupRunner;
import dev.olli.application.port.out.TestGroupRunner.Outcome;
import dev.olli.domain.coverage.Coverage;
import dev.olli.domain.coverage.Footprint;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/** Runs each test group by itself and stores which code it runs (CODE-04). */
public final class CoverProject {

    private final TestGroupRunner runner;
    private final CoverageStore store;

    public CoverProject(TestGroupRunner runner, CoverageStore store) {
        this.runner = runner;
        this.store = store;
    }

    /** @param progress is told each test group before it runs */
    public CoverReport cover(List<String> testGroups, Consumer<String> progress) {
        // Taken first, so that an edit during the run makes the result out of date.
        String sources = store.sources();
        Map<String, Footprint> footprints = new LinkedHashMap<>();
        Map<String, String> problems = new LinkedHashMap<>();
        for (String group : testGroups) {
            progress.accept(group);
            TestGroupRunner.Run run = runner.run(group);
            if (run.outcome() == Outcome.PASSED) {
                footprints.put(group, run.covered());
            } else {
                problems.put(group, run.details());
            }
        }
        // Incomplete coverage would make tested code look like orphan code.
        if (problems.isEmpty() && !testGroups.isEmpty()) {
            store.save(new Coverage(sources, runner.executableLines(), footprints));
        }
        return new CoverReport(testGroups.size(), problems);
    }
}
