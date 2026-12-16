# 0032. Footprints come from one run per test group

**Status:** default, awaiting review

## Decision
- `olli cover` runs each approved spec's test group by itself, using the command under `coverage` in `olli.yaml`. `{group}` stands for the test class and `{exec}` for the file JaCoCo writes to. Olli reads the result with the JaCoCo library.
- The result is stored in `.olli/coverage.json`, which is not committed. `check` and `trace` use it if it exists and never run tests themselves.
- The file holds a hash of all sources in the test and code roots. After any change to them, or when an approved spec has not been measured, the coverage is not used and `check` gives a warning.
- If a test group fails, nothing is saved.
- Orphan code (CODE-05) is a hint. A use case that its spec's tests never run is a warning.

## Why
- In a shared JVM, static initialisers run once and would count only for the first group. TEST-05 (red first) also has to run single groups.
- A command works with any build tool and needs no Olli code in the managed project.
- Coverage is derived and can be rebuilt, so it is not a source of truth (NFR-03). Outdated line numbers or partial coverage would report false orphans.

## Consequences
- Each group costs one start of the build tool, about 10 seconds for the example. Measuring only changed groups can be added later.
- Any edit to the sources makes all coverage outdated, even if it does not affect a group.
- The managed project's build has to run JaCoCo.
- `trace` finds specs by the files their tests run. Interfaces have no executable lines, so the REL-01 question "which specs touch `InvoiceRepository`?" is not answered by coverage yet.
