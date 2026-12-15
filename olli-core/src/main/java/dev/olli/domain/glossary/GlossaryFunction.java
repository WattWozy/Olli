package dev.olli.domain.glossary;

import java.util.List;

public record GlossaryFunction(String name, List<TermType> parameters, TermType returns) {
}
