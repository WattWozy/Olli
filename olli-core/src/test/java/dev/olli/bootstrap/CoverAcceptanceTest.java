package dev.olli.bootstrap;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import javax.tools.ToolProvider;
import org.jacoco.agent.AgentJar;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/** CODE-04 and CODE-05 with real coverage. The test groups have a main method, so no build tool is needed. */
class CoverAcceptanceTest {

    private static final String JAVA = Path.of(System.getProperty("java.home"), "bin", "java").toString();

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
                  order.fee: {type: money, synonyms: [fee], domain: Order.fee}
                events:
                  order.paid: {synonyms: [payment], domain: Pay}
                """);
        write("specs/shop.feature", feature("A-1", "approved") + feature("A-2", "approved"));
        write("code/shop/Pay.java", """
                package shop;
                import dev.olli.annotations.*;
                @UseCase @Spec({"A-1", "A-2"}) public class Pay {
                    public int pay(boolean late) {
                        if (late) {
                            return Fee.of(100);
                        }
                        return 0;
                    }
                }
                """);
        write("code/shop/Fee.java", """
                package shop;
                class Fee {
                    static final Integer RATE = Integer.valueOf(5);
                    static int of(int amount) {
                        return amount * RATE / 100;
                    }
                    static int forgotten() {
                        return 1;
                    }
                }
                """);
        write("test/shop/LateTest.java", test("LateTest", "A-1", "if (new Pay().pay(true) != 5) throw new AssertionError(\"wrong fee\");"));
        write("test/shop/InTimeTest.java", test("InTimeTest", "A-2", "new Pay().pay(false);"));
        config(JAVA, "-javaagent:" + AgentJar.extractToTempLocation() + "=destfile={exec}", "-cp", "classes", "{group}");
        compile();
    }

    private static String feature(String id, String status) {
        return """
                %s@context:shop @owner:o @source:s
                @id:%s @status:%s
                  Scenario: Case %s
                    Given a
                    When b
                    Then c
                    # compiled
                    # Given order.late = %s
                    # When order.paid
                    # Then order.fee += 5

                """.formatted(id.equals("A-1") ? "Feature: Shop\n\n  " : "  ", id, status, id, id.equals("A-1"));
    }

    private static String test(String name, String spec, String body) {
        return """
                package shop;
                import dev.olli.annotations.Spec;
                @Spec("%s") class %s {
                    @interface Test {}
                    @Test void works() { %s }
                    public static void main(String[] args) { new %s().works(); }
                }
                """.formatted(spec, name, body, name);
    }

    private void write(String file, String content) throws IOException {
        Path path = project.resolve(file);
        Files.createDirectories(path.getParent());
        Files.writeString(path, content);
    }

    private void config(String... command) throws IOException {
        write("olli.yaml", "olli:\n  spec-roots: [specs]\n  test-roots: [test]\n  code-roots: [code]\n"
                + "  coverage:\n    classes: [classes]\n    command: "
                + Stream.of(command).map(part -> "'" + part + "'").collect(Collectors.joining(", ", "[", "]")) + "\n");
    }

    private void compile() throws IOException {
        Path classes = Files.createDirectories(project.resolve("classes"));
        List<String> options = List.of("-g", "-proc:none", "-d", classes.toString(), "-sourcepath",
                Path.of("../olli-annotations/src/main/java") + File.pathSeparator + project.resolve("code"),
                project.resolve("test/shop/LateTest.java").toString(), project.resolve("test/shop/InTimeTest.java").toString());
        assertThat(ToolProvider.getSystemJavaCompiler().run(null, null, null, options.toArray(String[]::new))).isZero();
    }

    private Result olli(String... args) {
        var out = new ByteArrayOutputStream();
        var err = new ByteArrayOutputStream();
        int exitCode = OlliApplication.run(Stream.concat(Stream.of(args), Stream.of("--project", project.toString()))
                        .toArray(String[]::new),
                new PrintStream(out, true, StandardCharsets.UTF_8), new PrintStream(err, true, StandardCharsets.UTF_8));
        return new Result(exitCode, out.toString(StandardCharsets.UTF_8), err.toString(StandardCharsets.UTF_8));
    }

    private JsonNode footprint(String spec) {
        return new ObjectMapper().readTree(olli("trace", spec, "--format", "json").out()).at("/0/footprint");
    }

    @Test
    void mapsEachSpecToTheCodeItsTestsRun() {
        Result cover = olli("cover");
        assertThat(cover.err()).contains("shop.LateTest").contains("shop.InTimeTest");
        assertThat(cover.out()).contains("2 test groups");
        assertThat(cover.exitCode()).isZero();

        assertThat(footprint("A-1").toString()).contains("Pay.java").contains("Fee.java").contains("\"lines\":[3,5]");
        assertThat(footprint("A-2").toString()).contains("\"lines\":[3,5,8]").doesNotContain("Fee.java");
        assertThat(olli("trace", "shop.Fee").out()).contains("A-1").contains("Fee.java").doesNotContain("A-2");
    }

    @Test
    void checkListsOrphanCodeUntilTheSourcesChange() throws IOException {
        assertThat(olli("check").out()).doesNotContain("CODE-0");
        olli("cover");

        Result check = olli("check");
        assertThat(check.out()).containsPattern("HINT .*Fee.java:\\d+ \\[CODE-05\\] orphan code");
        assertThat(check.exitCode()).isZero();

        Files.writeString(project.resolve("code/shop/Fee.java"), "package shop; class Fee {}");
        assertThat(olli("check").out()).contains("out of date").doesNotContain("orphan code");
    }

    @Test
    void aFailingTestGroupLeavesNoCoverage() throws IOException {
        write("test/shop/LateTest.java", test("LateTest", "A-1", "throw new AssertionError(\"wrong fee\");"));
        compile();

        Result cover = olli("cover");
        assertThat(cover.out()).contains("shop.LateTest").contains("wrong fee").contains("FAILED");
        assertThat(cover.exitCode()).isEqualTo(1);
        assertThat(project.resolve(".olli")).doesNotExist();
    }

    @Test
    void explainsACommandThatRecordsNothingOrDoesNotExist() throws IOException {
        config(JAVA, "-cp", "classes", "{group}");
        assertThat(olli("cover").out()).contains("no coverage").contains("{exec}");

        config("no-such-program");
        Result cover = olli("cover");
        assertThat(cover.out()).contains("no-such-program");
        assertThat(cover.exitCode()).isEqualTo(1);
    }

    @Test
    void needsACommandAndAValidGraph() throws IOException {
        config();
        Result unconfigured = olli("cover");
        assertThat(unconfigured.err()).contains("coverage.command is not set");
        assertThat(unconfigured.exitCode()).isEqualTo(2);

        config("unused");
        Files.delete(project.resolve("test/shop/LateTest.java"));
        Result broken = olli("cover");
        assertThat(broken.err()).contains("run 'olli check'");
        assertThat(broken.exitCode()).isEqualTo(1);
    }
}
