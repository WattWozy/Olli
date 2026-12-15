# 0005. The glossary is the mapping layer

**Status:** accepted

## Decision
Business language maps to **domain terms** via a per-context glossary, not directly to code variables.

## Why
The mapping is defined once per term, not once per spec. Glossary terms are the ubiquitous language (DDD) and name the domain model, so predicate → code is nearly mechanical.
