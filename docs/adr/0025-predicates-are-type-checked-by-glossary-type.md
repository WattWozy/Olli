# 0025. Predicates are type checked by glossary type

**Status:** default, awaiting review

## Decision
Once every word in a compiled layer is known, its types are checked. A mismatch is an error under SPEC-04.

- **Comparisons** need the same type on both sides. `<`, `<=`, `>` and `>=` work on numbers and dates only.
- **Numbers:** integers and decimals mix freely. Money mixes only with money and plain constants, so `invoice.amount > 100` is fine and `invoice.amount > days_since(...)` is not.
- **Dates** cannot be used in arithmetic. Use a glossary function such as `days_since`.
- **Effects** must fit their target. `+=` and `-=` need a numeric target, and an integer cannot take a fraction.
- **Function arguments** must fit the signature.

## Why
The overlap check (SPEC-05) reasons about numbers, dates, booleans and enums separately. With mismatches ruled out first, it never has to guess what a comparison means. Keeping dates out of arithmetic also keeps that check simple.

## Consequences
- Money has no currency. Comparing amounts in different currencies is not detected.
- A constant next to money is assumed to be in the same currency.
