# 0012. One ADR per decision, sensible defaults without asking

**Status:** accepted

## Decision
Decisions live in `docs/adr/NNNN-title.md`, one file each, replacing `DECISIONS.md` (D-001 is now ADR 0001, and so on). Work only stops for a question when it is blocked or the decision is hard to undo. Otherwise a sensible default is chosen, recorded here and work continues.

Status is `accepted` when the owner decided, or `default, awaiting review` when the implementer chose.

## Why
Progress should not wait on choices that are cheap to change later.
