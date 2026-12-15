package com.example.invoicing.application;

import com.example.invoicing.domain.Invoice;
import java.util.List;

public interface InvoiceRepository {

    List<Invoice> findAll();
}
