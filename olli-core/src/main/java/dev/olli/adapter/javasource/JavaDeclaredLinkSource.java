package dev.olli.adapter.javasource;

import com.github.javaparser.JavaParser;
import com.github.javaparser.ParseResult;
import com.github.javaparser.ParserConfiguration;
import com.github.javaparser.ParserConfiguration.LanguageLevel;
import com.github.javaparser.Problem;
import com.github.javaparser.ast.CompilationUnit;
import dev.olli.adapter.SourceFiles;
import dev.olli.application.port.out.DeclaredLinkSource;
import dev.olli.domain.finding.Finding;
import dev.olli.domain.finding.Outcome;
import dev.olli.domain.finding.SourceLocation;
import dev.olli.domain.trace.CodeType;
import dev.olli.domain.trace.DeclaredTypes;
import dev.olli.domain.trace.TestType;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/** Reads Olli's annotations from Java source, without compiling it (ADR 0019). */
public final class JavaDeclaredLinkSource implements DeclaredLinkSource {

    private final JavaParser parser =
            new JavaParser(new ParserConfiguration().setLanguageLevel(LanguageLevel.JAVA_25));
    private final List<Path> testRoots;
    private final List<Path> codeRoots;

    public JavaDeclaredLinkSource(List<Path> testRoots, List<Path> codeRoots) {
        this.testRoots = List.copyOf(testRoots);
        this.codeRoots = List.copyOf(codeRoots);
    }

    @Override
    public Outcome<DeclaredTypes> load() {
        List<TestType> tests = new ArrayList<>();
        List<CodeType> code = new ArrayList<>();
        List<Finding> findings = new ArrayList<>();
        scan(testRoots, findings, reader -> tests.addAll(reader.testTypes()));
        scan(codeRoots, findings, reader -> code.addAll(reader.codeTypes()));
        return new Outcome<>(new DeclaredTypes(tests, code), findings);
    }

    private void scan(List<Path> roots, List<Finding> findings, Consumer<TypeReader> consumer) {
        for (Path file : SourceFiles.find(roots, name -> name.endsWith(".java"))) {
            ParseResult<CompilationUnit> result = parse(file);
            if (result.isSuccessful()) {
                consumer.accept(new TypeReader(file, result.getResult().orElseThrow(), findings));
            } else {
                findings.add(finding(file, result.getProblems().getFirst()));
            }
        }
    }

    private ParseResult<CompilationUnit> parse(Path file) {
        try {
            return parser.parse(file);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static Finding finding(Path file, Problem problem) {
        int line = problem.getLocation()
                .flatMap(range -> range.getBegin().getRange())
                .map(range -> range.begin.line).orElse(1);
        return Finding.error("REL-03", new SourceLocation(file.toString(), line),
                "cannot parse Java: " + problem.getMessage().lines().findFirst().orElse(""));
    }
}
