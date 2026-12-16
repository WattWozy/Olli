package dev.olli.adapter.cli;

public final class UsageException extends RuntimeException {

    static final String USAGE = """
            Usage:
              olli check [--project DIR] [--format console|json]
              olli trace <spec ID or class name> [--project DIR] [--format console|json]
              olli cover [--project DIR] [--format console|json]
              olli red <spec ID> [--project DIR] [--format console|json]
              olli mutate [--project DIR] [--format console|json]
              olli ungated [--project DIR] [--format console|json]
              olli models [--project DIR] [--format console|json]
              olli serve [--project DIR] [--port NUMBER]""";

    public UsageException(String problem) {
        super(problem + System.lineSeparator() + USAGE);
    }
}
