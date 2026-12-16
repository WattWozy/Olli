package dev.olli.adapter;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.List;

/** The managed project's Java sources, for measurements that are valid only until one of them changes. */
public final class ProjectSources {

    private final Path project;
    private final List<Path> roots;

    public ProjectSources(Path project, List<Path> roots) {
        this.project = project;
        this.roots = List.copyOf(roots);
    }

    /** Changes when a source file is edited, added, removed or renamed. */
    public String fingerprint() {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            for (Path source : SourceFiles.find(roots, name -> name.endsWith(".java"))) {
                byte[] content = Files.readAllBytes(source);
                digest.update((relative(source.toString()) + "\n" + content.length + "\n").getBytes(StandardCharsets.UTF_8));
                digest.update(content);
            }
            return HexFormat.of().formatHex(digest.digest());
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** Where Olli keeps what it can measure again at any time (ADR 0032). */
    public Path measurement(String fileName) {
        return project.resolve(".olli").resolve(fileName);
    }

    /** The path from the project to a file, with forward slashes. */
    public String relative(String path) {
        return project.normalize().toAbsolutePath().relativize(Path.of(path).toAbsolutePath()).toString()
                .replace('\\', '/');
    }

    /** Reverses {@link #relative}. */
    public String resolve(String relative) {
        return project.resolve(relative).normalize().toString();
    }
}
