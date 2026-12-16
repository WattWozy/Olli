package com.example.invoicing.application.port.in;

import com.example.invoicing.domain.Payment;

public interface RecordBankPayment {

    void record(Payment payment);
}
