package dev.olli.adapter;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.function.Predicate;
import java.util.stream.Stream;

/** Finds files below a set of roots in a stable order. */
public final class SourceFiles {

    private SourceFiles() {
    }

    public static List<Path> find(List<Path> roots, Predicate<String> fileName) {
        return roots.stream()
                .flatMap(root -> walk(root).stream())
                .filter(path -> fileName.test(path.getFileName().toString()))
                .distinct()
                .toList();
    }

    /** Skips directories named "fixtures" below a root, unless the root itself is one. */
    public static List<Path> findOutsideFixtures(List<Path> roots, Predicate<String> fileName) {
        return roots.stream()
                .flatMap(root -> walk(root).stream().filter(path -> !isFixture(root, path)))
                .filter(path -> fileName.test(path.getFileName().toString()))
                .distinct()
                .toList();
    }

    /**
     * The source file a class was compiled from, or empty if it is in no root, as with generated code.
     *
     * @param packagePath such as {@code shop/billing}
     */
    public static Optional<Path> sourceOf(List<Path> roots, String packagePath, String fileName) {
        return roots.stream().map(root -> root.resolve(packagePath).resolve(fileName))
                .filter(Files::isRegularFile).findFirst();
    }

    private static boolean isFixture(Path root, Path path) {
        for (Path part : root.relativize(path)) {
            if (part.toString().equals("fixtures")) {
                return true;
            }
        }
        return false;
    }

    private static List<Path> walk(Path root) {
        try (Stream<Path> paths = Files.walk(root)) {
            return paths.filter(Files::isRegularFile).sorted().toList();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
