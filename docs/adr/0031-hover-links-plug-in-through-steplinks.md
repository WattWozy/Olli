# 0031. Hover links plug in through StepLinks

**Status:** default, awaiting review

## Decision
Linking a Then step to its assertion and covered code lines (UI-06) waits for the coverage mapping (CODE-04). The places it plugs into exist now:

1. **Data:** the outbound port `StepLinks` returns `LineLink(column, id, line)` for a spec and a Then step. v0 wires an implementation that returns nothing.
2. **Page:** each Then step has `data-step` and `data-links`, such as `test:17 code:42`. Each source line has an ID, such as `code-line-42`.
3. **Behaviour:** to be added in `olli.js`: on hover or focus, highlight the lines named in `data-links`.

## Why
v1 then needs one new adapter and a few lines of script, with no change to the port the UI uses or to the templates.

## Consequences
Coverage gives the code lines a test group runs. Which assertion belongs to which Then step is not in coverage data, so v1 has to decide how to find it.
