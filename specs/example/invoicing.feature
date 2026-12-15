# Proposed dual-layer format (see docs/DECISIONS.md, "Open").
# Business layer = normal Gherkin steps. Compiled layer = "# compiled" comment block.

@context:invoicing
Feature: Invoicing

  @id:INV-012 @status:approved @owner:niklas @source:2026-12-15-session
  Scenario: Late fee on overdue invoices
    Given an invoice that hasn't been paid 30 days after issue
    When the monthly billing runs
    Then a 5% late fee is added
    # compiled
    # Given invoice.status != PAID AND days_since(invoice.issued_at) > 30
    # When  billing.monthly_run
    # Then  invoice.fees += invoice.amount * 0.05

  @id:INV-013 @status:draft @owner:niklas @source:2026-12-15-session
  Scenario: No late fee for invoices under dispute
    Given an unpaid invoice older than 30 days that the client has disputed
    When the monthly billing runs
    Then no late fee is added
    # compiled
    # Given invoice.status = DISPUTED AND days_since(invoice.issued_at) > 30
    # When  billing.monthly_run
    # Then  invoice.fees unchanged
    #
    # NOTE: overlaps INV-012 (DISPUTED satisfies status != PAID) with incompatible Then.
    # SPEC-05 must flag this pair as a contradiction. Good first test case for v1.
