# 0004. Dual-layer specs (natural language + compiled)

**Status:** accepted

## Decision
The business dictates in natural language; Opus compiles it to predicates; both are stored per scenario.

## Why
Business people won't write predicates; machines can't verify prose. The round-trip check (a different model renders predicates back to prose, the human confirms) makes the compilation trustworthy.
