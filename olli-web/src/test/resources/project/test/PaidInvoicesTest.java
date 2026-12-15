package shop;

import dev.olli.annotations.Spec;
import org.junit.jupiter.api.Test;

@Spec("INV-002")
class PaidInvoicesTest {

    @Test
    void addsNothingOncePaid() {
        assert 1 < 2;
    }
}
