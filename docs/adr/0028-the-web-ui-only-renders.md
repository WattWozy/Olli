# 0028. The web UI only renders

**Status:** default, awaiting review

## Decision
`olli-web` is an inbound adapter. It uses one inbound port, `BrowseTrace` in `application.port.in`, whose results are plain records made for display. Search, synonym matching, selection filtering and health rules live behind that port in `olli-core`.

An ArchUnit rule allows `olli-web` to use only `application.port.in`, not the domain or other application classes. Its `bootstrap` package may also use core's start-up and command-line classes.

Core's outbound ports moved to `application.port.out`, matching the layout ADR 0020 expects of managed projects.

## Why
A rule cannot recognise business logic, but it can withhold what business logic needs. Another interface, such as an IDE plugin, can reuse the same port.

## Consequences
- What the UI remembers (the order of selections, what a click does next) belongs to navigation and stays in `olli-web`, in `ViewState`.
- A spec with broken metadata cannot be placed in the graph. It appears in the status drawer, not in the Spec column.
