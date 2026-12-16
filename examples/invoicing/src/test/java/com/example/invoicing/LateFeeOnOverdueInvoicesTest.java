package com.example.invoicing;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.invoicing.application.MonthlyBillingUseCase;
import com.example.invoicing.application.port.in.RunMonthlyBilling;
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

    private static Invoice invoice(InvoiceStatus status, int daysSinceIssue, boolean lateFeeApplied) {
        return new Invoice("2026-001", status, TODAY.minusDays(daysSinceIssue), new BigDecimal("200"), BigDecimal.TEN,
                lateFeeApplied);
    }

    private static Invoice afterBilling(Invoice invoice, LocalDate... runs) {
        RunMonthlyBilling billing = new MonthlyBillingUseCase(() -> List.of(invoice));
        for (LocalDate run : runs) {
            billing.run(run);
        }
        return invoice;
    }

    @Test
    void addsFivePercentOfTheAmountAndRemembersIt() {
        Invoice invoice = afterBilling(invoice(InvoiceStatus.ISSUED, 31, false), TODAY);

        assertThat(invoice.fees()).isEqualByComparingTo("20");
        assertThat(invoice.lateFeeApplied()).isTrue();
    }

    @Test
    void addsNothingOnDayThirty() {
        Invoice invoice = afterBilling(invoice(InvoiceStatus.ISSUED, 30, false), TODAY);

        assertThat(invoice.fees()).isEqualByComparingTo("10");
        assertThat(invoice.lateFeeApplied()).isFalse();
    }

    @Test
    void addsNothingIfALateFeeWasAlreadyCharged() {
        assertThat(afterBilling(invoice(InvoiceStatus.ISSUED, 31, true), TODAY).fees()).isEqualByComparingTo("10");
    }

    @Test
    void chargesOnlyOnceOverSeveralRuns() {
        assertThat(afterBilling(invoice(InvoiceStatus.ISSUED, 31, false), TODAY, TODAY.plusMonths(1)).fees())
                .isEqualByComparingTo("20");
    }

    @ParameterizedTest
    @EnumSource(value = InvoiceStatus.class, names = "ISSUED", mode = Mode.EXCLUDE)
    void addsNothingUnlessIssued(InvoiceStatus status) {
        assertThat(afterBilling(invoice(status, 31, false), TODAY).fees()).isEqualByComparingTo("10");
    }
}
