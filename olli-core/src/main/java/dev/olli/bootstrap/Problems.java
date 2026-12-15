package dev.olli.bootstrap;

import dev.olli.adapter.cli.UsageException;
import java.io.PrintStream;
import java.io.UncheckedIOException;
import java.util.function.Supplier;
import org.springframework.beans.BeansException;
import org.springframework.core.NestedExceptionUtils;

/** Turns the failures a user can fix into a message instead of a stack trace. */
public final class Problems {

    private Problems() {
    }

    /** @return the action's result, or {@code otherwise} after explaining the problem */
    public static <T> T explain(PrintStream err, T otherwise, Supplier<T> action) {
        try {
            return action.get();
        } catch (UsageException | ConfigurationProblem | UncheckedIOException e) {
            err.println(e.getMessage());
        } catch (BeansException e) {
            err.println("olli.yaml: " + NestedExceptionUtils.getMostSpecificCause(e).getMessage());
        }
        return otherwise;
    }
}
