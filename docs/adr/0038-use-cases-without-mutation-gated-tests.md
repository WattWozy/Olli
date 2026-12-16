# 0038. Use cases without mutation-gated tests

**Status:** default, awaiting review

## Decision
`olli ungated` answers the REL-01 question "which use cases lack mutation-gated tests?". A use case is gated if it has at least one approved spec, and the test groups of all its approved specs pass the gate (ADR 0037). For every other use case, it prints why, per spec: no test group, no current mutation score, or its tests fail the gate.

It is a query, so it exits with 0 whatever it finds. Gating is the job of `check`.

## Why
A use case with one gated and one ungated spec still has behaviour that no one has checked.

## Consequences
After any source change every use case is listed until `olli mutate` runs again, because old scores are not used.
