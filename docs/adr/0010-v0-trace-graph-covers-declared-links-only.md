# 0010. v0 trace graph covers declared links only

**Status:** accepted

## Decision
v0 covers spec ↔ test group ↔ use case. REL-01 queries that need coverage or mutation data move to v1. CORE and NFR requirements are cross-cutting and belong to no single phase.

## Why
Coverage (CODE-04) and mutation data (TEST-06) do not exist before v1.
