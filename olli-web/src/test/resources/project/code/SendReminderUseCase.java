package shop;

import dev.olli.annotations.Spec;
import dev.olli.annotations.UseCase;

@UseCase
@Spec({"INV-004"})
public final class SendReminderUseCase {

    public void remindCustomer() {
        System.out.println("remindCustomer");
    }
}
