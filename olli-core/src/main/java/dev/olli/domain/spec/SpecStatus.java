package dev.olli.domain.spec;

import java.util.Arrays;
import java.util.Locale;
import java.util.Optional;

public enum SpecStatus {
    DRAFT, APPROVED, DEPRECATED;

    static Optional<SpecStatus> parse(String name) {
        return Arrays.stream(values()).filter(status -> status.label().equals(name)).findFirst();
    }

    public String label() {
        return name().toLowerCase(Locale.ROOT);
    }
}
