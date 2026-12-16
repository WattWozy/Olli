package dev.olli.domain.trace;

import dev.olli.domain.finding.Finding;
import dev.olli.domain.finding.Outcome;
import dev.olli.domain.finding.SourceLocation;
import dev.olli.domain.spec.Spec;
import dev.olli.domain.spec.SpecSet;
import dev.olli.domain.spec.SpecStatus;
import java.util.ArrayList;
import java.util.List;

/** Links the three columns and checks the CI invariants (TEST-01, CODE-01, REL-03). */
public final class TraceAssembler {

    private final SpecSet specs;
    private final List<TestType> groups = new ArrayList<>();
    private final List<TestType> technicalTests = new ArrayList<>();
    private final List<CodeType> useCases = new ArrayList<>();
    private final List<Finding> findings = new ArrayList<>();

    private TraceAssembler(SpecSet specs) {
        this.specs = specs;
    }

    public static Outcome<TraceGraph> assemble(SpecSet specs, DeclaredTypes types) {
        var assembler = new TraceAssembler(specs);
        types.tests().forEach(test -> assembler.tagged(test.name(), () -> assembler.addTest(test)));
        types.code().forEach(type -> assembler.tagged(type.name(), () -> assembler.addCode(type)));
        assembler.checkInputPorts(types.code());
        List<TraceRow> rows = specs.specs().stream().map(assembler::row).toList();
        return new Outcome<>(new TraceGraph(rows, List.copyOf(assembler.technicalTests),
                assembler.orphanTests(types.tests(), rows), orphanUseCases(types.code(), rows), List.of()), assembler.findings);
    }

    private List<TestType> orphanTests(List<TestType> tests, List<TraceRow> rows) {
        return tests.stream()
                .filter(test -> test.tests() > 0 || test.specIds().isPresent() || test.technicalReason().isPresent())
                .filter(test -> !technicalTests.contains(test))
                .filter(test -> rows.stream().noneMatch(row -> row.testGroups().contains(test))).toList();
    }

    private static List<CodeType> orphanUseCases(List<CodeType> code, List<TraceRow> rows) {
        InputPorts ports = new InputPorts(code);
        return code.stream()
                .filter(type -> type.useCase() || type.specIds().isPresent() || ports.implementedBy(type).isPresent())
                .filter(type -> rows.stream().noneMatch(row -> row.useCases().contains(type))).toList();
    }

    /** Marks the findings of a step as being about one subject. */
    private void tagged(String subject, Runnable step) {
        int before = findings.size();
        step.run();
        findings.subList(before, findings.size()).replaceAll(finding -> finding.about(subject));
    }

    private void addTest(TestType test) {
        if (test.technicalReason().isPresent()) {
            addTechnicalTest(test, test.technicalReason().get());
        } else if (test.specIds().isEmpty()) {
            if (test.tests() > 0) {
                error("TEST-01", test.location(), "orphan test: " + test.name() + " has no spec ID");
            }
        } else if (test.specIds().get().size() != 1) {
            error("TEST-01", test.location(), test.name() + " must name exactly one spec");
        } else {
            String id = test.specIds().get().getFirst();
            if (!specs.knownIds().contains(id)) {
                error("TEST-01", test.location(), "orphan test: " + test.name() + " refers to unknown spec " + id);
                return;
            }
            if (test.activeTests() == 0) {
                error("TEST-01", test.location(), "test group " + test.name() + " has no active test case");
            }
            groups.add(test);
        }
    }

    private void addTechnicalTest(TestType test, String reason) {
        if (test.specIds().isPresent()) {
            error("TEST-01", test.location(), test.name() + " has both @Spec and @TechnicalTest");
        } else if (reason.isBlank()) {
            error("TEST-01", test.location(), test.name() + ": @TechnicalTest needs a reason");
        } else {
            technicalTests.add(test);
        }
    }

    private void addCode(CodeType type) {
        List<String> ids = type.specIds().orElse(List.of());
        if (ids.isEmpty()) {
            if (type.useCase() || type.specIds().isPresent()) {
                error("REL-03", type.location(), "orphan use case: " + type.name() + " has no spec ID");
            }
            return;
        }
        ids.stream().filter(id -> !specs.knownIds().contains(id)).forEach(id -> error("REL-03", type.location(),
                "orphan use case: " + type.name() + " refers to unknown spec " + id));
        useCases.add(type);
    }

    private void checkInputPorts(List<CodeType> code) {
        InputPorts ports = new InputPorts(code);
        code.stream().filter(type -> !type.useCase()).forEach(type -> ports.implementedBy(type).ifPresent(
                port -> tagged(type.name(), () -> error("REL-03", type.location(),
                        type.name() + " implements input port " + port + " but has no @UseCase"))));
    }

    private TraceRow row(Spec spec) {
        List<TestType> specGroups = groups.stream()
                .filter(group -> group.specIds().orElseThrow().contains(spec.id())).toList();
        List<CodeType> specUseCases = useCases.stream()
                .filter(useCase -> useCase.specIds().orElseThrow().contains(spec.id())).toList();
        if (spec.status() == SpecStatus.APPROVED) {
            requireExactlyOne(spec, "TEST-01", "test group", specGroups.stream().map(TestType::name).toList());
            requireExactlyOne(spec, "CODE-01", "use case", specUseCases.stream().map(CodeType::name).toList());
        } else {
            specGroups.forEach(group -> warnNotApproved(spec, "TEST-01", group.location(), group.name()));
            specUseCases.forEach(useCase -> warnNotApproved(spec, "CODE-01", useCase.location(), useCase.name()));
        }
        return new TraceRow(spec, specGroups, specUseCases);
    }

    private void requireExactlyOne(Spec spec, String requirement, String kind, List<String> names) {
        if (names.isEmpty()) {
            tagged(spec.id(), () ->
                    error(requirement, spec.location(), "orphan spec: " + spec.id() + " has no " + kind));
        } else if (names.size() > 1) {
            List<String> subjects = new ArrayList<>(List.of(spec.id()));
            subjects.addAll(names);
            findings.add(Finding.error(requirement, spec.location(), spec.id() + " has more than one " + kind + ": "
                    + String.join(", ", names)).about(subjects));
        }
    }

    private void warnNotApproved(Spec spec, String requirement, SourceLocation location, String name) {
        findings.add(Finding.warning(requirement, location,
                name + " is linked to " + spec.status().label() + " spec " + spec.id()).about(name));
    }

    private void error(String requirement, SourceLocation location, String message) {
        findings.add(Finding.error(requirement, location, message));
    }
}
