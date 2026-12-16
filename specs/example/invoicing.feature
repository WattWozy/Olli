# Dual-layer format (ADR 0013).
# Business layer = normal Gherkin steps. Compiled layer = "# compiled" comment block.

@context:invoicing
Feature: Invoicing

  @id:INV-012 @status:approved @owner:niklas @source:2026-12-15-session
  Scenario: Late fee on overdue invoices
    Given an issued invoice that is still unpaid 30 days after issue and has not been charged a late fee yet
    When the monthly billing runs
    Then a 5% late fee is added
    # compiled
    # Given invoice.status = ISSUED AND days_since(invoice.issued_at) > 30
    #       AND invoice.late_fee_applied = false
    # When  billing.monthly_run
    # Then  invoice.fees += invoice.amount * 0.05 AND invoice.late_fee_applied = true

  @id:INV-014 @status:approved @owner:niklas @source:2026-12-16-session
  Scenario: Mark invoice paid when the bank payment matches
    Given an issued invoice
    And a payment with the invoice number as reference, for the invoice amount plus any fees
    When the bank reports the payment
    Then the invoice is marked as paid
    # compiled
    # Given invoice.status = ISSUED AND payment.reference = invoice.number
    #       AND payment.amount = invoice.amount + invoice.fees
    # When  bank.payment_received
    # Then  invoice.status = PAID
