# 0029. One executable jar

**Status:** default, awaiting review

## Decision
`olli-web/target/olli.jar` is the only executable jar and has every command: `check`, `trace` and `serve`. `olli-core` is now a plain library. CI and the README use the new path.

## Why
`olli-web` depends on core, so core cannot start it. Two jars with different commands would be confusing.

## Consequences
- `olli check` in CI carries web libraries it does not use. It still starts no server.
- `serve` must be the first argument.
- `serve` listens on 127.0.0.1 only, because the page shows source code and has no login. Sharing a URL works between people who each run Olli on the same project.
