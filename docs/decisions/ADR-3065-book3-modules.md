# ADR-3065 · Seven modules for Book 3

Accepted by the contract of Book 3 · 2026-12-29

## Context

Fifteen crews build Phases 51 to 75 at the same time. The new apps, the video
player, the writer's desk and the player panel each need a place of their own
before the first line is written. One change for all of them saves fifteen
fights over the same build files.

## Decision

Add seven empty modules. Each holds only its `Module.kt`.

| Module | Kind | First used by |
|---|---|---|
| `:media:video` | Android Compose library | 54 |
| `:apps:calls` | Android, Compose | 64, and Phase 28 of Book 2 |
| `:apps:photos` | Android, Compose | 58 |
| `:apps:social` | Android, Compose | 63 |
| `:apps:casefile` | Android, Compose | 72 |
| `:desk` | pure | 51 |
| `:panel` | pure | 57 |

- `:media:video` and `:apps:calls` have the names, packages and edges of Book 2
  (P48.02, P48.03, P26.04), so that its code fits in without a move. We go
  further in one point: calls, photos, social and `:surfaces` may see the video
  contract too, not only `:apps:evidence` and `:app`.
- `:ui:phone` gets no edge to video. Its video slot speaks in model types, as
  its image slot does.
- `:desk` is pure because everything it decides (roads, regions, checks) must be
  tested without a screen. Pure code may not use `java.awt`, so its window is a
  page in the browser of the same computer, served by the JDK. Only
  `:script:cli` may see it. It never reaches the phone.
- `:panel` is pure because consent, counts and the rule of five are plain
  logic, used by the phone and by the writer's page. Its screens live in
  `:ui:hub`, `:ui:settings` and `:app`.
- `media3-exoplayer` is allowed in `:media:video` and declared by S04 for the player. It is the
  library `:media` already ships. No library is new.

## Consequences

Thirty modules instead of 23. `:media` is now a module and a parent at once.
The graph and word checks skipped every parent, so they would have lost
`:media`. They now take every project that has a build file, and `gateFast`
gives a changed file to the deepest module (`StudioModulesTest`).

`docs/architecture/modules.toml` allows edges that no build file declares yet.
A crew adds the line to its own `build.gradle.kts` when it needs one. The two
pure modules get a coverage floor in `StudioCoveragePlugin` together with their
first code. When the network fence of Book 2 (P26.04) joins, `:desk` needs an
exception for its page on this computer.

## Reversal

Remove the module from `settings.gradle.kts`, `modules.toml`, the purity lists,
`app/build.gradle.kts` and the table in `docs/architecture.md`. No pack and no
save knows about modules. `checkModuleGraph` names a leftover.
