package com.example.invoicing;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.invoicing.application.MonthlyBillingUseCase;
import com.example.invoicing.application.port.in.RunMonthlyBilling;
import com.example.invoicing.application.port.out.InvoiceRepository;
import com.example.invoicing.domain.Invoice;
import com.example.invoicing.domain.InvoiceStatus;
import dev.olli.annotations.Spec;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.EnumSource.Mode;

@Spec("INV-012")
class LateFeeOnOverdueInvoicesTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 12, 15);

    private static Invoice afterBilling(InvoiceStatus status, int daysSinceIssue) {
        Invoice invoice = new Invoice(status, TODAY.minusDays(daysSinceIssue), new BigDecimal("200"), BigDecimal.TEN);
        InvoiceRepository repository = () -> List.of(invoice);
        RunMonthlyBilling billing = new MonthlyBillingUseCase(repository);
        billing.run(TODAY);
        return invoice;
    }

    @Test
    void addsFivePercentOfTheAmount() {
        assertThat(afterBilling(InvoiceStatus.ISSUED, 31).fees()).isEqualByComparingTo("20");
    }

    @Test
    void addsNothingOnDayThirty() {
        assertThat(afterBilling(InvoiceStatus.ISSUED, 30).fees()).isEqualByComparingTo("10");
    }

    @ParameterizedTest
    @EnumSource(value = InvoiceStatus.class, names = "ISSUED", mode = Mode.EXCLUDE)
    void addsNothingUnlessIssued(InvoiceStatus status) {
        assertThat(afterBilling(status, 31).fees()).isEqualByComparingTo("10");
    }
}
