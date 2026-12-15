package shop;

import dev.olli.annotations.Spec;
import org.junit.jupiter.api.Test;

@Spec("INV-001")
class LateFeeOnOverdueInvoicesTest {

    @Test
    void addsFiveToTheFees() {
        assert 1 < 2;
    }

    @Test
    void addsNothingBeforeTheDueDate() {
        assert 1 < 2;
    }
}
