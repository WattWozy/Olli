package com.example.invoicing.application.port.in;

import java.time.LocalDate;

public interface RunMonthlyBilling {

    void run(LocalDate today);
}
