# Dual-layer format (ADR 0013).
# Business layer = normal Gherkin steps. Compiled layer = "# compiled" comment block.

@context:invoicing
Feature: Invoicing

  @id:INV-012 @status:approved @owner:niklas @source:2026-12-15-session
  Scenario: Late fee on overdue invoices
    Given an issued invoice that is still unpaid 30 days after issue
    When the monthly billing runs
    Then a 5% late fee is added
    # compiled
    # Given invoice.status = ISSUED AND days_since(invoice.issued_at) > 30
    # When  billing.monthly_run
    # Then  invoice.fees += invoice.amount * 0.05
