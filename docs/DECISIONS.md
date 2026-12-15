# Decision log

## D-001: Traceability over agent swarms
**Decision:** Build on a spec | test | code trace graph instead of many autonomous agents exploring a codebase.
**Why:** Agent swarms are overkill for most changes. Traceability is proven in regulated industries (avionics, medical) but was too expensive to maintain by hand. AI makes it cheap. The graph also scopes every task to one row, which makes small local models viable.

## D-002: Given/When/Then as the spec language
**Decision:** Specs use Given/When/Then, treated as "SQL for requirements".

## D-003: Structured predicates in the compiled layer
**Decision:** Compiled Givens/Thens are predicates over glossary terms (e.g. `invoice.status = PAID`), not free text.
**Why:** Contradiction = same situation, different outcomes. Detecting it requires knowing when two situations overlap. With free text only an LLM can guess (suggestions). With predicates overlap is a logical fact (proofs), like two SQL `WHERE` clauses matching the same row.

## D-004: Dual-layer specs (natural language + compiled)
**Decision:** The business dictates in natural language; Opus compiles it to predicates; both are stored per scenario.
**Why:** Business people won't write predicates; machines can't verify prose. The round-trip check (a different model renders predicates back to prose, the human confirms) makes the compilation trustworthy.

## D-005: The glossary is the mapping layer
**Decision:** Business language maps to **domain terms** via a per-context glossary, not directly to code variables.
**Why:** The mapping is defined once per term, not once per spec. Glossary terms are the ubiquitous language (DDD) and name the domain model, so predicate → code is nearly mechanical.

## D-006: Change propagation is tests first
**Decision:** On a spec change, tests are regenerated first and must go red; only then is code regenerated.
**Why:** Keeps Spec > Test > Code precedence. Code only ever reacts to failing tests.

## D-007: Legacy onboarding is parked
**Decision:** Reverse-engineering specs from existing code is a valuable future feature, deliberately out of scope for now. See `ROADMAP.md` backlog.

## D-008: One spec = one scenario
**Decision:** A spec is a single scenario with its own test group. Every spec is implemented by exactly one use case; a use case may implement several specs. TEST-02 is merged into TEST-01, since a test group holds one or more test cases for its scenario.
**Why:** IDs are per scenario, and several scenarios can describe the same use case (INV-012 and INV-013 both run through `MonthlyBillingUseCase`).

## D-009: Architecture checks go through an `ArchitectureGate` port
**Decision:** ARX (architelemetry) is our own tool for analysing and enforcing architecture rules in Java/TypeScript. It is not ArchUnit. It sits behind an `ArchitectureGate` port with an ARX adapter. ArchUnit is a temporary adapter until the ARX integration is ready.
**Why:** The port lets ArchUnit be swapped for ARX without touching the core.

## D-010: v0 trace graph covers declared links only
**Decision:** v0 covers spec ↔ test group ↔ use case. REL-01 queries that need coverage or mutation data move to v1. CORE and NFR requirements are cross-cutting and belong to no single phase.
**Why:** Coverage (CODE-04) and mutation data (TEST-06) do not exist before v1.

## D-011: INV-012 applies to ISSUED invoices only
**Decision:** The main example uses `invoice.status = ISSUED`. The original conflicting pair (INV-012 with `status != PAID`, and INV-013) moves to `specs/example/fixtures/contradiction/` as the v1 fixture for SPEC-05.
**Why:** `!= PAID` also charged late fees on DRAFT and CANCELLED invoices. The conflict is still useful as a test case.

## Open
- Exact file format for dual-layer specs (current proposal in `specs/example/`).
- Predicate language: how expressive (arithmetic, time functions, collections)? Must stay decidable enough for overlap checks.
