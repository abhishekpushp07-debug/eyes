# ADR-0022 · Reuse the manifest parser in the release scanner

2026-12-25

## Context

The P25.11 bundle scanner reads structured fields when it checks for private
text. Its JVM code imports the TOML parser directly. The compiler keeps that
parser private, so the command-line tool needs its own declared dependency.

## Decision

Allow only `:script:cli` to add `org.tomlj:tomlj` to its existing production
dependencies. Use the version already pinned in [ADR-0001](ADR-0001-stack.md).
The rules for the compiler, player and other modules remain unchanged.

## Consequences

The first graph check refused the missing declaration. The corrected check
covered 23 modules. An independent comparison found one added edge and the
same 17 modules reachable from the Android app, with neither host tool
reachable. Removing the CLI entry reproduced the missing dependency.

## Reversal

If the scanner stops parsing structured fields, remove the implementation
dependency from the CLI and its entry from `docs/architecture/modules.toml`
together. Run `checkModuleGraph` and the bundle scanner fixtures.
