package com.example.invoicing.domain;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

/** Fields are named after the glossary terms. */
public final class Invoice {

    private static final int PAYMENT_DAYS = 30;
    private static final BigDecimal LATE_FEE_RATE = new BigDecimal("0.05");

    private final InvoiceStatus status;
    private final LocalDate issuedAt;
    private final BigDecimal amount;
    private BigDecimal fees;

    public Invoice(InvoiceStatus status, LocalDate issuedAt, BigDecimal amount, BigDecimal fees) {
        this.status = status;
        this.issuedAt = issuedAt;
        this.amount = amount;
        this.fees = fees;
    }

    public void chargeLateFeeIfOverdue(LocalDate today) {
        if (status == InvoiceStatus.ISSUED && ChronoUnit.DAYS.between(issuedAt, today) > PAYMENT_DAYS) {
            fees = fees.add(amount.multiply(LATE_FEE_RATE));
        }
    }

    public BigDecimal fees() {
        return fees;
    }
}
