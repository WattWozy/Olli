package dev.olli.adapter.javasource;

import com.github.javaparser.ast.CompilationUnit;
import com.github.javaparser.ast.body.BodyDeclaration;
import com.github.javaparser.ast.body.MethodDeclaration;
import com.github.javaparser.ast.body.TypeDeclaration;
import com.github.javaparser.ast.expr.AnnotationExpr;
import com.github.javaparser.ast.expr.ArrayInitializerExpr;
import com.github.javaparser.ast.expr.Expression;
import com.github.javaparser.ast.expr.NormalAnnotationExpr;
import com.github.javaparser.ast.expr.SingleMemberAnnotationExpr;
import com.github.javaparser.ast.expr.StringLiteralExpr;
import com.github.javaparser.ast.nodeTypes.NodeWithAnnotations;
import dev.olli.domain.finding.Finding;
import dev.olli.domain.finding.SourceLocation;
import dev.olli.domain.trace.CodeType;
import dev.olli.domain.trace.TestType;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/** Reads the declarations of one source file. */
final class TypeReader {

    private static final String ANNOTATIONS = "dev.olli.annotations";
    private static final Set<String> JUNIT_TESTS =
            Set.of("Test", "ParameterizedTest", "RepeatedTest", "TestFactory", "TestTemplate");

    private final Path file;
    private final CompilationUnit unit;
    private final List<Finding> findings;

    TypeReader(Path file, CompilationUnit unit, List<Finding> findings) {
        this.file = file;
        this.unit = unit;
        this.findings = findings;
    }

    List<TestType> testTypes() {
        return unit.getTypes().stream().map(type -> {
            rejectNestedSpecs(type, type.getNameAsString());
            return new TestType(name(type), location(type), specIds(type),
                    annotation(type, "TechnicalTest").map(found -> String.join("", literals(type, found))),
                    countTests(type, true, false), countTests(type, true, true));
        }).toList();
    }

    List<CodeType> codeTypes() {
        return unit.getTypes().stream().map(type -> {
            rejectNestedSpecs(type, type.getNameAsString());
            return new CodeType(name(type), location(type), specIds(type), annotation(type, "UseCase").isPresent());
        }).toList();
    }

    private Optional<List<String>> specIds(TypeDeclaration<?> type) {
        return annotation(type, "Spec").map(found -> literals(type, found));
    }

    private static int countTests(TypeDeclaration<?> type, boolean enabled, boolean onlyActive) {
        boolean active = enabled && !has(type, Set.of("Disabled"));
        int count = 0;
        for (BodyDeclaration<?> member : type.getMembers()) {
            if (member instanceof TypeDeclaration<?> nested) {
                count += countTests(nested, active, onlyActive);
            } else if (member instanceof MethodDeclaration method && has(method, JUNIT_TESTS)
                    && (!onlyActive || active && !has(method, Set.of("Disabled")))) {
                count++;
            }
        }
        return count;
    }

    private void rejectNestedSpecs(TypeDeclaration<?> type, String path) {
        for (BodyDeclaration<?> member : type.getMembers()) {
            if (member instanceof TypeDeclaration<?> nested) {
                String nestedPath = path + "." + nested.getNameAsString();
                annotation(nested, "Spec").ifPresent(found -> findings.add(Finding.error("REL-03",
                        location(nested), nestedPath + ": @Spec is only allowed on a top-level type")));
                rejectNestedSpecs(nested, nestedPath);
            }
        }
    }

    /** Source has no resolved types, so one of Olli's annotations is recognised by its import or full name. */
    private Optional<AnnotationExpr> annotation(TypeDeclaration<?> type, String name) {
        String qualified = ANNOTATIONS + "." + name;
        boolean imported = unit.getImports().stream().filter(found -> !found.isStatic()).anyMatch(found ->
                found.getNameAsString().equals(found.isAsterisk() ? ANNOTATIONS : qualified));
        return type.getAnnotations().stream()
                .filter(found -> found.getNameAsString().equals(qualified)
                        || imported && found.getNameAsString().equals(name))
                .findFirst();
    }

    private List<String> literals(TypeDeclaration<?> type, AnnotationExpr annotation) {
        List<Expression> values = new ArrayList<>();
        if (annotation instanceof SingleMemberAnnotationExpr single) {
            values.add(single.getMemberValue());
        } else if (annotation instanceof NormalAnnotationExpr normal) {
            normal.getPairs().forEach(pair -> values.add(pair.getValue()));
        }
        List<String> literals = new ArrayList<>();
        for (Expression value : values) {
            List<Expression> items = value instanceof ArrayInitializerExpr array ? array.getValues() : List.of(value);
            for (Expression item : items) {
                if (item instanceof StringLiteralExpr literal) {
                    literals.add(literal.asString());
                } else {
                    findings.add(Finding.error("REL-03", location(type), type.getNameAsString() + ": @"
                            + annotation.getName().getIdentifier() + " must use string literals"));
                }
            }
        }
        return literals;
    }

    private static boolean has(NodeWithAnnotations<?> node, Set<String> simpleNames) {
        return node.getAnnotations().stream()
                .anyMatch(found -> simpleNames.contains(found.getName().getIdentifier()));
    }

    private static String name(TypeDeclaration<?> type) {
        return type.getFullyQualifiedName().orElseGet(type::getNameAsString);
    }

    private SourceLocation location(TypeDeclaration<?> type) {
        return new SourceLocation(file.toString(), type.getName().getBegin().map(begin -> begin.line).orElse(1));
    }
}
