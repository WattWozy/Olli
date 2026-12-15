# Three-Column Autopilot

Business spec → test → code, kept coherent through a trace graph.

- `CLAUDE.md`: context and principles for Claude Code
- `docs/REQUIREMENTS.md`: requirements with stable IDs
- `docs/adr/`: decisions, one file each
- `docs/ROADMAP.md`: v0 → v3 build order
- `specs/example/`: example dual-layer spec and glossary

- `examples/invoicing/`: small managed project that implements the example spec

## Use
Needs Java 25 and Maven.

```sh
mvn verify
java -jar olli-core/target/olli-core-0.1.0-SNAPSHOT.jar check --project examples/invoicing
java -jar olli-core/target/olli-core-0.1.0-SNAPSHOT.jar trace INV-012 --project examples/invoicing
```

`check` exits with 1 when a rule is broken, so it can run in CI. Add `--format json` for machine-readable output. `trace` takes a spec ID or a class name.

A managed project needs an `olli.yaml` (see `examples/invoicing/olli.yaml`) and the annotations from `olli-annotations`.

## Status
v0 is done: deterministic checks, no AI. v1 is in progress: predicates are type checked, and contradictions, redundant specs and gaps are found. See `docs/ROADMAP.md`.
