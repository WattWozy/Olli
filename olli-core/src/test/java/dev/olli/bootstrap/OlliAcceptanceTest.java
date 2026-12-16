package dev.olli.bootstrap;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.stream.Stream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/** The v0 "done when": the example project passes, and broken copies of it fail for the right reason. */
class OlliAcceptanceTest {

    private static final Path EXAMPLE = Path.of("../examples/invoicing");
    private static final String TEST = "src/test/java/com/example/invoicing/LateFeeOnOverdueInvoicesTest.java";
    private static final String USE_CASE = "src/main/java/com/example/invoicing/application/MonthlyBillingUseCase.java";
    private static final String SPEC = "specs/invoicing.feature";

    private record Result(int exitCode, String out, String err) {
    }

    @TempDir
    Path project;

    @BeforeEach
    void copyExample() throws IOException {
        copy(EXAMPLE.resolve("src"), project.resolve("src"));
        copy(Path.of("../specs/example"), project.resolve("specs"));
        config("spec-roots: [specs]", "test-roots: [src/test/java]", "code-roots: [src/main/java]");
    }

    private static void copy(Path from, Path to) throws IOException {
        try (Stream<Path> paths = Files.walk(from)) {
            for (Path path : paths.toList()) {
                Path target = to.resolve(from.relativize(path).toString());
                if (Files.isDirectory(path)) {
                    Files.createDirectories(target);
                } else {
                    Files.copy(path, target);
                }
            }
        }
    }

    private void config(String... lines) throws IOException {
        Files.writeString(project.resolve("olli.yaml"), "olli:\n  " + String.join("\n  ", lines) + "\n");
    }

    private void replace(String file, String old, String replacement) throws IOException {
        String content = Files.readString(project.resolve(file));
        assertThat(content).contains(old);
        Files.writeString(project.resolve(file), content.replace(old, replacement));
    }

    private static Result olli(String... args) {
        var out = new ByteArrayOutputStream();
        var err = new ByteArrayOutputStream();
        int exitCode = OlliApplication.run(args,
                new PrintStream(out, true, StandardCharsets.UTF_8), new PrintStream(err, true, StandardCharsets.UTF_8));
        return new Result(exitCode, out.toString(StandardCharsets.UTF_8), err.toString(StandardCharsets.UTF_8));
    }

    private Result check() {
        return olli("check", "--project", project.toString());
    }

    private void assertFailsWith(String message) {
        Result result = check();
        assertThat(result.out()).contains(message).contains("FAILED");
        assertThat(result.exitCode()).isEqualTo(1);
    }

    @Test
    void exampleProjectPasses() {
        Result result = check();

        assertThat(result.err()).isEmpty();
        assertThat(result.out()).containsPattern("\\d+ specs, \\d+ test groups, \\d+ use cases").contains("OK: 0 errors, 0 warnings")
                .contains("HINT").contains("billing.monthly_run: no spec covers invoice.status = DRAFT");
        assertThat(result.exitCode()).isZero();
    }

    @Test
    void failsOnSpecWithoutTests() throws IOException {
        Files.delete(project.resolve(TEST));
        assertFailsWith("orphan spec: INV-012 has no test group");
    }

    @Test
    void failsOnSpecWithoutUseCase() throws IOException {
        replace(USE_CASE, "@UseCase", "");
        replace(USE_CASE, "@Spec(\"INV-012\")", "");
        assertFailsWith("orphan spec: INV-012 has no use case");
    }

    @Test
    void failsOnTestWithoutSpec() throws IOException {
        replace(TEST, "@Spec(\"INV-012\")", "");
        assertFailsWith("orphan test: com.example.invoicing.LateFeeOnOverdueInvoicesTest has no spec ID");
    }

    @Test
    void failsOnUseCaseWithoutSpec() throws IOException {
        replace(USE_CASE, "@Spec(\"INV-012\")", "");
        assertFailsWith("orphan use case: com.example.invoicing.application.MonthlyBillingUseCase has no spec ID");
    }

    @Test
    void failsOnInputPortImplementationWithoutUseCase() throws IOException {
        replace(USE_CASE, "@UseCase", "");
        replace(USE_CASE, "@Spec(\"INV-012\")", "");
        assertFailsWith("MonthlyBillingUseCase implements input port "
                + "com.example.invoicing.application.port.in.RunMonthlyBilling but has no @UseCase");
    }

    @Test
    void failsOnUndefinedTerm() throws IOException {
        replace(SPEC, "invoice.status = ISSUED", "client.vip = true");
        assertFailsWith("undefined term: client.vip");
    }

    @Test
    void failsOnTypeMismatch() throws IOException {
        replace(SPEC, "days_since(invoice.issued_at) > 30", "invoice.issued_at > 30");
        assertFailsWith("type mismatch: cannot compare invoice.issued_at (date) with 30 (number)");
    }

    @Test
    void flagsTheContradictionFixture() throws IOException {
        config("spec-roots: [specs/fixtures/contradiction]", "test-roots: [src/test/java]", "code-roots: [src/main/java]");
        assertThat(check().out()).containsPattern("WARNING .*INV-013 contradicts INV-012 on invoice.fees");

        replace("specs/fixtures/contradiction/invoicing.feature", "@status:draft", "@status:approved");
        Result result = check();
        assertThat(result.out()).containsPattern("ERROR .*INV-013 contradicts INV-012 on invoice.fees");
        assertThat(result.exitCode()).isEqualTo(1);
    }

