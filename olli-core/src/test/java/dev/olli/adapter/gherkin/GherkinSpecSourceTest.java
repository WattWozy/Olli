package dev.olli.adapter.gherkin;

import static org.assertj.core.api.Assertions.assertThat;

import dev.olli.domain.predicate.CompiledLine;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class GherkinSpecSourceTest {

    @TempDir
    Path dir;

    private GherkinSpecSource source(String feature) throws Exception {
        Files.writeString(dir.resolve("x.feature"), feature);
        return new GherkinSpecSource(List.of(dir));
    }

    @Test
    void readsTheExampleAndSkipsFixtures() {
        var outcome = new GherkinSpecSource(List.of(Path.of("../specs/example"))).load();

        assertThat(outcome.findings()).isEmpty();
        assertThat(outcome.value()).as("INV-012 is in the fixtures too").filteredOn(scenario ->
                scenario.title().equals("Late fee on overdue invoices")).singleElement().satisfies(scenario -> {
            assertThat(scenario.tagLevels().getFirst()).containsExactly("@context:invoicing");
            assertThat(scenario.tagLevels().getLast()).contains("@id:INV-012");
            assertThat(scenario.business().when()).containsExactly("the monthly billing runs");
            assertThat(scenario.compiled()).singleElement().satisfies(block -> assertThat(block.lines())
                    .extracting(CompiledLine::text).anyMatch(text -> text.startsWith("Given"))
                    .anyMatch(text -> text.startsWith("When")).anyMatch(text -> text.startsWith("Then")));
        });
    }

    @Test
    void readsTheContradictionFixtureAsRoot() {
        var outcome = new GherkinSpecSource(List.of(Path.of("../specs/example/fixtures/contradiction"))).load();

        assertThat(outcome.value()).hasSize(2)
                .allSatisfy(scenario -> assertThat(scenario.compiled()).hasSize(1));
    }

    @Test
    void readsBackgroundRulesAndConjunctions() throws Exception {
        var outcome = source("""
                Feature: F
                  Background:
                    Given b
                  @r
                  Rule: R
                    Background:
                      Given rb
                    @s
                    Scenario: S
                      Given g
                      And g2
                      When w
                      Then t
                      But t2
                """).load();

        assertThat(outcome.value()).singleElement().satisfies(scenario -> {
            assertThat(scenario.tagLevels()).containsExactly(List.of(), List.of("@r"), List.of("@s"));
            assertThat(scenario.business().given()).containsExactly("b", "rb", "g", "g2");
            assertThat(scenario.business().then()).containsExactly("t", "t2");
            assertThat(scenario.compiled()).isEmpty();
        });
    }

    @Test
    void endsTheBlockAtTheFirstLineThatIsNotAComment() throws Exception {
        var outcome = source("""
                Feature: F
                  Scenario: S
                    Given g
                    When w
                    Then t
                    # compiled
                    # Given a = 1
                    #   AND b = 2

                    # an unrelated note
                  # about the next one
                  Scenario: S2
                    Given g
                """).load();

        assertThat(outcome.value().getFirst().compiled()).singleElement().satisfies(block -> {
            assertThat(block.line()).isEqualTo(6);
            assertThat(block.lines()).containsExactly(
                    new CompiledLine(7, "Given a = 1"), new CompiledLine(8, "AND b = 2"));
        });
        assertThat(outcome.value().getLast().compiled()).isEmpty();
    }

    @Test
    void reportsInvalidGherkin() throws Exception {
        assertThat(source("Scenario without feature\n").load().findings()).isNotEmpty()
                .allSatisfy(finding -> assertThat(finding.requirement()).isEqualTo("SPEC-01"));
    }

    @Test
    void ignoresFilesWithoutAFeature() throws Exception {
        var outcome = source("# nothing here\n").load();

        assertThat(outcome.value()).isEmpty();
    }
}
