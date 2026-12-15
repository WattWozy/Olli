package dev.olli.web;

import static org.assertj.core.api.Assertions.assertThat;

import dev.olli.application.port.in.Column;
import dev.olli.application.port.in.Selection;
import java.util.List;
import org.junit.jupiter.api.Test;

class ViewStateTest {

    private static ViewState state(String... select) {
        return ViewState.parse(List.of(select), "", "", "");
    }

    @Test
    void readsThePathInOrder() {
        assertThat(state("code:a.B", "spec:INV-1").path())
                .containsExactly(new Selection(Column.CODE, "a.B"), new Selection(Column.SPEC, "INV-1"));
    }

    @Test
    void ignoresWhatItCannotRead() {
        assertThat(state("nonsense", "planet:x", "spec:", "spec:INV-1", "spec:INV-2").path())
                .containsExactly(new Selection(Column.SPEC, "INV-1"));
    }

    @Test
    void selectingInANewColumnExtendsThePath() {
        assertThat(state("spec:INV-1").select(Column.TEST, "T").url()).isEqualTo("/?select=spec:INV-1&select=test:T");
    }

    @Test
    void selectingAnotherItemDropsEverythingAfterIt() {
        assertThat(state("code:C", "spec:INV-1", "test:T").select(Column.SPEC, "INV-2").url())
                .isEqualTo("/?select=code:C&select=spec:INV-2");
    }

    @Test
    void selectingTheSameItemAgainDeselectsIt() {
        assertThat(state("code:C", "spec:INV-1").select(Column.SPEC, "INV-1").url()).isEqualTo("/?select=code:C");
        assertThat(state("spec:INV-1").select(Column.SPEC, "INV-1").url()).isEqualTo("/");
    }

    @Test
    void urlKeepsSearchesAndEscapesThem() {
        ViewState state = ViewState.parse(List.of("spec:INV-1"), "a&b +c", " ", "x");

        assertThat(state.url()).isEqualTo("/?select=spec:INV-1&specs=a%26b%20%2Bc&code=x");
        assertThat(state.cleared().url()).isEqualTo("/?specs=a%26b%20%2Bc&code=x");
    }

    @Test
    void narrowScreensSlideToTheLastSelection() {
        assertThat(state().slide()).isZero();
        assertThat(state("code:C", "spec:INV-1").slide()).isZero();
        assertThat(state("spec:INV-1", "test:T").slide()).isEqualTo(1);
        assertThat(state("code:C").slide()).isEqualTo(1);
    }
}
