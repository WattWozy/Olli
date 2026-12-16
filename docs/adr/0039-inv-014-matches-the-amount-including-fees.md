# 0039. INV-014 matches the amount including fees

**Status:** default, awaiting review

## Decision
INV-014, "Mark invoice paid when the bank payment matches", was requested as "reference and amount match → status PAID". Two details were filled in:

- **Amount** means the invoice amount plus any fees (`invoice.amount + invoice.fees`), and it has to be exact.
- **Only issued invoices** are marked as paid, as in INV-012 (ADR 0011).

## Why
INV-012 adds a late fee. If only the original amount matched, a client who pays the fee would never be marked as paid, and one who ignores it would be.

## Consequences
- A payment that does not match changes nothing. Nothing tells the business about it yet. Partial payments, overpayments and payments for disputed invoices need specs of their own.
- INV-012 and INV-014 share the question whether an invoice is open (`Invoice.isOpen`), so the example exercises CODE-06 and the rules for shared lines (ADR 0037).

## What it found
The spec exposed two faults in the solver (ADR 0026), both fixed:

- Two texts without a known value could never be equal, so `payment.reference = invoice.number` was reported as always false. That was a wrong proof.
- A condition such as `a = b + c`, with nothing else known about the numbers, crashed `olli check`.

The comparison with brute force had covered neither texts nor unbounded numbers. It now covers both.
