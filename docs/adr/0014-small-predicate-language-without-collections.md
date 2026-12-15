# 0014. Small predicate language without collections

**Status:** accepted

## Decision
- Conditions: `=`, `!=`, `<`, `<=`, `>`, `>=`, combined with `AND`, `OR`, `NOT` and parentheses.
- Arithmetic: `+`, `-`, `*`, `/`, where at most one factor of a product is not a constant and divisors are constants.
- Glossary functions, e.g. `days_since(invoice.issued_at)`.
- Effects: `=`, `+=`, `-=`, `unchanged`; several effects are joined with `AND`.
- No collections or quantifiers.

## Why
It covers the examples, and linear arithmetic keeps the v1 overlap check (SPEC-05) decidable.
