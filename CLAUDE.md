# Three-Column Autopilot

## What this is
A coding autopilot built on **requirements traceability**. Every system it manages is held as three related columns:

| Spec (business) | Test | Code |
|---|---|---|
| Given/When/Then, natural language + compiled predicates | One test group per spec | One use case per spec (a use case may implement several), hexagonal architecture |

A **trace graph** links the columns. The trace graph is the product; AI models are workers operating on it.

Read before working:
- `docs/REQUIREMENTS.md`: what to build (requirement IDs are the source of truth)
- `docs/adr/`: decisions already taken and why, one file each
- `docs/ROADMAP.md`: build order (v0 → v3)
- `specs/example/`: the spec and glossary formats

## Non-negotiable principles
1. **Precedence: Spec > Test > Code.** When columns disagree, fix the lower one unless the higher one changed.
2. **Change flows in one direction:** spec change → tests regenerated (must go red) → code regenerated → green.
   Code never reacts to a spec directly, only to failing tests.
3. **Spec ↔ test group is 1:1.** Test ↔ code mapping is *derived* from coverage, never declared by hand.
4. **The glossary is the mapping layer** between business language and the domain model. Define each term once per bounded context.
5. **AI drafts, humans approve.** No model may set a spec to `approved`.
6. **No AI before v0 works.** v0 is a deterministic tool: spec files, glossary, trace graph, CI invariants.

## Tech stack
- Java 25, Spring Boot, hexagonal architecture (ports & adapters)
- TDD: write the failing test first, every time; JaCoCo coverage gate in the build (ADR 0018)
- AI models are a configurable plugin behind one `ModelProvider` port; local and remote adapters are picked by config and added only when a phase needs them (ADR 0017)
- Architecture enforced with ARX, our own tool, behind the `ArchitectureGate` port; ArchUnit is the temporary adapter (ADR 0009). Rules: domain has no infra deps; adapters hold no business logic
- Everything is files in git; no database is the source of truth

## Working conventions
- Reference requirement IDs (e.g. `SPEC-03`, `REL-02`) in commit messages and code comments where a class implements one.
- Record every decision as an ADR: `docs/adr/NNNN-title.md`, one file per decision.
- Only ask when blocked or when a decision is hard to undo. Otherwise pick the sensible default, record it as an ADR (status `default, awaiting review`) and keep going.
- Keep the scope to the current roadmap phase. Backlog items (e.g. legacy onboarding) are parked on purpose.
