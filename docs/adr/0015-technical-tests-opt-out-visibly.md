# 0015. Technical tests opt out visibly

**Status:** accepted

## Decision
Every test class carries `@Spec`, or opts out with `@TechnicalTest("reason")`. The reason is mandatory and every opt-out is listed in the report.

## Why
Adapter and unit tests have no business spec, but a silent exception would hide real orphans.
