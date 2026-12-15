# 0019. Declared links are read from Java source

**Status:** default, awaiting review

## Decision
Olli parses Java source with JavaParser to find `@Spec`, `@UseCase` and `@TechnicalTest`. It does not compile the project or read bytecode.

## Why
The check is fast, works on code that does not compile yet, and gives exact line numbers.

## Consequences
- Annotation values must be string literals. Anything else is an error.
- JUnit tests are recognised by the standard annotation names. Custom composed annotations and test methods inherited from a base class are not seen.
- Disabled tests do not count as test cases.
