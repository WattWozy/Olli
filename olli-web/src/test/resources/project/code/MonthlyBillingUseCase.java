package shop;

import dev.olli.annotations.Spec;
import dev.olli.annotations.UseCase;

@UseCase
@Spec({"INV-001", "INV-002", "INV-003"})
public final class MonthlyBillingUseCase {

    public void chargeFees() {
        System.out.println("chargeFees");
    }
}
