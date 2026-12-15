package dev.olli.web.bootstrap;

import dev.olli.bootstrap.OlliApplication;
import dev.olli.bootstrap.OlliProject;
import dev.olli.bootstrap.Problems;
import java.io.PrintStream;
import java.util.Arrays;
import java.util.OptionalInt;
import org.springframework.boot.Banner;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.boot.web.server.PortInUseException;
import org.springframework.context.ConfigurableApplicationContext;

/** Entry point of the executable jar. Adds {@code serve} to the commands of olli-core (ADR 0029). */
public final class Olli {

    private static final int PROBLEM = 2;

    private Olli() {
    }

    /** @param exitCode empty while the server is running */
    record Result(OptionalInt exitCode, ConfigurableApplicationContext server) implements AutoCloseable {

        static Result finished(int exitCode) {
            return new Result(OptionalInt.of(exitCode), null);
        }

        String environment(String property) {
            return server.getEnvironment().getProperty(property);
        }

        @Override
        public void close() {
            if (server != null) {
                server.close();
            }
        }
    }

    public static void main(String[] args) {
        run(args, System.out, System.err).exitCode().ifPresent(System::exit);
    }

    static Result run(String[] args, PrintStream out, PrintStream err) {
        if (args.length == 0 || !args[0].equals("serve")) {
            return Result.finished(OlliApplication.run(args, out, err));
        }
        return Problems.explain(err, Result.finished(PROBLEM), () -> {
            ServeArguments arguments = ServeArguments.parse(Arrays.copyOfRange(args, 1, args.length));
            try {
                ConfigurableApplicationContext server = start(arguments);
                out.println("Olli is running at http://localhost:"
                        + server.getEnvironment().getProperty("local.server.port") + "/ (stop with Ctrl+C)");
                return new Result(OptionalInt.empty(), server);
            } catch (PortInUseException e) {
                err.println("Port " + e.getPort() + " is already in use, choose another with --port");
                return Result.finished(PROBLEM);
            }
        });
    }

    private static ConfigurableApplicationContext start(ServeArguments arguments) {
        return new SpringApplicationBuilder(OlliWebApplication.class)
                .bannerMode(Banner.Mode.OFF)
                .initializers(new OlliProject(arguments.project()))
                .run("--server.port=" + arguments.port());
    }
}
