package dev.olli.domain.coverage;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.SortedMap;
import java.util.SortedSet;
import java.util.TreeMap;
import java.util.TreeSet;

/** Line numbers by source file. Files without lines are left out. */
public record CodeLines(Map<String, Set<Integer>> byFile) {

    public static final CodeLines NONE = new CodeLines(Map.of());

    public CodeLines {
        SortedMap<String, Set<Integer>> sorted = new TreeMap<>();
        byFile.forEach((file, lines) -> {
            if (!lines.isEmpty()) {
                sorted.put(file, Collections.unmodifiableSortedSet(new TreeSet<>(lines)));
            }
        });
        byFile = Collections.unmodifiableSortedMap(sorted);
    }

    public Set<String> files() {
        return byFile.keySet();
    }

    public SortedSet<Integer> in(String file) {
        return new TreeSet<>(byFile.getOrDefault(file, Set.of()));
    }

    public CodeLines plus(CodeLines other) {
        Map<String, Set<Integer>> sum = new TreeMap<>(byFile);
        other.byFile.forEach((file, lines) -> {
            SortedSet<Integer> both = in(file);
            both.addAll(lines);
            sum.put(file, both);
        });
        return new CodeLines(sum);
    }

    /** The lines in both. */
    public CodeLines and(CodeLines other) {
        return minus(minus(other));
    }

    public CodeLines minus(CodeLines other) {
        Map<String, Set<Integer>> rest = new TreeMap<>();
        byFile.forEach((file, lines) -> {
            SortedSet<Integer> left = in(file);
            left.removeAll(other.in(file));
            rest.put(file, left);
        });
        return new CodeLines(rest);
    }

    /**
     * The lines in a file as text, such as "4-8" and "13".
     *
     * @param executable decides what interrupts a range: only an executable line that is not in it
     */
    public List<String> ranges(String file, CodeLines executable) {
        SortedSet<Integer> lines = in(file);
        SortedSet<Integer> all = executable.in(file);
        all.addAll(lines);
        List<String> ranges = new ArrayList<>();
        Integer first = null;
        Integer last = null;
        for (Integer line : all) {
            if (lines.contains(line)) {
                first = first == null ? line : first;
                last = line;
            } else if (first != null) {
                ranges.add(range(first, last));
                first = null;
            }
        }
        if (first != null) {
            ranges.add(range(first, last));
        }
        return ranges;
    }

    private static String range(Integer first, Integer last) {
        return first.equals(last) ? first.toString() : first + "-" + last;
    }

    /** @param className simple or qualified name of a top-level class */
    public boolean touches(String className) {
        return files().stream().anyMatch(file -> isFileOf(file, className));
    }

    /** @param className simple or qualified name of a top-level class */
    public static boolean isFileOf(String file, String className) {
        return ("/" + file.replace('\\', '/')).endsWith("/" + className.replace('.', '/') + ".java");
    }
}
