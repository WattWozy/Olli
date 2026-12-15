package dev.olli.adapter.cli;

public final class UsageException extends RuntimeException {

    static final String USAGE = """
            Usage:
              olli check [--project DIR] [--format console|json]
              olli trace <spec ID or class name> [--project DIR] [--format console|json]""";

    UsageException(String problem) {
        super(problem + System.lineSeparator() + USAGE);
    }
}
