# Requirements: Three-Column Autopilot

Each requirement has a stable ID. Key behaviours are written in Given/When/Then, in the tool's own format.

## 0. Core
- **CORE-01** The system holds three columns, **Spec | Test | Code**, plus a **trace graph** linking them. The trace graph is the product; AI layers are workers on it.
- **CORE-02** Precedence is **Spec > Test > Code**. When columns disagree, the lower column is fixed, unless the higher one changed.

## 1. Spec column
- **SPEC-01** Specs are plain-text Given/When/Then files, versioned in git; each scenario has a stable ID (e.g. `INV-012`). **One spec = one scenario** (ADR 0008).
- **SPEC-02** Each spec carries metadata: owner, status (`draft | approved | deprecated`), bounded context, source (conversation/meeting reference).
- **SPEC-03** **Dual layer.** Each scenario stores:
  - the **business layer**: natural language, read and signed off by humans;
  - the **compiled layer**: predicates over glossary terms, checked by machines.
  The business side never reads predicates; the machine never reasons over prose.
- **SPEC-04** **Glossary-typed vocabulary.** Every term in a compiled layer must exist in the glossary of its bounded context.
  ```gherkin
  Scenario: Unknown term rejected
    Given a compiled spec using the term "client.vip"
    And "client.vip" is not in the glossary
    When the spec is validated
    Then validation fails with "undefined term: client.vip"
  ```
- **SPEC-05** **Contradiction check.** Two scenarios whose compiled Givens can be true at the same time (overlap), with the same When and incompatible Thens, are flagged. Overlap is decided logically on predicates (a proof, not a guess). Any LLM-based check is labelled `soft`.
- **SPEC-06** **Redundancy check.** A scenario implied by another is flagged.
- **SPEC-07** **Completeness hints.** For enumerated glossary types (status, tax type, region...), combinations not covered by any scenario are reported, decision-table style.
- **SPEC-08** **Approval gate.** Only `approved` specs flow downstream. A human approves the business layer together with its round-trip rendering (SPEC-10), never raw predicates. AI can never approve.
- **SPEC-09** **Elicitation.** A voice/chat session with a strong model (Opus) outputs draft scenarios (both layers) **and** a list of open questions. Ambiguity is surfaced, never silently resolved.
  ```gherkin
  Scenario: Unknown business term triggers a question
    Given the business says "VIP clients get free shipping"
    And no glossary term maps to "VIP client"
    When the spec is compiled
    Then no predicate is guessed
    And the open question "What makes a client VIP?" is raised
    And the answer becomes a new glossary entry
  ```
- **SPEC-10** **Round-trip check.** A *different* model renders the compiled layer back into natural language. The human confirms it matches intent. Drift between the original and the round-trip blocks approval.

## 2. Glossary
- **GLOS-01** One glossary per bounded context, stored as a file in git.
- **GLOS-02** Each entry maps: business synonyms → canonical term → type (enum, date, money, ...) → domain model element (e.g. `Invoice.status`).
- **GLOS-03** Glossary terms *are* the domain model vocabulary. Domain classes and fields are named after them, making predicate → code nearly mechanical.
- **GLOS-04** Glossary changes go through the same approval gate as specs, and trigger impact analysis on every spec using the changed term.

## 3. Test column
- **TEST-01** Each approved spec has **exactly one test group**, tagged with the spec ID. Test classes without a business spec opt out with `@TechnicalTest("reason")` and are listed in the report (ADR 0015). A test group holds one or more test cases for its scenario.
  ```gherkin
  Scenario: Orphan test
    Given a test group with no spec ID
    When CI runs
    Then the build fails with "orphan test"
  ```
