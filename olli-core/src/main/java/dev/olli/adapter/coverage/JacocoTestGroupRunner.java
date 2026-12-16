package dev.olli.adapter.coverage;

import dev.olli.application.port.out.TestGroupRunner;
import dev.olli.domain.coverage.CodeLines;
import java.io.File;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.Charset;
import java.nio.file.Files;
import java.nio.file.Path;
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
import org.jacoco.core.data.ExecutionDataStore;
import org.jacoco.core.tools.ExecFileLoader;

/** Runs a configured command per test group and reads the JaCoCo data it leaves behind (ADR 0032). */
public final class JacocoTestGroupRunner implements TestGroupRunner {

    private static final String GROUP = "{group}";
    private static final String EXEC = "{exec}";
    private static final int SHOWN_OUTPUT_LINES = 30;

    private final Path project;
    private final List<String> command;
    private final List<Path> classes;
    private final List<Path> codeRoots;

    /**
     * @param command {@code {group}} stands for the test class, {@code {exec}} for the file JaCoCo has to write
     * @param classes directories with the compiled code
     */
    public JacocoTestGroupRunner(Path project, List<String> command, List<Path> classes, List<Path> codeRoots) {
        this.project = project;
        this.command = List.copyOf(command);
        this.classes = List.copyOf(classes);
        this.codeRoots = List.copyOf(codeRoots);
    }

    @Override
    public Run run(String testGroup) {
        try {
            Path directory = Files.createTempDirectory("olli-cover");
            Path exec = directory.resolve("jacoco.exec");
            Path output = directory.resolve("output.txt");
            try {
                return run(testGroup, exec, output);
            } finally {
                Files.deleteIfExists(exec);
                Files.deleteIfExists(output);
                Files.deleteIfExists(directory);
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private Run run(String testGroup, Path exec, Path output) throws IOException {
        List<String> arguments = command.stream()
                .map(part -> part.replace(GROUP, testGroup).replace(EXEC, exec.toString())).toList();
        Process process;
        try {
            process = new ProcessBuilder(arguments).directory(project.toAbsolutePath().toFile())
                    .redirectErrorStream(true).redirectOutput(output.toFile()).start();
        } catch (IOException e) {
            return Run.failed(e.getMessage());
        }
        int exitCode = waitFor(process);
        if (exitCode != 0) {
            return Run.failed("exit code " + exitCode + System.lineSeparator() + lastLines(output));
        }
        if (!Files.isRegularFile(exec)) {
            return Run.failed("the command wrote no coverage; it has to pass " + EXEC + " to JaCoCo as the destination file");
        }
        ExecFileLoader loader = new ExecFileLoader();
        loader.load(exec.toFile());
        return Run.passed(lines(loader.getExecutionDataStore(), status -> (status & ICounter.FULLY_COVERED) != 0));
    }

    private static int waitFor(Process process) {
        try {
            process.getOutputStream().close();
            return process.waitFor();
        } catch (InterruptedException e) {
            process.destroy();
            Thread.currentThread().interrupt();
            throw new IllegalStateException("interrupted while running tests", e);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static String lastLines(Path output) throws IOException {
        List<String> lines = new String(Files.readAllBytes(output), Charset.defaultCharset()).lines().toList();
        return String.join(System.lineSeparator(), lines.subList(Math.max(0, lines.size() - SHOWN_OUTPUT_LINES), lines.size()));
    }

    @Override
    public CodeLines executableLines() {
        return lines(new ExecutionDataStore(), status -> status != ICounter.EMPTY);
    }

    private CodeLines lines(ExecutionDataStore executed, IntPredicate wanted) {
        CoverageBuilder coverage = new CoverageBuilder();
        Analyzer analyzer = new Analyzer(executed, coverage);
        for (Path directory : classes) {
            try {
                analyzer.analyzeAll(new File(directory.toString()));
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        }
        Map<String, Set<Integer>> lines = new HashMap<>();
        for (IClassCoverage type : coverage.getClasses()) {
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
