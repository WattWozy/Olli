# 0001. Traceability over agent swarms

**Status:** accepted

## Decision
Build on a spec | test | code trace graph instead of many autonomous agents exploring a codebase.

## Why
Agent swarms are overkill for most changes. Traceability is proven in regulated industries (avionics, medical) but was too expensive to maintain by hand. AI makes it cheap. The graph also scopes every task to one row, which makes small local models viable.
