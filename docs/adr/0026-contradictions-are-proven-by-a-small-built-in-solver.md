# 0026. Contradictions are proven by a small built-in solver

**Status:** default, awaiting review

## Decision
Two specs contradict if they share a context and event, and in some situation both describe, they leave the same term with different values. So `fees += amount * 0.05` and `fees += amount / 20` agree, and a term only one spec mentions is no conflict.

Olli decides this with its own solver in `domain.logic`:
- It reports a contradiction only with a concrete example, such as `invoice.status = DISPUTED`.
- It stays silent only if it has proven there is none.
- If it can do neither, it says so in a warning.

Severity: an error if both specs are approved, a warning if one is a draft. Deprecated specs are ignored.

## Why
SPEC-05 asks for a proof, not a guess. An external solver such as Z3 is more powerful, but brings native binaries for every platform. The predicate language (ADR 0014) is small enough to do without: linear numbers and dates, plus enums, booleans and texts. A test compares the solver with brute force on 4,000 random conditions.

## Consequences
- Functions are opaque. Olli knows that equal arguments give equal results, but not what `days_since` means. It can therefore report a situation that cannot occur in reality, for example one where the older of two dates has fewer days since.
- Conditions with more than 10,000 alternatives are reported as undecided.
- The solver sits behind one class, `Solver`, so replacing it stays cheap.
