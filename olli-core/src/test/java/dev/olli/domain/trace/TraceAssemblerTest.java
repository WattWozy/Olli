package dev.olli.domain.trace;

import static org.assertj.core.api.Assertions.assertThat;

import dev.olli.domain.finding.Finding;
import dev.olli.domain.finding.Outcome;
import dev.olli.domain.finding.SourceLocation;
import dev.olli.domain.spec.BusinessLayer;
import dev.olli.domain.spec.Spec;
import dev.olli.domain.spec.SpecSet;
import dev.olli.domain.spec.SpecStatus;
import dev.olli.domain.trace.CodeType.Kind;
import dev.olli.domain.trace.CodeType.Supertype;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.Test;

/** The CI invariants (REL-03, TEST-01, CODE-01). */
class TraceAssemblerTest {

    private static final SourceLocation HERE = new SourceLocation("f", 1);
    private static final List<TestCase> ONE_CASE = List.of(new TestCase("t", 1, true));

    private static SpecSet spec(SpecStatus status) {
        return new SpecSet(List.of(new Spec("INV-1", "T", "c", "o", status, "s",
                new BusinessLayer(List.of("g"), List.of("w"), List.of("t")), Optional.empty(), HERE)), Set.of("INV-1"));
    }

    private static TestType group(String name, String... ids) {
        return new TestType(name, HERE, Optional.of(List.of(ids)), Optional.empty(), ONE_CASE);
    }

    private static CodeType useCase(String name, String... ids) {
        return new CodeType(name, HERE, Optional.of(List.of(ids)), true, Kind.CLASS, List.of(), List.of());
    }

    private static Outcome<TraceGraph> assemble(SpecStatus status, List<TestType> tests, List<CodeType> code) {
        return TraceAssembler.assemble(spec(status), new DeclaredTypes(tests, code));
    }

    private static List<String> messages(Outcome<?> outcome) {
        return outcome.findings().stream().map(Finding::message).toList();
    }

    private static List<String> messagesFor(TestType test) {
        return messages(assemble(SpecStatus.APPROVED, List.of(group("T", "INV-1"), test), List.of(useCase("U", "INV-1"))));
    }

    @Test
    void linksSpecTestGroupAndUseCase() {
        var outcome = assemble(SpecStatus.APPROVED, List.of(group("a.T", "INV-1")), List.of(useCase("a.U", "INV-1")));

        assertThat(outcome.findings()).isEmpty();
        assertThat(outcome.value().rows()).singleElement().satisfies(row -> {
            assertThat(row.spec().id()).isEqualTo("INV-1");
            assertThat(row.testGroups()).extracting(TestType::name).containsExactly("a.T");
            assertThat(row.useCases()).extracting(CodeType::name).containsExactly("a.U");
        });
    }

    @Test
    void findsRowsBySpecIdOrClassName() {
        TraceGraph graph = assemble(SpecStatus.APPROVED,
                List.of(group("a.T", "INV-1")), List.of(useCase("a.U", "INV-1"))).value();

        assertThat(graph.find("INV-1")).hasSize(1);
        assertThat(graph.find("a.T")).hasSize(1);
        assertThat(graph.find("U")).hasSize(1);
        assertThat(graph.find("a")).isEmpty();
        assertThat(graph.find("INV-2")).isEmpty();
    }

    @Test
    void approvedSpecNeedsATestGroupAndAUseCase() {
        assertThat(messages(assemble(SpecStatus.APPROVED, List.of(), List.of())))
                .containsExactly("orphan spec: INV-1 has no test group", "orphan spec: INV-1 has no use case");
    }

    @Test
    void approvedSpecHasOnlyOneOfEach() {
        assertThat(messages(assemble(SpecStatus.APPROVED, List.of(group("T1", "INV-1"), group("T2", "INV-1")),
                List.of(useCase("U1", "INV-1"), useCase("U2", "INV-1")))))
                .containsExactly("INV-1 has more than one test group: T1, T2", "INV-1 has more than one use case: U1, U2");
    }

