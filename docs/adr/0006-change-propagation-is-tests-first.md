# 0006. Change propagation is tests first

**Status:** accepted

## Decision
On a spec change, tests are regenerated first and must go red; only then is code regenerated.

## Why
Keeps Spec > Test > Code precedence. Code only ever reacts to failing tests.
