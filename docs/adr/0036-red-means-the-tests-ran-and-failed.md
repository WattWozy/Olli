# 0036. Red means the tests ran and failed

**Status:** default, awaiting review

## Decision
`olli red <spec ID>` runs the spec's test group once, with the same command as `olli cover`, and exits with 0 only if the group is red:

| Result | Meaning |
|---|---|
| The test class ran and the command failed | red, accepted |
| The command succeeded | rejected: the group asks for nothing new |
| The test class never ran | rejected: a broken build is not a failing test |

Whether the class ran is read from the JaCoCo data. The graph may have errors, because a spec whose use case is still missing is the normal case here.

## Why
TEST-05 wants proof that the tests ask for something the code does not do yet. A compile error or a wrong test name also fails the build, but proves nothing.

## Consequences
- New types and ports must exist, at least as stubs, before a group can be red.
- The group as a whole must fail, not every test case. Cases such as "adds nothing on day thirty" pass legitimately against missing code.
- Olli cannot tell whether a test fails for the right reason, so it prints the end of the output.
- Nothing is stored. In v2 the orchestration calls this check itself before it generates code (REL-02).
