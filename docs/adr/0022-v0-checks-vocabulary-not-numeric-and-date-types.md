# 0022. v0 checks vocabulary, not numeric and date types

**Status:** default, awaiting review

## Decision
In compiled layers, v0 checks that terms, events, functions and enum values exist, that enums are only compared with their own values, and that functions get the right number of arguments. It does not reject mismatches such as comparing a date with an amount.

## Why
SPEC-04 asks for vocabulary only. Full type checking belongs with the overlap check (SPEC-05), which needs it, so it should be the first step of v1.
