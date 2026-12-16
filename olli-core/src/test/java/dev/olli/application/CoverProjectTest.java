package dev.olli.application;

import static org.assertj.core.api.Assertions.assertThat;

import dev.olli.application.port.out.CoverageStore;
import dev.olli.application.port.out.TestGroupRunner;
import dev.olli.domain.coverage.CodeLines;
import dev.olli.domain.coverage.Coverage;
import dev.olli.domain.coverage.Footprint;
import dev.olli.domain.coverage.StoredCoverage;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.Test;

class CoverProjectTest {

    private static final Footprint RUN = new Footprint(new CodeLines(Map.of("A.java", Set.of(1))), Set.of("Port"));
    private static final CodeLines EXECUTABLE = new CodeLines(Map.of("A.java", Set.of(1, 2)));

    private final List<String> events = new ArrayList<>();
    private Coverage saved;

    private final CoverageStore store = new CoverageStore() {
        @Override
        public String sources() {
            events.add("fingerprint");
            return "hash";
        }

        @Override
        public void save(Coverage coverage) {
            saved = coverage;
        }

        @Override
        public Optional<StoredCoverage> load() {
            return Optional.empty();
        }
    };

    private CoverReport cover(String broken) {
        TestGroupRunner runner = new TestGroupRunner() {
            @Override
            public Run run(String testGroup) {
                events.add("run " + testGroup);
                return testGroup.equals(broken) ? Run.failed("red", Footprint.NONE) : Run.passed(RUN);
            }

            @Override
            public CodeLines executableLines() {
                return EXECUTABLE;
            }
        };
        return new CoverProject(runner, store).cover(List.of("a.T", "a.U"), group -> { });
    }

    /** Sources edited while the tests run must count as changed. */
    @Test
    void savesAFootprintPerGroupWithTheSourcesAsTheyWereBefore() {
        CoverReport report = cover("");

        assertThat(report.passed()).isTrue();
        assertThat(events).containsExactly("fingerprint", "run a.T", "run a.U");
        assertThat(saved).isEqualTo(new Coverage("hash", EXECUTABLE, Map.of("a.T", RUN, "a.U", RUN)));
    }

    /** Partial coverage would report false orphans. */
    @Test
    void savesNothingIfAGroupFailsButRunsTheOthers() {
        CoverReport report = cover("a.T");

        assertThat(report.passed()).isFalse();
        assertThat(report.problems()).isEqualTo(Map.of("a.T", "red"));
        assertThat(events).contains("run a.U");
        assertThat(saved).isNull();
    }
}
