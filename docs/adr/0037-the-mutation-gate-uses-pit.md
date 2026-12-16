# 0037. The mutation gate uses PIT

**Status:** default, awaiting review

## Decision
- `olli mutate` runs the command under `mutation` in `olli.yaml` once per approved spec's test group. `{group}` stands for the test class and `{report}` for the directory PIT writes `mutations.xml` to.
- The score is the share of faults a group notices, counting only faults in code the group runs.
- The minimum is `mutation.minimum-score`, by default 80%. A score below it fails `olli mutate`, and also `olli check` as a TEST-06 error. A group that runs no code that can be mutated fails too.
- Scores are stored in `.olli/mutation.json` under the same rules as coverage (ADR 0032): not committed, not used once a source changes, and not saved if any group could not be measured.

## Why
- PIT is the established mutation tester for the JVM and runs on Java 25. A command keeps Olli independent of the build tool, as with coverage.
- Each group runs alone, so a spec cannot pass because another spec's tests notice the fault.
- Code a group does not run says nothing about its tests. CODE-05 reports it.
- 80% leaves room for faults that change nothing observable, which no test can notice.

## Consequences
- The managed project's build has to configure PIT. The example does so in a Maven profile.
- `check` judges only what was measured. If nobody ever ran `olli mutate`, it says nothing, so CI has to run it.
- Code that a group merely passes through, such as code shared with other specs, counts towards its score.
- An edited source turns a failing score into a warning until it is measured again.
