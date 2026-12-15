# 0018. JaCoCo coverage gate

**Status:** accepted

## Decision
The build fails below 90% line coverage or 80% branch coverage per module.

## Why
A gate was requested without numbers. These are strict enough to expose untested logic without rewarding tests of trivial code.
