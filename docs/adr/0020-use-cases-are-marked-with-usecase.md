# 0020. Use cases are marked with @UseCase

**Status:** accepted

## Decision
- A use case is a type in the code roots that carries `@UseCase` or `@Spec`. One with `@UseCase` but no `@Spec` is an orphan (REL-03).
- Every class that implements an input port must carry `@UseCase`. An input port is an interface in a package containing `port.in`, the usual hexagonal layout.
- Implementing through an abstract class or another interface counts. Abstract classes themselves are exempt, and so are types inside the `port.in` package, such as commands and results.

## Why
An explicit marker avoids guessing. The input port rule (added on review) catches a forgotten marker now, not in v1.

## Consequences
- A decorator around an input port also needs `@UseCase`, and therefore a spec of its own.
- Lambdas and anonymous classes are not seen, nor is a port that comes from outside the code roots through a wildcard import.
- A use case that has no annotation and no input port stays unnoticed until CODE-05 in v1.
