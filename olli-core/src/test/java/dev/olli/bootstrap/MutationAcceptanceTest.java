package dev.olli.bootstrap;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/** TEST-06 from command to check. A small Java program writes the report PIT would write; CI runs the real one. */
class MutationAcceptanceTest {

    private static final String PAY = "package shop; @dev.olli.annotations.Spec(\"A-1\") class Pay {\n  int line2;\n}\n";
    private static final String KILLED = mutation("true", "KILLED", 1, 1);
    private static final String SURVIVED = mutation("false", "SURVIVED", 2, 2);
    private static final String NOT_COVERED = mutation("false", "NO_COVERAGE", 3, 3);

    private record Result(int exitCode, String out, String err) {
    }

    @TempDir
    Path project;

    @BeforeEach
    void createProject() throws IOException {
        write("specs/glossary.yaml", """
                context: shop
                terms:
                  order.late: {type: boolean, synonyms: [late], domain: Order.late}
                events:
                  order.paid: {synonyms: [payment], domain: Pay}
                """);
        write("specs/shop.feature", """
                Feature: Shop

                  @context:shop @owner:o @source:s @id:A-1 @status:approved
                  Scenario: Case
                    Given a
                    When b
                    Then c
                    # compiled
                    # Given order.late = true
                    # When order.paid
                    # Then order.late = false
                """);
        write("code/shop/Pay.java", PAY);
        write("test/shop/PayTest.java", "package shop; @dev.olli.annotations.Spec(\"A-1\") class PayTest { @Test void t() {} }");
        write("FakePit.java", """
                import java.nio.file.*;
                class FakePit {
                    public static void main(String[] args) throws Exception {
                        Path own = Path.of(args[0] + ".xml");
                        Path found = Files.exists(own) ? own : Path.of("mutations.xml");
                        if (!Files.exists(found)) return;
                        Path report = Files.createDirectories(Path.of(args[1], "202612161200"));
                        Files.copy(found, report.resolve("mutations.xml"));
                    }
                }
                """);
        config("", Path.of(System.getProperty("java.home"), "bin", "java").toString(), "FakePit.java", "{group}", "{report}");
    }

    private static String mutation(String detected, String status, int line, int index) {
        return "<mutation detected='" + detected + "' status='" + status + "'><sourceFile>Pay.java</sourceFile>"
                + "<mutatedClass>shop.Pay$Inner</mutatedClass><index>" + index + "</index><lineNumber>" + line
                + "</lineNumber><description>negated conditional</description></mutation>";
    }

    private void write(String file, String content) throws IOException {
        Path path = project.resolve(file);
        Files.createDirectories(path.getParent());
        Files.writeString(path, content);
    }

    private void config(String extra, String... command) throws IOException {
        write("olli.yaml", "olli:\n  spec-roots: [specs]\n  test-roots: [test]\n  code-roots: [code]\n  mutation:\n"
                + extra + (command.length == 0 ? "" : "    command: ['" + String.join("', '", command) + "']\n"));
    }

    private void report(String... mutations) throws IOException {
        write("mutations.xml", "<?xml version=\"1.0\" encoding=\"UTF-8\"?><mutations>" + String.join("", mutations) + "</mutations>");
    }

    private Result olli(String... args) {
        var out = new ByteArrayOutputStream();
        var err = new ByteArrayOutputStream();
        int exitCode = OlliApplication.run(Stream.concat(Stream.of(args), Stream.of("--project", project.toString()))
                        .toArray(String[]::new),
                new PrintStream(out, true, StandardCharsets.UTF_8), new PrintStream(err, true, StandardCharsets.UTF_8));
        return new Result(exitCode, out.toString(StandardCharsets.UTF_8), err.toString(StandardCharsets.UTF_8));
    }

    /** Code the group does not run says nothing about its tests; CODE-05 reports it. */
    @Test
    void judgesOnlyMutationsInCodeTheGroupRuns() throws IOException {
        report(KILLED, KILLED, NOT_COVERED);
        Result mutate = olli("mutate");

        assertThat(mutate.out()).contains("shop.PayTest notices 2 of 2 faults").contains("OK");
        assertThat(mutate.exitCode()).isZero();
        assertThat(olli("check").exitCode()).isZero();
        assertThat(olli("trace", "A-1").out()).contains("mutation  100% (2 of 2), accepted");
        JsonNode json = new ObjectMapper().readTree(olli("trace", "A-1", "--format", "json").out());
        assertThat(json.at("/0/mutationScore").asInt()).isEqualTo(100);
        assertThat(json.at("/0/mutationGated").asBoolean()).isTrue();
    }

    @Test
    void aSurvivorFailsMutateAndCheckUntilItIsNoticed() throws IOException {
        report(KILLED, SURVIVED);
        Result mutate = olli("mutate");
        assertThat(mutate.out()).containsPattern("not noticed: .*Pay.java:2 negated conditional").contains("FAILED");
        assertThat(mutate.exitCode()).isEqualTo(1);

        Result check = olli("check");
        assertThat(check.out()).containsPattern("ERROR .*PayTest.java:1 \\[TEST-06\\] shop.PayTest does not notice faults"
                + " in code that only A-1 covers: .*Pay.java:2");
        assertThat(check.exitCode()).isEqualTo(1);

        // The failing gate must not block the next measurement.
        report(KILLED);
        assertThat(olli("mutate").exitCode()).isZero();
        assertThat(olli("check").exitCode()).isZero();
    }

