package dev.olli.adapter.coverage;

import dev.olli.adapter.SourceFiles;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.lang.classfile.ClassFile;
import java.lang.classfile.ClassModel;
import java.lang.classfile.CodeElement;
import java.lang.classfile.MethodModel;
import java.lang.classfile.constantpool.ClassEntry;
import java.lang.classfile.instruction.InvokeDynamicInstruction;
import java.lang.classfile.instruction.InvokeInstruction;
import java.lang.classfile.instruction.LineNumber;
import java.lang.constant.ClassDesc;
import java.lang.constant.DirectMethodHandleDesc;
import java.lang.reflect.AccessFlag;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.jacoco.core.analysis.IClassCoverage;

/**
 * Finds the interfaces a test group touches, since they have no lines to cover themselves (ADR 0035).
 * Names inside this class are JVM names, such as {@code shop/Orders}.
 */
final class TouchedInterfaces {

    private static final String LAMBDA_FACTORY = "Ljava/lang/invoke/LambdaMetafactory;";

    private final Map<String, ClassModel> types = new HashMap<>();
    private final Set<String> interfaces;
    private final Set<String> coveredMethods = new HashSet<>();
    private final Set<String> touched = new HashSet<>();

    TouchedInterfaces(List<Path> classes, List<Path> testClasses) {
        read(testClasses);
        read(classes);
        interfaces = SourceFiles.find(classes, name -> name.endsWith(".class")).stream().map(TouchedInterfaces::parse)
                .filter(type -> type.flags().has(AccessFlag.INTERFACE) && !type.flags().has(AccessFlag.ANNOTATION))
                .map(type -> type.thisClass().asInternalName()).collect(Collectors.toSet());
    }

    private void read(List<Path> directories) {
        SourceFiles.find(directories.stream().filter(Files::isDirectory).toList(), name -> name.endsWith(".class"))
                .forEach(file -> {
                    ClassModel type = parse(file);
                    types.put(type.thisClass().asInternalName(), type);
                });
    }

    private static ClassModel parse(Path file) {
        try {
            return ClassFile.of().parse(file);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** @return qualified names as written in source */
    Set<String> by(Collection<IClassCoverage> code, Collection<IClassCoverage> tests) {
        List<IClassCoverage> covered = Stream.concat(code.stream(), tests.stream())
                .filter(type -> type.getInstructionCounter().getCoveredCount() > 0).toList();
        covered.forEach(type -> type.getMethods().stream()
                .filter(method -> method.getInstructionCounter().getCoveredCount() > 0)
                .forEach(method -> coveredMethods.add(key(type.getName(), method.getName(), method.getDesc()))));
        for (IClassCoverage type : covered) {
            touch(type.getName());
            boolean isCode = code.contains(type);
            types.get(type.getName()).methods().forEach(method -> scan(method, type, isCode));
        }
        return touched.stream().map(name -> name.replace('/', '.').replace('$', '.')).collect(Collectors.toSet());
    }

    /** Calls count only in code, lambdas also in tests, where they are fakes. */
    private void scan(MethodModel method, IClassCoverage coverage, boolean isCode) {
        if (method.code().isEmpty()) {
            return;
        }
        boolean lineCovered = false;
        for (CodeElement element : method.code().get()) {
            switch (element) {
                case LineNumber line ->
                        lineCovered = JacocoTestGroupRunner.isCovered(coverage.getLine(line.line()).getStatus());
                case InvokeInstruction call -> {
                    if (isCode && lineCovered) {
                        touch(call.owner().asInternalName());
                    }
                }
                case InvokeDynamicInstruction dynamic when isLambda(dynamic) -> scanLambda(dynamic, isCode && lineCovered);
                default -> { }
            }
        }
    }

    private static boolean isLambda(InvokeDynamicInstruction dynamic) {
        return dynamic.bootstrapMethod().owner().descriptorString().equals(LAMBDA_FACTORY);
    }

    /** A lambda or method reference implements one interface and may call another, as in {@code orders::find}. */
    private void scanLambda(InvokeDynamicInstruction dynamic, boolean coveredCode) {
        dynamic.bootstrapArgs().stream().filter(DirectMethodHandleDesc.class::isInstance)
                .map(DirectMethodHandleDesc.class::cast).forEach(body -> {
                    String owner = internalName(body.owner());
                    if (coveredMethods.contains(key(owner, body.methodName(), body.lookupDescriptor()))) {
                        touch(internalName(dynamic.typeSymbol().returnType()));
                    }
                    if (coveredCode) {
                        touch(owner);
                    }
                });
    }

    /** Touching a type touches every interface above it. */
    private void touch(String name) {
        if (interfaces.contains(name)) {
            touched.add(name);
        }
        ClassModel type = types.get(name);
        if (type != null) {
            type.superclass().map(ClassEntry::asInternalName).ifPresent(this::touch);
            type.interfaces().forEach(found -> touch(found.asInternalName()));
        }
    }

    private static String key(String owner, String method, String descriptor) {
        return owner + "." + method + descriptor;
    }

    private static String internalName(ClassDesc type) {
        String descriptor = type.descriptorString();
        return type.isClassOrInterface() ? descriptor.substring(1, descriptor.length() - 1) : descriptor;
    }
}
