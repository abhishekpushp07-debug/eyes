# ADR-0002 · Allowed module dependencies

Accepted 2026-12-23

## Context

The same deterministic engine must run on the phone and in a JVM simulator.
The player must never package the story compiler.

## Decision

[modules.toml](../architecture/modules.toml) is the complete list of permitted
direct production dependencies. Changing an allowed edge requires a new ADR.

| Consumer | Project dependencies and limits |
| --- | --- |
| Kernel | No production project dependencies |
| Test kit | Kernel for virtual time under [ADR-0006](ADR-0006-test-dispatchers.md) |
| Script model | Kernel |
| Script compiler | Model and kernel |
| Command line | Compiler |
| Engine | Model and kernel |
| Simulator | Compiler and engine |
| UI kit | No engine |
| Phone and hub | UI kit and engine |
| App plugins and surfaces | Phone, UI kit and engine, with media and renderers when needed |
| Application | Wires runtime modules together |
| Benchmark | Measures the player separately |

## Consequences

`checkModuleGraph` rejects undeclared edges. Plugins use host routes to
reach each other. The test kits belong on consumers' test classpaths.

## Reversal

Document a new boundary, change the allowlist and the consumer together,
and prove both the permitted path and a prohibited path with the graph check.
