# Roadmap

The AI comes last: the trace graph is what makes the AI safe.

**Cross-cutting:** CORE-* and NFR-* apply to every phase, so they are not listed per phase.

## v0: Deterministic core (no AI)
Spec files, glossary, trace graph, CI invariants.
- SPEC-01, SPEC-02, SPEC-03 (format only), SPEC-04
- GLOS-01, GLOS-02
- TEST-01 (includes the former TEST-02), CODE-01
- REL-01 (declared links only: spec ↔ test group ↔ use case), REL-03

**Done when:** a hand-written spec + test group + use case is parsed, linked in the trace graph, and CI fails on orphan specs/tests/use cases.

## v1: Verification
- Done: predicate type checking (ADR 0025), needed by SPEC-05
- Done: SPEC-05, SPEC-06, SPEC-07 (contradiction, redundancy, completeness on predicates)
- Done: CODE-04, CODE-05 (coverage-derived mapping, orphan code; ADR 0032)
- Done: CODE-06 (shared code and where it conflicts; ADR 0035)
- Done: TEST-05 (red first; ADR 0036)
- Done: TEST-06 (mutation gate; ADR 0037)
- REL-01 (query "which use cases lack mutation-gated tests?"; "which specs touch X?" is done for classes and interfaces)
- Done: UI-01 to UI-05 (read-only web UI on declared links)
- Deferred: UI-06 (hover links), until ADR 0034 is decided
- First fixture for SPEC-05: `specs/example/fixtures/contradiction/`

## v2: Local generation
- TEST-03, TEST-04, TEST-07 (blind test generation + review)
- CODE-02, CODE-03 (row-scoped code generation inside ARX)
- REL-02, REL-04 (tests-first propagation, provenance)
- ORC-01 – ORC-05

## v3: Elicitation
- SPEC-08, SPEC-09, SPEC-10 (Opus voice/chat elicitation, open questions, round-trip check)
- GLOS-03, GLOS-04

## Backlog (parked on purpose)
- **Legacy onboarding:** reverse-engineer specs + glossary from an existing codebase to populate the columns.
