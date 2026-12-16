package dev.olli.adapter.cli;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;

/** @param query what to trace, or the spec whose tests should be red; empty for other commands */
public record CliArguments(Command command, String query, Path project, Format format) {

    public enum Command { CHECK, TRACE, COVER, RED, MUTATE, UNGATED, MODELS }

    public enum Format { CONSOLE, JSON }

    /** @throws UsageException if the arguments make no sense */
    public static CliArguments parse(String... args) {
        List<String> words = new ArrayList<>();
        Path project = Path.of(".");
        Format format = Format.CONSOLE;
        Iterator<String> remaining = Arrays.asList(args).iterator();
        while (remaining.hasNext()) {
            String arg = remaining.next();
            switch (arg) {
                case "--project" -> project = Path.of(valueOf(arg, remaining));
                case "--format" -> format = choose(Format.values(), "format", valueOf(arg, remaining));
                default -> {
                    if (arg.startsWith("--")) {
                        throw new UsageException("unknown option " + arg);
                    }
                    words.add(arg);
                }
            }
        }
        if (words.isEmpty()) {
            throw new UsageException("no command given");
        }
        Command command = choose(Command.values(), "command", words.getFirst());
        boolean takesQuery = command == Command.TRACE || command == Command.RED;
        int expected = takesQuery ? 2 : 1;
        if (words.size() != expected) {
            throw new UsageException("wrong number of arguments for " + words.getFirst());
        }
        return new CliArguments(command, takesQuery ? words.getLast() : "", project, format);
    }

    private static String valueOf(String option, Iterator<String> remaining) {
        if (!remaining.hasNext()) {
            throw new UsageException(option + " needs a value");
        }
        return remaining.next();
    }

    private static <E extends Enum<E>> E choose(E[] options, String kind, String name) {
        return Arrays.stream(options)
                .filter(option -> option.name().toLowerCase(Locale.ROOT).equals(name))
                .findFirst()
                .orElseThrow(() -> new UsageException("unknown " + kind + " '" + name + "'"));
    }
}
