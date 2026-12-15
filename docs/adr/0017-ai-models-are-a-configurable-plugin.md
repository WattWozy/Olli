# 0017. AI models are a configurable plugin

**Status:** accepted

## Decision
All model access goes through one `ModelProvider` port. Local and remote adapters are picked per role by configuration (ORC-01). v0 defines only the port and the configuration wiring; adapters are added when a phase needs them.

## Why
Any role can change model without touching the core, and v0 stays free of AI.
