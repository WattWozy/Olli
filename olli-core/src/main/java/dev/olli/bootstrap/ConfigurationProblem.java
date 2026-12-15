package dev.olli.bootstrap;

/** Something in {@code olli.yaml} or the project's layout that the user has to fix. */
public final class ConfigurationProblem extends RuntimeException {

    ConfigurationProblem(String message) {
        super(message);
    }
}