    @Test
    void listsTechnicalTests() throws IOException {
        Files.writeString(project.resolve("src/test/java/RepoTest.java"), """
                import dev.olli.annotations.TechnicalTest;
                @TechnicalTest("database mapping") class RepoTest { @Test void t() {} }
                """);
        Result result = check();

        assertThat(result.exitCode()).isZero();
        assertThat(result.out()).contains("RepoTest: database mapping");
    }

    @Test
    void warningsDoNotFailTheCheck() throws IOException {
        replace(SPEC, "@status:approved", "@status:draft");
        Result result = check();

        assertThat(result.out()).contains("WARNING").contains("OK: 0 errors");
        assertThat(result.exitCode()).isZero();
    }

    @Test
    void writesJson() throws IOException {
        replace(TEST, "@Spec(\"INV-012\")", "");
        Result result = olli("check", "--format", "json", "--project", project.toString());

        JsonNode json = new ObjectMapper().readTree(result.out());
        assertThat(result.exitCode()).isEqualTo(1);
        assertThat(json.get("passed").asBoolean()).isFalse();
        assertThat(json.at("/specs/0/id").asString()).isEqualTo("INV-012");
        assertThat(json.at("/specs/0/useCases/0").asString()).endsWith("MonthlyBillingUseCase");
        assertThat(json.at("/findings/0/requirement").asString()).isEqualTo("TEST-01");
        assertThat(json.at("/findings/0/line").asInt()).isPositive();
    }

    @Test
    void tracesFromAClassToItsSpec() {
        Result result = olli("trace", "MonthlyBillingUseCase", "--project", project.toString());

        assertThat(result.exitCode()).isZero();
        assertThat(result.out()).contains("INV-012").contains("Late fee on overdue invoices")
                .contains("LateFeeOnOverdueInvoicesTest");
        assertThat(result.err()).isEmpty();
    }

    @Test
    void traceWritesJson() {
        Result result = olli("trace", "INV-012", "--format", "json", "--project", project.toString());

        assertThat(new ObjectMapper().readTree(result.out()).at("/0/status").asString()).isEqualTo("approved");
    }

    @Test
    void traceFailsWhenNothingMatchesAndSaysWhenTheGraphIsBroken() throws IOException {
        replace(TEST, "@Spec(\"INV-012\")", "");
        Result result = olli("trace", "INV-999", "--project", project.toString());

        assertThat(result.exitCode()).isEqualTo(1);
        assertThat(result.err()).contains("nothing matches 'INV-999'").contains("run 'olli check'");
    }

    @Test
    void usageAndConfigurationProblemsExitWithTwo() throws IOException {
        assertProblem(olli("bake"), "Usage:");

        config("spec-roots: [nowhere]", "test-roots: [src/test/java]", "code-roots: [src/main/java]");
        assertProblem(check(), "spec-roots: no such directory");

        config("spec-roots: [specs]", "test-roots: [src/test/java]");
        assertProblem(check(), "code-roots is not set");

        config("spec-root: [specs]");
        assertProblem(check(), "spec-root");

        Files.delete(project.resolve("olli.yaml"));
        assertProblem(check(), "olli.yaml not found");
    }

    @Test
    void modelRolesAreReadFromConfigurationAndNotNeededByCheck() throws IOException {
        config("spec-roots: [specs]", "test-roots: [src/test/java]", "code-roots: [src/main/java]",
                "ai: {roles: {round-trip: {provider: remote, model: m-1}}}");
        assertThat(check().exitCode()).isZero();

        config("spec-roots: [specs]", "test-roots: [src/test/java]", "code-roots: [src/main/java]",
                "ai: {roles: {poet: {provider: remote, model: m-1}}}");
        assertProblem(check(), "poet");
    }

    @Test
    void modelsShowsWhatEachRoleUses() throws IOException {
        String[] roots = {"spec-roots: [specs]", "test-roots: [src/test/java]", "code-roots: [src/main/java]"};
        Result unconfigured = olli("models", "--project", project.toString());
        assertThat(unconfigured.out()).contains("code-generation").contains("not configured");
        assertThat(unconfigured.exitCode()).isZero();

        // Nothing listens on port 1.
        config(roots[0], roots[1], roots[2], "ai: {providers: {local: {type: ollama, url: 'http://localhost:1'}}, "
                + "roles: {code-generation: {provider: local, model: 'm:1@sha256:" + "a".repeat(64) + "'}}}");
        Result unreachable = olli("models", "--project", project.toString());
        assertThat(unreachable.out()).containsPattern("code-generation +local +m:1@sha256:a+")
                .contains("cannot reach http://localhost:1");
        assertThat(unreachable.exitCode()).isEqualTo(1);
        JsonNode json = new ObjectMapper().readTree(
                olli("models", "--format", "json", "--project", project.toString()).out());
        assertThat(json.at("/4/role").asString()).isEqualTo("code-generation");
        assertThat(json.at("/4/ready").asBoolean()).isFalse();
        assertThat(check().exitCode()).as("check needs no model").isZero();

        config(roots[0], roots[1], roots[2], "ai: {providers: {local: {type: magic}}}");
        assertProblem(check(), "magic");
    }

    private static void assertProblem(Result result, String message) {
        assertThat(result.err()).contains(message);
        assertThat(result.exitCode()).isEqualTo(2);
    }
}
