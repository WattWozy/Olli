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

## Open
- Exact file format for dual-layer specs (current proposal in `specs/example/`).
- Predicate language: how expressive (arithmetic, time functions, collections)? Must stay decidable enough for overlap checks.
