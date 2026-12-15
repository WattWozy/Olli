# 0027. Redundancy is a warning, completeness is a hint

**Status:** default, awaiting review

## Decision
**Redundancy (SPEC-06).** A spec is redundant if another spec for the same event always applies when it does, with at least the same outcome. It is a warning, and reported only when proven. A draft never makes an approved spec redundant. A spec whose Given is always false gets its own warning and is left out of other comparisons.

**Completeness (SPEC-07).** For each event, Olli takes the enum terms its specs mention and lists every combination of values that no spec covers. This uses a new severity, `HINT`, shown apart from errors and warnings.

## Why
A redundant spec is untidy, not wrong. A gap is often intended: for INV-012 it is right that nothing happens to a PAID invoice. Calling gaps warnings would teach people to ignore warnings.

## Consequences
- A combination counts as covered if a spec applies to some situation with those values. That INV-012 says nothing about an ISSUED invoice of 10 days is not reported.
- An intended gap can be closed with a spec that says `unchanged`. There is no way to silence a hint otherwise.
- A message lists at most 10 gaps. Above 1,000 combinations Olli says so and does not check.
