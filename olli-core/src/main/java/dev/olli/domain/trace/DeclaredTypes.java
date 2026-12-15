package dev.olli.domain.trace;

import java.util.List;

public record DeclaredTypes(List<TestType> tests, List<CodeType> code) {
}
