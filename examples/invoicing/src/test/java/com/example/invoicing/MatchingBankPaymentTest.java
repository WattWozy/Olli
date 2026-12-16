package com.example.invoicing;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.invoicing.application.RecordBankPaymentUseCase;
import com.example.invoicing.domain.Invoice;
import com.example.invoicing.domain.InvoiceStatus;
import com.example.invoicing.domain.Payment;
import dev.olli.annotations.Spec;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.EnumSource.Mode;
import org.junit.jupiter.params.provider.ValueSource;

@Spec("INV-014")
class MatchingBankPaymentTest {

    /** 200 plus 10 in fees. */
    private static Invoice invoice(String number, InvoiceStatus status) {
        return new Invoice(number, status, LocalDate.of(2026, 12, 1), new BigDecimal("200"), BigDecimal.TEN, true);
    }

    private static void pay(String reference, String amount, Invoice... invoices) {
        new RecordBankPaymentUseCase(() -> List.of(invoices)).record(new Payment(reference, new BigDecimal(amount)));
    }

    @Test
    void marksOnlyTheInvoiceWithTheReferenceAsPaid() {
        Invoice paid = invoice("2026-001", InvoiceStatus.ISSUED);
        Invoice other = invoice("2026-002", InvoiceStatus.ISSUED);

        pay("2026-001", "210.00", paid, other);

        assertThat(paid.status()).isEqualTo(InvoiceStatus.PAID);
        assertThat(other.status()).isEqualTo(InvoiceStatus.ISSUED);
    }

    @ParameterizedTest
    @ValueSource(strings = {"200", "209.99", "210.01"})
    void leavesTheInvoiceOpenIfTheAmountDiffers(String amount) {
        Invoice invoice = invoice("2026-001", InvoiceStatus.ISSUED);

        pay("2026-001", amount, invoice);

        assertThat(invoice.status()).isEqualTo(InvoiceStatus.ISSUED);
    }

    @ParameterizedTest
    @EnumSource(value = InvoiceStatus.class, names = "ISSUED", mode = Mode.EXCLUDE)
    void changesNothingUnlessIssued(InvoiceStatus status) {
        Invoice invoice = invoice("2026-001", status);

        pay("2026-001", "210", invoice);

        assertThat(invoice.status()).isEqualTo(status);
    }
}
