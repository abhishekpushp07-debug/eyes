# ADR-0014 · Simulation in the writer CLI

Proposed 2026-12-23

## Context

The writer uses one JVM launcher for compilation, seeded campaigns and
single-step replay. A campaign must use the same VM as the app. Duplicating
its selection logic in the CLI can turn invalid inputs into false successes.

## Decision

Add one implementation dependency from `:script:cli` to `:sim`. The simulator
owns the request and result types. The CLI parses arguments, handles local
input and displays summaries. The simulator already consumes `:engine` and
`:script:compiler`. Those projects have no production dependency on the CLI.

## Consequences

The writer distribution gains simulator and engine classes. The APK has no
dependency on either JVM tool, and the plugin's compiler configuration stays
on the build machine. No external library changes. Check the policy with
`checkModuleGraph`, inspect app runtime dependencies and exercise the CLI
with `SimCommandTest`. Keep all step output local.

## Reversal

Remove the commands, then remove the CLI dependency and policy entry together.
Recheck the module graph and the compiler command tests. App saves and pack
formats are independent of this decision.
