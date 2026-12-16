package dev.olli.bootstrap;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/** TEST-06 from command to check. A small Java program writes the report PIT would write; CI runs the real one. */
class MutationAcceptanceTest {

    private static final String KILLED = mutation("true", "KILLED", 1);
    private static final String SURVIVED = mutation("false", "SURVIVED", 2);
    private static final String NOT_COVERED = mutation("false", "NO_COVERAGE", 3);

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
        write("code/shop/Pay.java", "package shop; @dev.olli.annotations.Spec(\"A-1\") class Pay {}");
        write("test/shop/PayTest.java", "package shop; @dev.olli.annotations.Spec(\"A-1\") class PayTest { @Test void t() {} }");
        write("FakePit.java", """
                import java.nio.file.*;
                class FakePit {
                    public static void main(String[] args) throws Exception {
                        if (!args[0].equals("shop.PayTest")) throw new IllegalArgumentException(args[0]);
                        if (!Files.exists(Path.of("mutations.xml"))) return;
                        Path report = Files.createDirectories(Path.of(args[1], "202612161200"));
                        Files.copy(Path.of("mutations.xml"), report.resolve("mutations.xml"));
                    }
                }
                """);
        config("", Path.of(System.getProperty("java.home"), "bin", "java").toString(), "FakePit.java", "{group}", "{report}");
    }

    private static String mutation(String detected, String status, int line) {
        return "<mutation detected='" + detected + "' status='" + status + "'><sourceFile>Pay.java</sourceFile>"
                + "<mutatedClass>shop.Pay$Inner</mutatedClass><lineNumber>" + line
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
    void scoresOnlyMutationsInCodeTheGroupRuns() throws IOException {
        report(KILLED, KILLED, KILLED, KILLED, SURVIVED, NOT_COVERED);
        Result mutate = olli("mutate");

        assertThat(mutate.out()).contains("80%").contains("shop.PayTest").contains("OK");
        assertThat(mutate.exitCode()).isZero();
        assertThat(olli("check").exitCode()).isZero();
        assertThat(olli("trace", "A-1").out()).contains("mutation  80% (4 of 5)");
        JsonNode json = new ObjectMapper().readTree(olli("trace", "A-1", "--format", "json").out());
        assertThat(json.at("/0/mutationScore").asInt()).isEqualTo(80);
    }

    @Test
    void aWeakTestGroupFailsMutateAndCheckUntilItImproves() throws IOException {
        report(KILLED, SURVIVED);
        Result mutate = olli("mutate");
        assertThat(mutate.out()).contains("50%").containsPattern("Pay.java:2 negated conditional").contains("FAILED");
        assertThat(mutate.exitCode()).isEqualTo(1);

        Result check = olli("check");
        assertThat(check.out()).containsPattern("ERROR .*PayTest.java:1 \\[TEST-06\\] mutation score of shop.PayTest is 50%, below 80%");
        assertThat(check.exitCode()).isEqualTo(1);

        // The failing gate must not block the next measurement.
        report(KILLED);
        assertThat(olli("mutate").exitCode()).isZero();
        assertThat(olli("check").exitCode()).isZero();
    }

    @Test
    void theMinimumIsConfigurable() throws IOException {
        report(KILLED, SURVIVED);
        olli("mutate");
        config("    minimum-score: 50\n");
        assertThat(olli("check").exitCode()).isZero();

        config("    minimum-score: 120\n");
        Result invalid = olli("check");
        assertThat(invalid.err()).contains("120");
        assertThat(invalid.exitCode()).isEqualTo(2);
    }

    @Test
    void scoresOfChangedSourcesAreNotUsed() throws IOException {
        report(SURVIVED);
        olli("mutate");
        write("code/shop/Pay.java", "package shop; @dev.olli.annotations.Spec(\"A-1\") class Pay { }");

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
        assertThat(json.at("/testGroups/0/survivors/0/line").asInt()).isEqualTo(2);
        assertThat(List.of(json.at("/minimum").asInt())).containsExactly(80);
    }
}
