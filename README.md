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
java -jar olli-web/target/olli.jar mutate --project examples/invoicing
java -jar olli-web/target/olli.jar check --project examples/invoicing
java -jar olli-web/target/olli.jar trace INV-012 --project examples/invoicing
java -jar olli-web/target/olli.jar serve --project examples/invoicing
```

`check` exits with 1 when a rule is broken, so it can run in CI. Add `--format json` for machine-readable output. `trace` takes a spec ID, a class name or an interface name.

Three commands run the project's tests, one spec at a time:
- `cover` records which code each spec's tests run, so `check` can list orphan and shared code.
- `mutate` puts faults into the code and fails if a spec's tests miss one on a line only they run, or too many on lines shared with other specs (ADR 0037). Faults no test can notice are listed in `olli.yaml`, with a reason.
- `red INV-012` succeeds only if that spec's tests run and fail. Use it on new tests, before writing code.

`models` shows which AI model each role uses and whether it is ready. No other command uses a model yet.

`ungated` lists use cases whose tests have not passed `mutate`.

`check` uses the results of `cover` and `mutate` until a source file changes; then run them again. Both are optional and need a command in `olli.yaml`. `serve` opens the web UI on http://localhost:8080 (`--port` picks another); reload the page to see changed files.

A managed project needs an `olli.yaml` (see `examples/invoicing/olli.yaml`) and the annotations from `olli-annotations`.

## Status
v2 (local generation) has started with model routing. v0 and v1 are done: deterministic checks, no AI. Predicates are type checked, contradictions, redundant specs and gaps are found, each spec is mapped to the code its tests run, and its tests are judged by mutation. See `docs/ROADMAP.md`.
