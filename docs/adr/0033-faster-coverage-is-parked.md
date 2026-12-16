# 0033. Faster coverage is parked

**Status:** accepted, implementation parked

## Decision
`olli cover` stays at one build run per test group (ADR 0032) for now. When that becomes too slow, two changes are planned:

1. **One JVM for all groups.** Run every test group in a single JVM and reset JaCoCo's counters between groups, storing the lines of each group separately.
2. **Measure only what changed.** Run a group again only if its footprint, or its own test source, touches a changed file. Keep the other footprints.

## Why
With few specs the current cost, about 10 seconds per group, does not hurt. Both changes trade exactness for speed, so they should wait until there is a project that needs them.

## To solve first
- **Static initialisers** run once per JVM, so in a shared one they count only for the first group that loads the class.
- **Resetting the counters** also empties the managed project's own JaCoCo report, which may feed a coverage gate.
- **A change outside every footprint** can still redirect a group to other code, for example a new Spring bean or a changed configuration file. A full run, such as in CI, has to remain the reference.
- The stored coverage needs a hash per file instead of one for all sources.
