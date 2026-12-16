package dev.olli.adapter.coverage;

import static org.assertj.core.api.Assertions.assertThat;

import dev.olli.adapter.ProjectSources;
import dev.olli.domain.coverage.CodeLines;
import dev.olli.domain.coverage.Coverage;
import dev.olli.domain.coverage.Footprint;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class JsonCoverageStoreTest {

    @TempDir
    Path project;
    private Path source;
    private JsonCoverageStore store;

    @BeforeEach
    void createProject() throws IOException {
        source = Files.writeString(Files.createDirectories(project.resolve("src")).resolve("A.java"), "class A {}");
        store = new JsonCoverageStore(new ProjectSources(project, List.of(project.resolve("src"))));
    }

    private Coverage save() {
        CodeLines lines = new CodeLines(Map.of(source.toString(), Set.of(1, 2)));
        Coverage coverage = new Coverage(store.sources(), lines, Map.of("a.T", new Footprint(lines, Set.of("a.Port"))));
        store.save(coverage);
        return coverage;
    }

    @Test
    void readsBackWhatItSavedWithPathsRelativeToTheProject() throws IOException {
        Coverage coverage = save();

        assertThat(store.load()).hasValueSatisfying(stored -> {
            assertThat(stored.coverage()).isEqualTo(coverage);
            assertThat(stored.upToDate()).isTrue();
        });
        assertThat(Files.readString(project.resolve(".olli/coverage.json"))).contains("\"src/A.java\"")
                .doesNotContain(project.getFileName().toString());
    }

    @Test
    void hasNothingBeforeTheFirstRun() {
        assertThat(store.load()).isEmpty();
    }

    @Test
    void noticesChangedAddedAndRenamedSources() throws IOException {
        save();
        Files.writeString(source, "class A { }");
        assertThat(store.load().orElseThrow().upToDate()).isFalse();

        save();
        Path added = Files.writeString(source.resolveSibling("B.java"), "class B {}");
        assertThat(store.load().orElseThrow().upToDate()).isFalse();

        save();
        Files.move(added, added.resolveSibling("C.java"));
        assertThat(store.load().orElseThrow().upToDate()).isFalse();
    }

    /** Also the case after an upgrade that changes the format. */
    @Test
    void anUnreadableFileCountsAsOutdated() throws IOException {
        for (String content : List.of("{", "{}", "{\"footprints\": {\"a.T\": {\"src/A.java\": [1]}}}")) {
            save();
            Files.writeString(project.resolve(".olli/coverage.json"), content);

            assertThat(store.load().orElseThrow().upToDate()).as(content).isFalse();
        }
    }
}
