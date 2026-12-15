@context:invoicing @owner:niklas @source:workshop
Feature: Invoicing

  @id:INV-001 @status:approved
  Scenario: Late fee on overdue invoices
    Given an issued invoice that is overdue
    When the monthly billing runs
    Then a late fee of 5 is added
    # compiled
    # Given invoice.status = ISSUED
    # When billing.run
    # Then invoice.fees += 5

  @id:INV-002 @status:approved
  Scenario: Paid invoices are left alone
    Given an invoice that has been paid
    When the monthly billing runs
    Then no fee is added
    # compiled
    # Given invoice.status = PAID
    # When billing.run
    # Then invoice.fees unchanged

  @id:INV-003 @status:draft
  Scenario: Disputed invoices wait
    Given an invoice under dispute
    When the monthly billing runs
    Then no fee is added
    # compiled
    # Given invoice.status = DISPUTED
    # When billing.run
    # Then invoice.fees unchanged

  @id:INV-004 @status:approved
  Scenario: Reminder when the total is <b>due</b>
    Given an issued invoice
    When it falls due
    Then a reminder is sent
    # compiled
    # Given invoice.status = ISSUED
    # When invoice.due
    # Then invoice.reminded = true

  @id:INV-005 @status:draft
  Scenario: Paid invoices get their fees back
    Given an invoice that has been paid
    When the monthly billing runs
    Then all fees are removed
    # compiled
    # Given invoice.status = PAID
    # When billing.run
    # Then invoice.fees = 0
