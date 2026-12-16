package dev.olli.application.port.out;

/** A model could not be used, or gave no usable answer. The message is meant for people. */
public final class ModelException extends RuntimeException {

    public ModelException(String message) {
        super(message);
    }

    public ModelException(String message, Throwable cause) {
        super(message, cause);
    }
}