- **TEST-02** *Retired: merged into TEST-01 (ADR 0008). ID not reused.*
- **TEST-03** **Blind generation.** The test generator sees the spec, the glossary and port interfaces only, never the implementation.
- **TEST-04** Tests target **use-case ports** (application layer), not adapters or internals.
- **TEST-05** **Red first.** A new or regenerated test group must fail against the current code before any code generation starts. A test that passes against nothing is rejected.
- **TEST-06** **Mutation gate.** Before acceptance, a test group must notice every fault on lines that only its own spec's tests run, and a configurable share (default 80%) on lines that several specs' tests run. Every fault on such a shared line must be noticed by at least one spec's tests. Equivalent mutants are allowed only through an explicit list, each with a reason, and are shown in the report.
- **TEST-07** A reviewer model (Sonnet) checks spec ↔ test fidelity. Its verdict is advisory and logged; it never blocks on its own.

## 4. Code column
- **CODE-01** Every spec is implemented by exactly one use case; a use case may implement several specs. Use cases live in the application layer and are linked by annotation (e.g. `@Spec("INV-012")`).
- **CODE-02** **ARX rules are hard gates.** Violation → candidate rejected, regardless of test results. Checked through the `ArchitectureGate` port (ADR 0009).
- **CODE-03** **Row-scoped generation.** Code generator context = one row: spec, test group, ports, glossary, ARX rules.
- **CODE-04** **Derived mapping.** Each test group runs with coverage; executed lines form that spec's code footprint, stored in the trace graph.
- **CODE-05** **Orphan code report.** Code exercised by no spec's tests is listed (dead or undocumented behaviour).
- **CODE-06** **Overlap report.** Code exercised by several specs is listed; if their assertions conflict, it is flagged as a likely contradiction.

## 5. Trace graph
- **REL-01** The trace graph is queryable, e.g. "which specs touch `InvoiceRepository`?", "which use cases lack mutation-gated tests?" Declared links (spec ↔ test group ↔ use case) come in v0; queries needing coverage or mutation data come in v1 (ADR 0010).
- **REL-02** **Change propagation: tests first, then code.**
  ```gherkin
  Scenario: Spec change propagates
    Given approved spec INV-012 is edited
    When the change is approved
    Then INV-012's test group is regenerated first
    And the new tests must fail against the current code (red)
    And only then is code regenerated, scoped to the old footprint plus whatever the new tests touch
    And the row is done when tests are green, ARX is clean and the mutation gate passes
  ```
- **REL-03** **CI invariants:** no approved spec without a test group; no test without a spec; no use case without a spec; no class implementing an input port without `@UseCase` (ADR 0020).
- **REL-04** **Provenance.** Every generated artifact records model, model version, input hash, timestamp. Generation is reproducible.

## 6. Orchestration
- **ORC-01** Role → model routing is configuration (spec = Opus, round-trip/test review = Sonnet, test/code generation = local). Any role is swappable.
- **ORC-02** Local models are pinned by version; upgrades are explicit.
- **ORC-03** **Speculative generation.** K candidates per row in parallel; the winner passes all gates (tests, ARX, mutation), with smallest diff as tiebreaker.
- **ORC-04** **Bounded escalation.** After N failures, escalate to a stronger model; after M, to a human with a summary of what failed.
- **ORC-05** Humans have exactly two checkpoints: **spec approval** and **escalations**.

## 7. Non-functional
- **NFR-01** Test and code generation run fully locally on one dev machine.
- **NFR-02** First target stack: Java + Spring Boot, hexagonal architecture.
- **NFR-03** Everything is files in git; no proprietary database is the source of truth.
- **NFR-04** Non-functional specs (latency, security...) are a separate spec type, mapped to adapter tests and ARX rules, not to use cases.

## 8. Web UI
- **UI-01** A read-only view of the trace graph, started with `olli serve`. Three columns: Spec → Tests → Code, each with a search box, a result list and the detail of the selected item.
- **UI-02** Any column can be the starting point. Selecting an item filters the other columns to linked items, in both directions. The selection is part of the URL.
- **UI-03** Specs are found by business text, title and glossary synonyms; tests by group and case name; code by class and method name.
- **UI-04** Titles for people come first, IDs second. Badges show health: ● ok, ▲ problem, ○ draft or deprecated.
- **UI-05** A status drawer shows what `olli check` reports: contradictions, orphans and other results.
- **UI-06** (deferred, see ADR 0034) Hovering a Then step highlights the matching assertion and the covered code lines.
