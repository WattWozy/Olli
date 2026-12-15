# 0020. Use cases are marked with @UseCase

**Status:** default, awaiting review

## Decision
A use case is a top-level type in the code roots that carries `@UseCase` or `@Spec`. One with `@UseCase` but no `@Spec` is an orphan (REL-03).

## Why
An explicit marker avoids guessing from class or package names.

## Consequences
A use case with neither annotation goes unnoticed until the orphan code report in v1 (CODE-05). That it sits in the application layer is for the `ArchitectureGate` to check, not v0.
