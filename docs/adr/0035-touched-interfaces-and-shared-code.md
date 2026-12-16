# 0035. Touched interfaces and shared code

**Status:** interfaces: accepted; shared code: default, awaiting review

## Decision
**Interfaces.** A spec touches an interface if
- a covered line in its footprint calls one of its methods, or
- an implementation of it is covered, including fakes in the tests: classes, anonymous classes, lambdas and method references.

Touching an interface also touches those it extends. This is read from bytecode with the JDK's class file API and stored with the footprint. `olli trace InvoiceRepository` uses it.

**Shared code (CODE-06).** `check` lists lines that the tests of several approved specs run. This is a list, not a finding, because sharing code is normal. If two of those specs also conflict under SPEC-05, or SPEC-05 cannot decide, a warning names the lines both run.

## Why
- Interfaces have no executable lines, so line coverage alone cannot answer the REL-01 example.
- "Assertions conflict" is decided on the compiled Then steps. Comparing Java assertions would be a guess, and SPEC-05 already gives a proof.

## Consequences
- It applies to every interface in the code roots, not only to ports, so it depends on no package layout.
- Calls made by tests do not count, only calls made by code.
- Mocks generated at run time have no class file. The call to the mocked interface is still seen.
- Specs with different When steps are never reported as conflicting, even if they run the same code.
