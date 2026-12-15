package com.example.invoicing.application;

import dev.olli.annotations.Spec;
import dev.olli.annotations.UseCase;
import java.time.LocalDate;

@UseCase
@Spec("INV-012")
public final class MonthlyBillingUseCase {

    private final InvoiceRepository invoices;

    public MonthlyBillingUseCase(InvoiceRepository invoices) {
        this.invoices = invoices;
    }

    public void run(LocalDate today) {
        invoices.findAll().forEach(invoice -> invoice.chargeLateFeeIfOverdue(today));
    }
}
