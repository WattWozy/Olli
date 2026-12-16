package dev.olli.adapter.cli;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.olli.adapter.cli.CliArguments.Command;
import dev.olli.adapter.cli.CliArguments.Format;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class CliArgumentsTest {

    private static CliArguments parse(String line) {
        return CliArguments.parse(line.isEmpty() ? new String[0] : line.split(" "));
    }

    @Test
    void parsesCheckWithDefaults() {
        assertThat(parse("check")).isEqualTo(new CliArguments(Command.CHECK, "", Path.of("."), Format.CONSOLE));
    }

    @Test
    void parsesCover() {
        assertThat(parse("cover --project a")).isEqualTo(new CliArguments(Command.COVER, "", Path.of("a"), Format.CONSOLE));
    }

    @Test
    void parsesRed() {
        assertThat(parse("red INV-012")).isEqualTo(new CliArguments(Command.RED, "INV-012", Path.of("."), Format.CONSOLE));
    }

    @Test
    void parsesOptionsInAnyOrder() {
        assertThat(parse("--format json trace --project a/b INV-012"))
                .isEqualTo(new CliArguments(Command.TRACE, "INV-012", Path.of("a/b"), Format.JSON));
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "bake", "check extra", "cover extra", "ungated extra", "models extra", "red", "red a b", "trace", "trace a b", "check --format xml", "check --project",
            "check --colour red"})
    void rejectsAnythingElse(String line) {
        assertThatThrownBy(() -> parse(line)).isInstanceOf(UsageException.class);
    }
}
