package dev.olli.bootstrap;

final class ConfigurationProblem extends RuntimeException {

    ConfigurationProblem(String message) {
        super(message);
    }
}
