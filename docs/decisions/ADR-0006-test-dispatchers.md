# ADR-0006 · Test dispatchers share the kernel contract

Accepted 2026-12-23

## Context

Tests must control virtual time through exactly the contexts the host injects.
The kernel must keep its standard-library-only production classpath.

## Decision

Amend [ADR-0002](ADR-0002-module-graph.md) to permit `:testkit` to expose
`:kernel` as an API dependency. `TestDispatchers` supplies `AppDispatchers`
using the existing coroutine test library. Only the test kit needs that library.

## Consequences

The kernel's tests can use the test kit, whose main code depends only on
the kernel's main code and existing test libraries. No production dependency
cycle results. `checkModuleGraph` guards both directions.

## Reversal

Move the adapter to consumers, remove the project edge from `:testkit` and
the allowlist together, then rerun the virtual-time test and the graph check.
