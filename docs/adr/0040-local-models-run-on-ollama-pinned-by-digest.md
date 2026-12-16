# 0040. Local models run on Ollama, pinned by digest

**Status:** default, awaiting review

## Decision
- Providers are configured by name under `ai.providers`, and roles refer to them (ORC-01). The first type is `ollama`.
- A local model is written as `name:tag@sha256:digest`, for example `phi3:3.8b@sha256:4f22…`. Olli asks Ollama for the installed digest before every generation and refuses to run if it differs or if the pin is missing (ORC-02).
- To upgrade a model, change the digest in `olli.yaml`. That shows up in git like any other change.
- `olli models` lists every role with its model and whether it is ready. For a model without a pin, it prints the line to write. It exits with 1 if a configured model cannot be used. A role without a model is fine.
- An answer that Ollama cut off is an error, never a result.

## Why
- An Ollama tag is a name, not a version. `ollama pull` can put another model behind `gemma2:latest` without anyone deciding to upgrade. The digest identifies the exact content.
- Ollama reports digests. A generic OpenAI-compatible endpoint does not, so a pin could not be checked there. Such a provider can still be added behind `ModelProvider`.
- The exact model is returned with every answer, as provenance needs (REL-04).

## Consequences
- The default URL is `http://localhost:11434`. From WSL, Ollama on Windows is often reachable only through the Windows host's address, which then has to be set as `url`.
- No remote provider exists yet. It comes with the first role that needs one, which is test review (TEST-07).

## To solve before generating code
- Ollama shortens prompts that exceed the context length it runs a model with. Generation has to set that length and make sure the prompt fits.
- Reproducible generation (REL-04) and several candidates per row (ORC-03) need control over seed and temperature.
