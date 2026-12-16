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

## v1: Verification (done 2026-12-16)
- Predicate type checking (ADR 0025), needed by SPEC-05
- SPEC-05, SPEC-06, SPEC-07 (contradiction, redundancy, completeness on predicates; ADRs 0026, 0027)
- CODE-04, CODE-05 (coverage-derived mapping, orphan code; ADR 0032)
- CODE-06 (shared code and where it conflicts; ADR 0035)
- TEST-05 (red first; ADR 0036), TEST-06 (mutation gate; ADR 0037)
- REL-01 ("which specs touch X?", ADR 0035; "which use cases lack mutation-gated tests?", ADR 0038)
- UI-01 to UI-05 (read-only web UI on declared links)
- First fixture for SPEC-05: `specs/example/fixtures/contradiction/`

Moved to the backlog: UI-06.

## v2: Local generation
- TEST-03, TEST-04, TEST-07 (blind test generation + review)
- CODE-02, CODE-03 (row-scoped code generation inside ARX)
- REL-02, REL-04 (tests-first propagation, provenance)
- Done: ORC-01, ORC-02 (role to model routing, local models pinned by digest; ADR 0040)
- ORC-03, ORC-04, ORC-05

## v3: Elicitation
- SPEC-08, SPEC-09, SPEC-10 (Opus voice/chat elicitation, open questions, round-trip check)
- GLOS-03, GLOS-04

## Backlog (parked on purpose)
- **Legacy onboarding:** reverse-engineer specs + glossary from an existing codebase to populate the columns.
- **UI-06 (hover links):** deferred until ADR 0034 is decided.
- **Faster coverage:** one JVM for all test groups, and measuring only what changed (ADR 0033).
