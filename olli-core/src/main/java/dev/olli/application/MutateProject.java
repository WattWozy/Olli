package dev.olli.application;

import dev.olli.application.port.out.MutationRunner;
import dev.olli.application.port.out.MutationRunner.Run;
import dev.olli.application.port.out.MutationStore;
import dev.olli.domain.mutation.MutationGate;
import dev.olli.domain.mutation.MutationScore;
import dev.olli.domain.mutation.Mutations;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/** Scores each test group by the faults it notices and stores the result for the gate (TEST-06). */
public final class MutateProject {

    private final MutationRunner runner;
    private final MutationStore store;
    private final MutationGate gate;

    public MutateProject(MutationRunner runner, MutationStore store, MutationGate gate) {
        this.runner = runner;
        this.store = store;
        this.gate = gate;
    }

    /** @param progress is told each test group before it runs */
    public MutationReport mutate(List<String> testGroups, Consumer<String> progress) {
        // Taken first, so that an edit during the run makes the result out of date.
        String sources = store.sources();
        Map<String, MutationScore> scores = new LinkedHashMap<>();
        Map<String, String> problems = new LinkedHashMap<>();
        for (String group : testGroups) {
            progress.accept(group);
            switch (runner.run(group)) {
                case Run.Scored(var score) -> scores.put(group, score);
                case Run.Failed(var problem) -> problems.put(group, problem);
            }
        }
        if (problems.isEmpty() && !testGroups.isEmpty()) {
            store.save(new Mutations(sources, scores));
        }
        return new MutationReport(gate.sharedMinimum(), gate.judge(scores), problems);
    }
}
