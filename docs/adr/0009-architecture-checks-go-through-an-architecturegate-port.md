# 0009. Architecture checks go through an `ArchitectureGate` port

**Status:** accepted

## Decision
ARX (architelemetry) is our own tool for analysing and enforcing architecture rules in Java/TypeScript. It is not ArchUnit. It sits behind an `ArchitectureGate` port with an ARX adapter. ArchUnit is a temporary adapter until the ARX integration is ready.

## Why
The port lets ArchUnit be swapped for ARX without touching the core.
