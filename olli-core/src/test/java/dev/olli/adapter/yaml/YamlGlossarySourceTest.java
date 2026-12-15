package dev.olli.adapter.yaml;

import static org.assertj.core.api.Assertions.assertThat;

import dev.olli.domain.glossary.GlossaryAssembler;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class YamlGlossarySourceTest {

    @TempDir
    Path dir;

    @Test
    void readsTheExampleGlossaryAndSkipsFixtures() {
        var raw = new YamlGlossarySource(List.of(Path.of("../specs/example"))).load();

        assertThat(raw.findings()).isEmpty();
        assertThat(raw.value()).hasSize(1);
        var glossaries = GlossaryAssembler.assemble(raw.value());
        assertThat(glossaries.findings()).isEmpty();
        assertThat(glossaries.value().get("invoicing").terms()).containsKeys("invoice.status", "invoice.amount");
    }

    @Test
    void readsAFixtureWhenItIsTheRoot() {
        var raw = new YamlGlossarySource(List.of(Path.of("../specs/example/fixtures/contradiction"))).load();

        assertThat(raw.value()).hasSize(1);
    }

    @Test
    void reportsTermDefinedTwice() throws Exception {
        Files.writeString(dir.resolve("glossary.yaml"), "context: c\nterms:\n  a: {}\n  a: {}\n");

        var raw = new YamlGlossarySource(List.of(dir)).load();

        assertThat(raw.findings()).singleElement()
                .satisfies(f -> {
                    assertThat(f.message()).contains("duplicate key a");
                    assertThat(f.location().line()).isEqualTo(4);
                });
    }

    @Test
    void reportsFileThatIsNotAMapping() throws Exception {
        Files.writeString(dir.resolve("glossary.yml"), "- a\n");

        assertThat(new YamlGlossarySource(List.of(dir)).load().findings()).singleElement()
                .satisfies(f -> assertThat(f.message()).isEqualTo("glossary must be a mapping"));
    }
}
