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
java -jar olli-web/target/olli.jar cover --project examples/invoicing
java -jar olli-web/target/olli.jar check --project examples/invoicing
java -jar olli-web/target/olli.jar trace INV-012 --project examples/invoicing
java -jar olli-web/target/olli.jar serve --project examples/invoicing
```

`check` exits with 1 when a rule is broken, so it can run in CI. Add `--format json` for machine-readable output. `cover` is optional: it runs each spec's tests and records which code they run, so `check` can list orphan code. Run it again after changing sources. `trace` takes a spec ID or a class name. `serve` opens the web UI on http://localhost:8080 (`--port` picks another); reload the page to see changed files.

A managed project needs an `olli.yaml` (see `examples/invoicing/olli.yaml`) and the annotations from `olli-annotations`.

## Status
v0 is done: deterministic checks, no AI. v1 is in progress: predicates are type checked, and contradictions, redundant specs and gaps are found, and each spec is mapped to the code its tests run. See `docs/ROADMAP.md`.