    @Test
    void draftNeedsNothingButLinksToItAreWarnings() {
        assertThat(messages(assemble(SpecStatus.DRAFT, List.of(), List.of()))).isEmpty();

        var linked = assemble(SpecStatus.DEPRECATED, List.of(group("T", "INV-1")), List.of(useCase("U", "INV-1")));
        assertThat(messages(linked)).containsExactly("T is linked to deprecated spec INV-1", "U is linked to deprecated spec INV-1");
        assertThat(linked.findings()).noneMatch(Finding::isError);
    }

    @Test
    void reportsOrphanTests() {
        assertThat(messagesFor(new TestType("X", HERE, Optional.empty(), Optional.empty(), ONE_CASE)))
                .containsExactly("orphan test: X has no spec ID");
        assertThat(messagesFor(group("X", "INV-9"))).containsExactly("orphan test: X refers to unknown spec INV-9");
    }

    @Test
    void testGroupNamesExactlyOneSpec() {
        assertThat(messagesFor(group("X", "INV-1", "INV-2"))).containsExactly("X must name exactly one spec");
        assertThat(messagesFor(group("X"))).containsExactly("X must name exactly one spec");
    }

    @Test
    void testGroupNeedsAnActiveTestCase() {
        var empty = new TestType("T", HERE, Optional.of(List.of("INV-1")), Optional.empty(), List.of(new TestCase("t", 1, false)));

        assertThat(messages(assemble(SpecStatus.APPROVED, List.of(empty), List.of(useCase("U", "INV-1")))))
                .containsExactly("test group T has no active test case");
    }

    @Test
    void ignoresHelperClasses() {
        assertThat(messagesFor(new TestType("Helper", HERE, Optional.empty(), Optional.empty(), List.of()))).isEmpty();
    }

    @Test
    void listsTechnicalTestsAndRequiresAReason() {
        var technical = new TestType("X", HERE, Optional.empty(), Optional.of("adapter"), ONE_CASE);
        var outcome = assemble(SpecStatus.DRAFT, List.of(technical), List.of());

        assertThat(outcome.findings()).isEmpty();
        assertThat(outcome.value().technicalTests()).containsExactly(technical);
        assertThat(messagesFor(new TestType("X", HERE, Optional.empty(), Optional.of(" "), ONE_CASE)))
                .containsExactly("X: @TechnicalTest needs a reason");
        assertThat(messagesFor(new TestType("X", HERE, Optional.of(List.of("INV-1")), Optional.of("r"), ONE_CASE)))
                .containsExactly("X has both @Spec and @TechnicalTest");
    }

    @Test
    void reportsOrphanUseCases() {
        List<TestType> tests = List.of(group("T", "INV-1"));
        CodeType linked = useCase("U", "INV-1");

        assertThat(messages(assemble(SpecStatus.APPROVED, tests,
                List.of(linked, new CodeType("X", HERE, Optional.empty(), true, Kind.CLASS, List.of(), List.of())))))
                .containsExactly("orphan use case: X has no spec ID");
        assertThat(messages(assemble(SpecStatus.APPROVED, tests, List.of(linked, useCase("X", "INV-9")))))
                .containsExactly("orphan use case: X refers to unknown spec INV-9");
        assertThat(messages(assemble(SpecStatus.APPROVED, tests, List.of(linked, useCase("X")))))
                .containsExactly("orphan use case: X has no spec ID");
        assertThat(messages(assemble(SpecStatus.APPROVED, tests,
                List.of(linked, new CodeType("Plain", HERE, Optional.empty(), false, Kind.CLASS, List.of(), List.of()))))).isEmpty();
    }

    @Test
    void linkToASpecWithBrokenMetadataIsNotUnknown() {
        var specs = new SpecSet(List.of(), Set.of("INV-1"));
        var types = new DeclaredTypes(List.of(group("T", "INV-1")), List.of(useCase("U", "INV-1")));

        assertThat(TraceAssembler.assemble(specs, types).findings()).isEmpty();
    }

