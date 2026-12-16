# 0034. Which test proves which step

**Status:** open, UI-06 deferred until decided

## Question
UI-06 highlights the assertion and the code behind a Then step. Coverage (CODE-04) gives the code a test group runs, but not which test belongs to which step.

## Proposal
Test methods declare the step they prove:

```java
@Proves(value = "INV-012", step = "then")
@Test
void addsFivePercentOfTheAmountAndRemembersIt() { ... }
```

## For it
- It is explicit, can be read from source like the other annotations (ADR 0019), and lets `check` report steps no test proves.

## To decide
- A spec can have several Then steps, so `step = "then"` alone is ambiguous. An index breaks when steps are reordered; quoting the step text breaks when it is reworded.
- The spec ID repeats the `@Spec` on the class. It could be left out, or checked to be the same.
- It points to a test method, not to a single assertion in it.
- Highlighting only the code of that method needs coverage per method, not per group.
- Principle 3 allows no hand-declared test ↔ code mapping. This declares test ↔ spec step, which is a different link.

## Until then
`StepLinks` (ADR 0031) keeps returning nothing.
