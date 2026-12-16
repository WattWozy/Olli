package dev.olli.domain.coverage;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

class CodeLinesTest {

    private static final CodeLines EXECUTABLE = new CodeLines(Map.of("A.java", Set.of(3, 4, 8, 12, 13), "B.java", Set.of(1)));

    @Test
    void leavesOutFilesWithoutLines() {
        assertThat(new CodeLines(Map.of("A.java", Set.of())).files()).isEmpty();
    }

    @Test
    void addsAndRemovesLinesPerFile() {
        CodeLines run = new CodeLines(Map.of("A.java", Set.of(3))).plus(new CodeLines(Map.of("A.java", Set.of(8), "B.java", Set.of(1))));

        assertThat(run).isEqualTo(new CodeLines(Map.of("A.java", Set.of(3, 8), "B.java", Set.of(1))));
        assertThat(EXECUTABLE.minus(run)).isEqualTo(new CodeLines(Map.of("A.java", Set.of(4, 12, 13))));
    }

    /** Lines 5 to 7 cannot run, so they do not interrupt a range. */
    @Test
    void joinsLinesWithNothingElseExecutableInBetween() {
        assertThat(new CodeLines(Map.of("A.java", Set.of(4, 8, 13))).ranges("A.java", EXECUTABLE))
                .isEqualTo(List.of("4-8", "13"));
    }

    @Test
    void findsTheFileOfAClassByItsSimpleOrQualifiedName() {
        CodeLines lines = new CodeLines(Map.of("src\\main\\shop\\Order.java", Set.of(1)));

        assertThat(lines.touches("Order")).isTrue();
        assertThat(lines.touches("shop.Order")).isTrue();
        assertThat(lines.touches("der")).isFalse();
        assertThat(lines.touches("other.Order")).isFalse();
    }
}
