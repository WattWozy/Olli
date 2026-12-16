package com.example.invoicing.domain;

import java.math.BigDecimal;

/** A payment as the bank reports it. */
public record Payment(String reference, BigDecimal amount) {
}
