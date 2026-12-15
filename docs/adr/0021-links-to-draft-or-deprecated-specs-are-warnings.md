# 0021. Links to draft or deprecated specs are warnings

**Status:** default, awaiting review

## Decision
Only approved specs must have a test group and a use case. Tests or code linked to a draft or deprecated spec give a warning, not an error.

## Why
A spec being reworked goes back to draft while its tests and code still exist. That should be visible without blocking the build.
