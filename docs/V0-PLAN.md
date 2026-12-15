# v0 plan: deterministic core

**Status:** done (2026-12-15).

**Goal:** `olli check` reads specs, glossary, tests and use cases, builds the trace graph, and exits non-zero when an invariant is broken. No AI, no coverage, no contradiction check.

## Shape
Maven, Java 25. Three modules:

| Module | Contents |
|---|---|
| `olli-annotations` | `@Spec`, `@UseCase`, `@TechnicalTest`. No dependencies, because managed projects import it. |
| `olli-core` | The tool: `domain`, `application` (use cases and ports), `adapter`. Spring Boot as a command-line app, no web server. |
| `examples/invoicing` | Small managed project implementing INV-012. Serves as the acceptance test. |

**Flow:** files → parsers (adapters) → specs, glossary, declared links → trace graph → invariants → report and exit code.

**Ports:** `SpecSource` (Gherkin files), `GlossarySource` (YAML), `DeclaredLinkSource` (Java source scan), `ReportSink` (console, JSON). `ModelProvider` is defined and wired to configuration, with no adapters (ADR 0017).

**Config:** `olli.yaml` in the managed project lists its spec, test and code roots. Directories named `fixtures` are skipped unless given as a root, since the contradiction fixture repeats the ID INV-012.

**Graph storage:** rebuilt on every run and exportable as JSON, never committed. The files in git stay the source of truth (NFR-03).

## Checks

| Check | Requirement |
|---|---|
| Missing or duplicate spec ID | SPEC-01 |
| Missing owner, context or source; invalid status | SPEC-02 |
| Business or compiled layer missing or unparseable | SPEC-03 |
| `undefined term: client.vip`, including unknown events, functions and enum values | SPEC-04 |
| Glossary entry incomplete, or a term defined twice in a context | GLOS-01, GLOS-02 |
| Approved spec without a test group, or with more than one; group with no test cases | TEST-01, REL-03 |
| `orphan test`: no spec ID and no `@TechnicalTest("reason")`, or an ID that does not exist | TEST-01, REL-03 |
| Approved spec with no use case, or more than one | CODE-01 |
| Use case with no spec, or an ID that does not exist | REL-03 |

Draft specs need no tests or use case. Tests or code linked to a draft or deprecated spec give a warning, not a failure.

## Steps
Each step starts with failing tests and ends with a green build and a commit.

1. **Skeleton.** Maven modules, annotations, and an ArchUnit test enforcing Olli's own layer rules, and the JaCoCo gate (ADR 0018).
2. **Glossary.** Model, YAML parser, validation (GLOS-01, GLOS-02).
3. **Specs.** Gherkin parser, metadata, both layers (SPEC-01, SPEC-02, SPEC-03).
4. **Predicates.** Grammar, syntax tree, glossary check (SPEC-04).
5. **Declared links.** Scan Java source for test groups and use cases (TEST-01, CODE-01).
6. **Trace graph and invariants** (REL-03).
7. **Command line.** `olli check`, plus `olli trace <spec ID or class>` for declared-link queries (REL-01).
8. **Acceptance.** `examples/invoicing` passes. Broken copies, one per orphan type (spec, test, use case), fail with the expected message.

**Done when** step 8 passes under `mvn verify`.

## Not in v0
- The `ArchitectureGate` port and its adapters arrive with CODE-02 in v2. Until then ArchUnit only guards Olli's own build.
- v0 cannot tell who approved a spec. It trusts the status tag; the approval gate is SPEC-08 in v3.
- The contradiction fixture is parsed in v0, but the conflict is not flagged until SPEC-05 in v1.