    /** Both groups run line 2 of Pay. */
    @Test
    void sharedLinesNeedTheMinimumAndEveryFaultNoticedBySomeone() throws IOException {
        Files.writeString(project.resolve("specs/shop.feature"), """

                  @context:shop @owner:o @source:s @id:A-2 @status:approved
                  Scenario: Other case
                    Given a
                    When b
                    Then c
                    # compiled
                    # Given order.late = false
                    # When order.paid
                    # Then order.late = false
                """, StandardOpenOption.APPEND);
        write("code/shop/Pay.java", PAY.replace("\"A-1\"", "{\"A-1\", \"A-2\"}"));
        write("test/shop/OtherTest.java", "package shop; @dev.olli.annotations.Spec(\"A-2\") class OtherTest { @Test void t() {} }");
        String otherKilled = mutation("true", "KILLED", 2, 5);
        report(SURVIVED, mutation("false", "SURVIVED", 2, 5));
        Files.copy(project.resolve("mutations.xml"), project.resolve("shop.OtherTest.xml"));
        report(SURVIVED, otherKilled);

        Result mutate = olli("mutate");
        assertThat(mutate.out()).contains("shared lines: 50%, minimum 80%").contains("FAILED");
        config("    shared-minimum-score: 50\n", Path.of(System.getProperty("java.home"), "bin", "java").toString(), "FakePit.java",
                "{group}", "{report}");
        Result unnoticed = olli("check");
        assertThat(unnoticed.out()).containsPattern("Pay.java:2 \\[TEST-06\\] no spec's tests notice this fault in shared code");
        assertThat(mutate.out()).contains("noticed by no spec's tests: ");
        assertThat(unnoticed.exitCode()).isEqualTo(1);

        report(SURVIVED.replace("SURVIVED", "KILLED").replace("false", "true"), otherKilled);
        Files.copy(project.resolve("mutations.xml"), project.resolve("shop.OtherTest.xml"), StandardCopyOption.REPLACE_EXISTING);
        report(SURVIVED, otherKilled);
        olli("mutate");
        assertThat(olli("check").exitCode()).as("the other spec's tests notice it").isZero();

        config("    shared-minimum-score: 120\n");
        Result invalid = olli("check");
        assertThat(invalid.err()).contains("120");
        assertThat(invalid.exitCode()).isEqualTo(2);
    }

    @Test
    void equivalentMutantsAreAllowedWithAReasonAndShown() throws IOException {
        report(KILLED, SURVIVED);
        olli("mutate");
        String entry = "    equivalent-mutants:\n      - {class: shop.Pay, code: 'int line2;', change: negated conditional%s}\n";
        config(entry.formatted(", reason: nobody reads it"));

        Result check = olli("check");
        assertThat(check.out()).contains("Faults allowed as equivalent:")
                .containsPattern("Pay.java:2 negated conditional: nobody reads it");
        assertThat(check.exitCode()).isZero();
        assertThat(new ObjectMapper().readTree(olli("check", "--format", "json").out())
                .at("/equivalentMutants/0/reason").asString()).isEqualTo("nobody reads it");

        config(entry.formatted(""));
        Result withoutReason = olli("check");
        assertThat(withoutReason.err()).contains("reason");
        assertThat(withoutReason.exitCode()).isEqualTo(2);
    }

    /** The REL-01 query. */
    @Test
    void listsUseCasesWithoutMutationGatedTests() throws IOException {
        Result unmeasured = olli("ungated");
        assertThat(unmeasured.out()).contains("shop.Pay").contains("A-1: no current mutation score");
        assertThat(unmeasured.exitCode()).isZero();

        report(SURVIVED);
        olli("mutate");
        assertThat(olli("ungated").out()).contains("A-1: its tests fail the gate");
        assertThat(new ObjectMapper().readTree(olli("ungated", "--format", "json").out()).at("/0/name").asString())
                .isEqualTo("shop.Pay");

        report(KILLED);
        olli("mutate");
        assertThat(olli("ungated").out()).contains("every use case has mutation-gated tests");
    }

    @Test
    void scoresOfChangedSourcesAreNotUsed() throws IOException {
        report(SURVIVED);
        olli("mutate");
        write("code/shop/Pay.java", PAY + " ");

        Result check = olli("check");
        assertThat(check.out()).contains("run 'olli mutate'");
        assertThat(check.exitCode()).isZero();
    }

    @Test
    void explainsWhatWentWrong() throws IOException {
        Result noReport = olli("mutate");
        assertThat(noReport.out()).contains("no mutations.xml").contains("{report}");
        assertThat(noReport.exitCode()).isEqualTo(1);
        assertThat(project.resolve(".olli")).doesNotExist();

        write("mutations.xml", "<mutations>");
        assertThat(olli("mutate").out()).contains("cannot read");

        config("");
        write("olli.yaml", "olli:\n  spec-roots: [specs]\n  test-roots: [test]\n  code-roots: [code]\n");
        Result unconfigured = olli("mutate");
        assertThat(unconfigured.err()).contains("mutation.command is not set");
        assertThat(unconfigured.exitCode()).isEqualTo(2);
    }

    @Test
    void writesJson() throws IOException {
        report(KILLED, SURVIVED);
        JsonNode json = new ObjectMapper().readTree(olli("mutate", "--format", "json").out());

        assertThat(json.get("passed").asBoolean()).isFalse();
        assertThat(json.at("/testGroups/0/score").asInt()).isEqualTo(50);
        assertThat(json.at("/testGroups/0/accepted").asBoolean()).isFalse();
        assertThat(json.at("/testGroups/0/survivors/0/line").asInt()).isEqualTo(2);
        assertThat(List.of(json.at("/sharedMinimum").asInt())).containsExactly(80);
    }
}
