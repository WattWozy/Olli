package com.example.invoicing.application;

import com.example.invoicing.application.port.in.RunMonthlyBilling;
import com.example.invoicing.application.port.out.InvoiceRepository;
import dev.olli.annotations.Spec;
import dev.olli.annotations.UseCase;
import java.time.LocalDate;

@UseCase
@Spec("INV-012")
public final class MonthlyBillingUseCase implements RunMonthlyBilling {

    private final InvoiceRepository invoices;

    public MonthlyBillingUseCase(InvoiceRepository invoices) {
        this.invoices = invoices;
    }

    @Override
    public void run(LocalDate today) {
        invoices.findAll().forEach(invoice -> invoice.chargeLateFeeIfOverdue(today));
    }
}
