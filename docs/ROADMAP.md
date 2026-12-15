# Roadmap

The AI comes last: the trace graph is what makes the AI safe.

## v0: Deterministic core (no AI)
Spec files, glossary, trace graph, CI invariants.
- SPEC-01, SPEC-02, SPEC-03 (format only), SPEC-04
- GLOS-01, GLOS-02
- TEST-01, CODE-01
- REL-01, REL-03

**Done when:** a hand-written spec + test group + use case is parsed, linked in the trace graph, and CI fails on orphan specs/tests/use cases.

## v1: Verification
- SPEC-05, SPEC-06, SPEC-07 (contradiction, redundancy, completeness on predicates)
- CODE-04, CODE-05, CODE-06 (coverage-derived mapping, orphan/overlap reports)
- TEST-05, TEST-06 (red-first, mutation gate)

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
