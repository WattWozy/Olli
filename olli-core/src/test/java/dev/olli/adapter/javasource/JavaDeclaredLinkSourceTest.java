package dev.olli.adapter.javasource;

import static org.assertj.core.api.Assertions.assertThat;

import dev.olli.domain.finding.Finding;
import dev.olli.domain.finding.Outcome;
import dev.olli.domain.trace.CodeType;
import dev.olli.domain.trace.DeclaredTypes;
import dev.olli.domain.trace.TestCase;
import dev.olli.domain.trace.TestType;
import dev.olli.domain.trace.CodeType.Kind;
import dev.olli.domain.trace.CodeType.Supertype;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class JavaDeclaredLinkSourceTest {

    @TempDir
    Path dir;
    private Path tests;
    private Path code;

    @BeforeEach
    void createRoots() throws Exception {
        tests = Files.createDirectory(dir.resolve("test"));
        code = Files.createDirectory(dir.resolve("main"));
    }

    private Outcome<DeclaredTypes> load() {
        return new JavaDeclaredLinkSource(List.of(tests), List.of(code)).load();
    }

    private TestType test(String source) throws Exception {
        Files.writeString(tests.resolve("X.java"), source);
        var outcome = load();
        assertThat(outcome.findings()).isEmpty();
        return outcome.value().tests().getFirst();
    }

    private Optional<CodeType> code(String source) throws Exception {
        Files.writeString(code.resolve("X.java"), source);
        return load().value().code().stream().findFirst();
    }

    private List<String> problems(String source) throws Exception {
        Files.writeString(tests.resolve("X.java"), source);
        return load().findings().stream().map(Finding::message).toList();
    }

    @Test
    void readsTestGroup() throws Exception {
        TestType type = test("""
                package a.b;
                import dev.olli.annotations.Spec;
                import org.junit.jupiter.api.*;
                @Spec("INV-1")
                class X {
                    @Test void one() {}
                    @Disabled @Test void off() {}
                    void helper() {}
                    @Nested class Inner { @ParameterizedTest void two(int i) {} }
                }
                """);

        assertThat(type.name()).isEqualTo("a.b.X");
        assertThat(type.location().line()).isEqualTo(5);
        assertThat(type.specIds()).contains(List.of("INV-1"));
        assertThat(type.technicalReason()).isEmpty();
        assertThat(type.tests()).isEqualTo(3);
        assertThat(type.activeTests()).isEqualTo(2);
        assertThat(type.cases()).containsExactly(new TestCase("one", 6, true), new TestCase("off", 7, false),
                new TestCase("two", 9, true));
    }

    @Test
    void disabledClassHasNoActiveTests() throws Exception {
        TestType type = test("@org.junit.jupiter.api.Disabled class X { @Test void one() {} }");

        assertThat(type.tests()).isEqualTo(1);
        assertThat(type.activeTests()).isZero();
    }

    @Test
    void readsTechnicalReason() throws Exception {
        assertThat(test("import dev.olli.annotations.*; @TechnicalTest(\"adapter\") class X { @Test void t() {} }")
                .technicalReason()).contains("adapter");
    }

    @Test
    void readsUseCaseWithSeveralSpecs() throws Exception {
        assertThat(code("""
                import dev.olli.annotations.*;
                @UseCase @Spec(value = {"INV-1", "INV-2"}) record X() {}
                """)).hasValueSatisfying(type -> {
                    assertThat(type.useCase()).isTrue();
                    assertThat(type.specIds()).contains(List.of("INV-1", "INV-2"));
                });
    }

    @Test
    void acceptsFullyQualifiedAnnotations() throws Exception {
        assertThat(code("@dev.olli.annotations.Spec(\"INV-1\") class X {}"))
                .hasValueSatisfying(type -> assertThat(type.specIds()).contains(List.of("INV-1")));
    }

    @Test
    void ignoresAnnotationsOfTheSameNameFromElsewhere() throws Exception {
        assertThat(code("import other.Spec; @Spec(\"INV-1\") class X {}"))
                .hasValueSatisfying(type -> assertThat(type.specIds()).isEmpty());
    }

    @Test
    void reportsValueThatIsNotALiteral() throws Exception {
        assertThat(problems("import dev.olli.annotations.Spec; @Spec(Ids.A) class X { @Test void t() {} }"))
                .containsExactly("X: @Spec must use string literals");
    }

    @Test
    void reportsNestedSpec() throws Exception {
        assertThat(problems("""
                import dev.olli.annotations.*;
                @Spec("INV-1") class X { @Spec("INV-2") @Nested class Y { @Test void t() {} } }
                """)).containsExactly("X.Y: @Spec is only allowed on a top-level type");
    }

    @Test
    void reportsUnparseableSource() throws Exception {
        assertThat(problems("class {")).singleElement().asString().startsWith("cannot parse Java");
    }

    private List<CodeType> codeTypes(String source) throws Exception {
        Files.writeString(code.resolve("X.java"), source);
        return load().value().code();
    }

    @Test
    void readsSupertypesWithEveryNameTheyCouldMean() throws Exception {
        assertThat(codeTypes("""
                package a;
                import b.port.in.Pay;
                import c.*;
                class X extends Base implements Pay, d.port.in.Run, Other<String> {}
                """)).singleElement().satisfies(type -> assertThat(type.supertypes()).containsExactly(
                new Supertype(List.of("a.Base", "c.Base"), false),
                new Supertype(List.of("b.port.in.Pay"), true),
                new Supertype(List.of("d.port.in.Run", "a.d.port.in.Run", "c.d.port.in.Run"), true),
                new Supertype(List.of("a.Other", "c.Other"), true)));
    }

    @Test
    void readsKindsAndNestedTypes() throws Exception {
        assertThat(codeTypes("""
                package a;
                abstract class X {
                    interface I {}
                    record R() implements I {}
                    enum E { A }
                }
                """)).extracting(CodeType::name, CodeType::kind).containsExactly(
                org.assertj.core.groups.Tuple.tuple("a.X", Kind.ABSTRACT_CLASS),
                org.assertj.core.groups.Tuple.tuple("a.X.I", Kind.INTERFACE),
                org.assertj.core.groups.Tuple.tuple("a.X.R", Kind.CLASS),
                org.assertj.core.groups.Tuple.tuple("a.X.E", Kind.CLASS));
    }

    @Test
    void readsMethodNames() throws Exception {
        assertThat(codeTypes("class X { X() {} public void run() {} private int help(int i) { return i; } }"))
                .singleElement().satisfies(type -> assertThat(type.methods()).containsExactly("run", "help"));
    }
}
