# 0011. INV-012 applies to ISSUED invoices only

**Status:** accepted

## Decision
The main example uses `invoice.status = ISSUED`. The original conflicting pair (INV-012 with `status != PAID`, and INV-013) moves to `specs/example/fixtures/contradiction/` as the v1 fixture for SPEC-05.

## Why
`!= PAID` also charged late fees on DRAFT and CANCELLED invoices. The conflict is still useful as a test case.



## Amendment
The business wording became "an issued invoice that is still unpaid 30 days after issue", so both layers say the same thing. Approved by the owner. The fixture keeps the original wording.
