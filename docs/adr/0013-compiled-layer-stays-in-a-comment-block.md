# 0013. Compiled layer stays in a comment block

**Status:** accepted

## Decision
The compiled layer is a `# compiled` comment block under the scenario's steps, with `Given`, `When` and `Then` lines. A missing or malformed block is an error.

## Why
The file stays valid Gherkin and reads well. Because the comments carry meaning, they must never fail silently.
