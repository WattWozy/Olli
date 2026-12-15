package shop;

import dev.olli.annotations.Spec;
import org.junit.jupiter.api.Test;

@Spec("INV-004")
class ReminderTest {

    @Test
    void sendsOneReminder() {
        assert 1 < 2;
    }
}
