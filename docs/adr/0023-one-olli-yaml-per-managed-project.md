# 0023. One olli.yaml per managed project

**Status:** default, awaiting review

## Decision
- `olli.yaml` sits in the managed project's root and holds the spec, test and code roots and the model routing. Unknown keys and missing directories are errors.
- Glossaries are files named `glossary.yaml` or `glossary.yml` below the spec roots.
- Directories named `fixtures` below a spec root are skipped.
- A glossary entry without synonyms is a warning; one without a type or domain element is an error.
- Exit codes: 0 passed, 1 check failed or nothing found, 2 Olli could not run.

## Why
A typo in configuration must not turn into a check that silently passes because it looked at nothing.
