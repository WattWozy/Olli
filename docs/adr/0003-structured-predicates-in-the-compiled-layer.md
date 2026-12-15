# 0003. Structured predicates in the compiled layer

**Status:** accepted

## Decision
Compiled Givens/Thens are predicates over glossary terms (e.g. `invoice.status = PAID`), not free text.

## Why
Contradiction = same situation, different outcomes. Detecting it requires knowing when two situations overlap. With free text only an LLM can guess (suggestions). With predicates overlap is a logical fact (proofs), like two SQL `WHERE` clauses matching the same row.
