# 0037. The mutation gate uses PIT

**Status:** accepted. The rule was changed on review on 2026-12-16; before, it was 80% per test group. The collective rule for shared lines was added the same day.

## Decision
**Rule.** For the test group of each approved spec:

| Lines | Required |
|---|---|
| Run only by this spec's tests | every fault is noticed |
| Run by several specs' tests | each group notices at least `mutation.shared-minimum-score` percent of the faults, by default 80, and every fault is noticed by at least one group |

A group that runs no code that can be mutated fails.

**Equivalent mutants.** A fault that changes nothing observable is listed under `mutation.equivalent-mutants` in `olli.yaml`, with `class`, `code` (the source line), `change` (as reported) and `reason`. All four are mandatory. `check` and `mutate` show every fault allowed this way with its reason, and it is left out of all numbers.

**Measuring.** `olli mutate` runs the command under `mutation` once per group. `{group}` stands for the test class and `{report}` for the directory PIT writes `mutations.xml` to. Results are stored in `.olli/mutation.json` under the same rules as coverage (ADR 0032): not committed, not used once a source changes, and not saved if any group could not be measured.

**Gate.** A broken rule fails `olli mutate`, and `olli check` as a TEST-06 error.

## Why
- A percentage hides what matters. Without its day-30 boundary test, the example still scored 80% and passed. Now it fails.
- A fault on a line only one spec covers is noticed by that spec's tests or by nobody. On shared lines, each group proves only its own part, so demanding everything from each would be wrong. Together they have to notice everything, or the fault could go live.
- The source line identifies an equivalent mutant better than a line number. It survives edits elsewhere, and when the line itself changes, the reason has to be thought through again.
- PIT is the established mutation tester for the JVM and runs on Java 25. A command keeps Olli independent of the build tool.

## Consequences
- Which lines are shared is read from PIT's own results: a line counts as run by a group if the group runs a mutated part of it. So the gate does not need a fresh `olli cover`.
- Approving a spec that runs existing code can turn lines from "every fault" into "80%".
- A fault on a shared line that no group notices is reported once, at the code, and every group that runs it fails.
- An entry allows one fault, for all groups, and only if no group notices it: what a test can notice is not equivalent. A line with two equivalent faults of the same kind needs two entries. The report cannot show which of two similar faults on one line is meant.
- An entry that matches no surviving fault gives a warning.
- Olli cannot check whether a reason is true. Entries are decisions for people, not for models (principle 5).
- The managed project's build has to configure PIT. The example does so in a Maven profile.
- `check` judges only what was measured, so CI has to run `olli mutate`.
