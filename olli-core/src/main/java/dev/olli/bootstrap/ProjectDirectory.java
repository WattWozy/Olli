package dev.olli.bootstrap;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

/** Resolves configured roots. A root that is missing would hide problems, so it is an error. */
record ProjectDirectory(Path path) {

    Path configFile() {
        Path file = path.resolve("olli.yaml");
        if (!Files.isRegularFile(file)) {
            throw new ConfigurationProblem(file + ": olli.yaml not found");
        }
        return file;
    }

    List<Path> roots(String property, List<String> roots) {
        if (roots == null || roots.isEmpty()) {
            throw new ConfigurationProblem(property + " is not set in olli.yaml");
        }
        return roots.stream().map(root -> {
            Path resolved = path.resolve(root).normalize();
            if (!Files.isDirectory(resolved)) {
                throw new ConfigurationProblem(property + ": no such directory " + resolved);
            }
            return resolved;
        }).toList();
    }
}
