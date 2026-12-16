package dev.olli.adapter.coverage;

import dev.olli.adapter.ProjectCommand;
import dev.olli.application.port.out.TestGroupRunner;
import dev.olli.domain.coverage.CodeLines;
import dev.olli.domain.coverage.Footprint;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.IntPredicate;
import org.jacoco.core.analysis.Analyzer;
import org.jacoco.core.analysis.CoverageBuilder;
import org.jacoco.core.analysis.ICounter;
import org.jacoco.core.analysis.IClassCoverage;
import org.jacoco.core.data.ExecutionData;
import org.jacoco.core.data.ExecutionDataStore;
import org.jacoco.core.tools.ExecFileLoader;

/** Runs a configured command per test group and reads the JaCoCo data it leaves behind (ADR 0032). */
public final class JacocoTestGroupRunner implements TestGroupRunner {

    private final ProjectCommand command;
    private final List<Path> classes;
    private final List<Path> testClasses;
    private final List<Path> codeRoots;

    /**
     * @param command {@code {group}} stands for the test class, {@code {exec}} for the file JaCoCo has to write
     * @param classes directories with the compiled code
     * @param testClasses directories with the compiled tests, where fakes are found
     */
    public JacocoTestGroupRunner(Path project, List<String> command, List<Path> classes, List<Path> testClasses,
                                 List<Path> codeRoots) {
        this.command = new ProjectCommand(project, command);
        this.classes = List.copyOf(classes);
        this.testClasses = List.copyOf(testClasses);
        this.codeRoots = List.copyOf(codeRoots);
    }

    @Override
    public Run run(String testGroup) {
        try {
            Path exec = Files.createTempFile("olli-cover", ".exec");
            try {
                // JaCoCo creates it, so that a missing file means that nothing was recorded.
                Files.delete(exec);
                return run(testGroup, exec);
            } finally {
                Files.deleteIfExists(exec);
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private Run run(String testGroup, Path exec) throws IOException {
        ProjectCommand.Result result = command.run(Map.of("{group}", testGroup, "{exec}", exec.toString()));
        if (!Files.isRegularFile(exec)) {
            return Run.notRun(result.succeeded() ? "the command wrote no coverage; it has to pass {exec} to JaCoCo "
                    + "as the destination file" : result.output());
        }
        ExecFileLoader loader = new ExecFileLoader();
        loader.load(exec.toFile());
        ExecutionDataStore executed = loader.getExecutionDataStore();
        if (!ran(testGroup, executed)) {
            return Run.notRun("no test of " + testGroup + " ran, or JaCoCo is told to leave out test classes"
                    + System.lineSeparator() + result.output());
        }
        return result.succeeded() ? Run.passed(footprint(executed)) : Run.failed(result.output(), footprint(executed));
    }

    private static boolean ran(String testGroup, ExecutionDataStore executed) {
        String name = testGroup.replace('.', '/');
        return executed.getContents().stream().filter(ExecutionData::hasHits).map(ExecutionData::getName)
                .anyMatch(found -> found.equals(name) || found.startsWith(name + "$"));
    }

    @Override
    public CodeLines executableLines() {
        return lines(analyze(new ExecutionDataStore(), classes), status -> status != ICounter.EMPTY);
    }

    private Footprint footprint(ExecutionDataStore executed) {
        Collection<IClassCoverage> code = analyze(executed, classes);
        Collection<IClassCoverage> tests = analyze(executed, testClasses.stream().filter(Files::isDirectory).toList());
        return new Footprint(lines(code, JacocoTestGroupRunner::isCovered),
                new TouchedInterfaces(classes, testClasses).by(code, tests));
    }

    static boolean isCovered(int status) {
        return (status & ICounter.FULLY_COVERED) != 0;
    }

    private static Collection<IClassCoverage> analyze(ExecutionDataStore executed, List<Path> directories) {
        CoverageBuilder coverage = new CoverageBuilder();
        Analyzer analyzer = new Analyzer(executed, coverage);
        for (Path directory : directories) {
            try {
                analyzer.analyzeAll(directory.toFile());
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        }
        return coverage.getClasses();
    }

    private CodeLines lines(Collection<IClassCoverage> types, IntPredicate wanted) {
        Map<String, Set<Integer>> lines = new HashMap<>();
        for (IClassCoverage type : types) {
            sourceOf(type).ifPresent(file -> {
                Set<Integer> found = lines.computeIfAbsent(file, key -> new TreeSet<>());
                for (int line = type.getFirstLine(); line >= 0 && line <= type.getLastLine(); line++) {
                    if (wanted.test(type.getLine(line).getStatus())) {
                        found.add(line);
                    }
                }
            });
        }
        return new CodeLines(lines);
    }

    /** Empty for generated code, which is not in a code root. */
    private Optional<String> sourceOf(IClassCoverage type) {
        if (type.getSourceFileName() == null) {
            return Optional.empty();
        }
        return codeRoots.stream().map(root -> root.resolve(type.getPackageName()).resolve(type.getSourceFileName()))
                .filter(Files::isRegularFile).map(Path::toString).findFirst();
    }
}
