package com.example.invoicing.application;

import com.example.invoicing.application.port.in.RecordBankPayment;
import com.example.invoicing.application.port.out.InvoiceRepository;
import com.example.invoicing.domain.Payment;
import dev.olli.annotations.Spec;
import dev.olli.annotations.UseCase;

@UseCase
@Spec("INV-014")
public final class RecordBankPaymentUseCase implements RecordBankPayment {

    private final InvoiceRepository invoices;

    public RecordBankPaymentUseCase(InvoiceRepository invoices) {
        this.invoices = invoices;
    }

    @Override
    public void record(Payment payment) {
        invoices.findAll().forEach(invoice -> invoice.settleWith(payment));
    }
}
