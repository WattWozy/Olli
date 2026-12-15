package dev.olli.domain.glossary;

import java.util.Arrays;
import java.util.Locale;
import java.util.Optional;

public enum TermType {
    ENUM, DATE, MONEY, INTEGER, DECIMAL, BOOLEAN, TEXT;

    static Optional<TermType> parse(String name) {
        return Arrays.stream(values())
                .filter(type -> type.name().toLowerCase(Locale.ROOT).equals(name))
                .findFirst();
    }
}
