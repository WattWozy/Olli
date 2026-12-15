package dev.olli.domain.predicate;

public final class PredicateSyntaxException extends RuntimeException {

    private final int line;

    PredicateSyntaxException(int line, String message) {
        super(message);
        this.line = line;
    }

    public int line() {
        return line;
    }
}
