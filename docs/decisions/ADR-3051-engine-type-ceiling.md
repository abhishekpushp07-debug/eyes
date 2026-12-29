# ADR-3051 · A ceiling of 120 public engine types

Accepted on 29 December 2026 in section 2 of `docs/book3/CONTRACT.md`. S11 wrote it down with the first round of the join, because that round
needs it.

## Context

ADR-0015 allows the engine 90 public top-level types, and all 90 are taken. Book 3 adds about fifteen systems that the screens must read:
a call, a sitting, a written paper, a case file, a road map. Hiding them behind existing types would make those types hold unrelated things.

## Decision

The ceiling is 120. `EngineApiTest` holds it. The thirty new places are for the whole of Book 3:

- One public object for each phase, with its results nested inside it. Everything else is internal.
- Each public top-level type opens with a sentence that says what it is for. `tools/book3/api_docs.py` copies it into the API guide and
  refuses a type without one.

## Consequences

The limit still stops the build, now at 121. The version of the engine API stays 1, because additions are free under ADR-0015.
A crew that needs a second public type says so under ASK; the count is in `docs/engine-api.md`.
