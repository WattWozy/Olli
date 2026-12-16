package dev.olli.adapter;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.Charset;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

/** A command from {@code olli.yaml}, run in the managed project's directory. */
public final class ProjectCommand {

    private static final int SHOWN_OUTPUT_LINES = 30;

    private final Path project;
    private final List<String> parts;

    /** @param output the last lines it printed, or why it could not start */
    public record Result(boolean succeeded, String output) {
    }

    public ProjectCommand(Path project, List<String> parts) {
        this.project = project;
        this.parts = List.copyOf(parts);
    }

    /** @param placeholders text to replace in the command, such as {@code {group}}, with its value */
    public Result run(Map<String, String> placeholders) {
        List<String> arguments = parts.stream().map(part -> fill(part, placeholders)).toList();
        try {
            Path output = Files.createTempFile("olli-output", ".txt");
            try {
                return run(arguments, output);
            } finally {
                Files.deleteIfExists(output);
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private Result run(List<String> arguments, Path output) throws IOException {
        Process process;
        try {
            process = new ProcessBuilder(arguments).directory(project.toAbsolutePath().toFile())
                    .redirectErrorStream(true).redirectOutput(output.toFile()).start();
        } catch (IOException e) {
            return new Result(false, e.getMessage());
        }
        process.getOutputStream().close();
        int exitCode = waitFor(process);
        return exitCode == 0 ? new Result(true, lastLines(output))
                : new Result(false, "exit code " + exitCode + System.lineSeparator() + lastLines(output));
    }

    private static int waitFor(Process process) {
        try {
            return process.waitFor();
        } catch (InterruptedException e) {
            process.destroy();
            Thread.currentThread().interrupt();
            throw new IllegalStateException("interrupted while running a command", e);
        }
    }

    private static String fill(String part, Map<String, String> placeholders) {
        String filled = part;
        for (Map.Entry<String, String> placeholder : placeholders.entrySet()) {
            filled = filled.replace(placeholder.getKey(), placeholder.getValue());
        }
        return filled;
    }

    private static String lastLines(Path output) throws IOException {
        List<String> lines = new String(Files.readAllBytes(output), Charset.defaultCharset()).lines().toList();
        return String.join(System.lineSeparator(),
                lines.subList(Math.max(0, lines.size() - SHOWN_OUTPUT_LINES), lines.size()));
    }
}