    private static CodeType plain(String name, Kind kind, Supertype... supertypes) {
        return new CodeType(name, HERE, Optional.empty(), false, kind, List.of(supertypes), List.of());
    }

    private static Supertype implementing(String... candidates) {
        return new Supertype(List.of(candidates), true);
    }

    private static Supertype extending(String... candidates) {
        return new Supertype(List.of(candidates), false);
    }

    private static List<String> messagesForCode(CodeType... code) {
        return messages(assemble(SpecStatus.DRAFT, List.of(), List.of(code)));
    }

    @Test
    void classImplementingAnInputPortMustBeMarked() {
        CodeType port = plain("a.port.in.Pay", Kind.INTERFACE);

        assertThat(messagesForCode(port, plain("a.PayService", Kind.CLASS, implementing("a.Pay", "a.port.in.Pay"))))
                .containsExactly("a.PayService implements input port a.port.in.Pay but has no @UseCase");
        assertThat(messagesForCode(plain("a.PayService", Kind.CLASS, implementing("a.port.in.Pay"))))
                .as("port outside the code roots").hasSize(1);
        assertThat(messages(assemble(SpecStatus.APPROVED, List.of(group("T", "INV-1")), List.of(new CodeType("a.S", HERE,
                Optional.of(List.of("INV-1")), false, Kind.CLASS, List.of(implementing("a.port.in.Pay")), List.of())))))
                .as("@Spec alone is not enough").hasSize(1);
    }

    @Test
    void inputPortsAreFoundThroughAbstractClassesAndOtherInterfaces() {
        assertThat(messagesForCode(
                plain("a.port.in.Pay", Kind.INTERFACE),
                plain("a.Wide", Kind.INTERFACE, implementing("a.port.in.Pay")),
                plain("a.Base", Kind.ABSTRACT_CLASS, implementing("a.Wide")),
                plain("a.Real", Kind.CLASS, extending("a.Base"))))
                .containsExactly("a.Real implements input port a.port.in.Pay but has no @UseCase");
    }

    @Test
    void otherTypesNeedNoMark() {
        assertThat(messagesForCode(
                plain("a.port.in.Result", Kind.INTERFACE),
                plain("a.port.in.Ok", Kind.CLASS, implementing("a.port.in.Result")),
                plain("a.port.in.PayException", Kind.CLASS),
                plain("a.Special", Kind.CLASS, extending("a.port.in.PayException")),
                plain("a.Repo", Kind.CLASS, implementing("a.port.out.Repository")),
                plain("a.Loop", Kind.CLASS, extending("a.Loop")),
                plain("a.Report", Kind.CLASS, implementing("a.report.index.X"))))
                .isEmpty();
    }

    @Test
    void keepsTypesThatBelongToNoSpec() {
        var orphan = new TestType("X", HERE, Optional.empty(), Optional.empty(), ONE_CASE);
        var helper = new TestType("Helper", HERE, Optional.empty(), Optional.empty(), List.of());
        TraceGraph graph = assemble(SpecStatus.APPROVED, List.of(group("T", "INV-1"), orphan, helper),
                List.of(useCase("U", "INV-1"), useCase("V", "INV-9"), plain("P", Kind.CLASS))).value();

        assertThat(graph.orphanTests()).containsExactly(orphan);
        assertThat(graph.orphanUseCases()).extracting(CodeType::name).containsExactly("V");
    }

    @Test
    void findingsNameWhatTheyAreAbout() {
        var outcome = assemble(SpecStatus.APPROVED, List.of(group("T1", "INV-1"), group("T2", "INV-1"),
                group("X", "INV-9")), List.of(useCase("U", "INV-1")));

        assertThat(outcome.findings()).extracting(Finding::subjects)
                .containsExactly(List.of("X"), List.of("INV-1", "T1", "T2"));
    }
}
