package dev.olli.web.bootstrap;

import dev.olli.adapter.cli.UsageException;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Iterator;

/** @param port 0 picks a free one */
record ServeArguments(Path project, int port) {

    private static final int DEFAULT_PORT = 8080;
    private static final int MAX_PORT = 65_535;

    /** @param args everything after {@code serve} */
    static ServeArguments parse(String... args) {
        Path project = Path.of(".");
        int port = DEFAULT_PORT;
        Iterator<String> remaining = Arrays.asList(args).iterator();
        while (remaining.hasNext()) {
            String option = remaining.next();
            if (!remaining.hasNext()) {
                throw new UsageException(option + " needs a value");
            }
            String value = remaining.next();
            switch (option) {
                case "--project" -> project = Path.of(value);
                case "--port" -> port = port(value);
                default -> throw new UsageException("unknown option " + option);
            }
        }
        return new ServeArguments(project, port);
    }

    private static int port(String value) {
        try {
            int port = Integer.parseInt(value);
            if (port >= 0 && port <= MAX_PORT) {
                return port;
            }
        } catch (NumberFormatException e) {
            // reported below
        }
        throw new UsageException("invalid port '" + value + "'");
    }
}
