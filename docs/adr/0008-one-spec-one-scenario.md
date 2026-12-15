# 0008. One spec = one scenario

**Status:** accepted

## Decision
A spec is a single scenario with its own test group. Every spec is implemented by exactly one use case; a use case may implement several specs. TEST-02 is merged into TEST-01, since a test group holds one or more test cases for its scenario.

## Why
IDs are per scenario, and several scenarios can describe the same use case (INV-012 and INV-013 both run through `MonthlyBillingUseCase`).
