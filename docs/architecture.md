# PART 4: Architecture

## 4.1 Module map

Root package `studio`. Paths in pockets are written against this table: `main:` is `src/main/kotlin/<package path>/`, `test:` is `src/test/kotlin/<package path>/`, `atest:` is `src/androidTest/kotlin/<package path>/`.

| Gradle path | Directory | Package | Kind | Holds |
| :kernel | kernel | studio.kernel | pure | ids, results, story time, flag expressions, seeded random, text folding |
| :script:model | script/model | studio.script.model | pure | title manifest, cast, instruction set, pack format |
| :script:compiler | script/compiler | studio.script.compiler | pure | scripts and bindings to packs; checks; reports |
| :script:cli | script/cli | studio.script.cli | pure | `studioc` command |
| :engine | engine | studio.engine | pure | world, VM, director, session, saves, search, queries |
| :sim | sim | studio.sim | pure | robot player, campaigns, coverage |
| :testkit | testkit | studio.testkit | pure | fixtures, goldens, virtual time |
| :desk | desk | studio.desk | pure | the writer's desk: branch map, simulator, binding editor; never in the app |
| :panel | panel | studio.panel | pure | consent, counts over players, the writer's page |
| :platform | platform | studio.platform | Android | files, settings, pack source, system hooks |
| :media | media | studio.media | Android | images, audio, haptics |
| :media:video | media/video | studio.media.video | Android | moving pictures with sound: one decoder, exact frames, stills when a decoder fails |
| :render:fx | render/fx | studio.render.fx | Android | shader effects with fallbacks |
| :render:scene3d | render/scene3d | studio.render.scene3d | Android | Filament host, object viewer |
| :ui:kit | ui/kit | studio.ui.kit | Android | tokens, theme, components |
| :ui:testkit | ui/testkit | studio.ui.testkit | Android | screenshot and Compose test helpers |
| :ui:phone | ui/phone | studio.ui.phone | Android | the fictional phone shell, plugin contracts |
| :ui:hub | ui/hub | studio.ui.hub | Android | Studio hub, title page, settings |
| :apps:chat | apps/chat | studio.apps.chat | Android | chat and messages apps |
| :apps:evidence | apps/evidence | studio.apps.evidence | Android | pins board and picker |
| :apps:files | apps/files | studio.apps.files | Android | files and documents |
| :apps:ledger | apps/ledger | studio.apps.ledger | Android | notebook day page |
| :apps:calls | apps/calls | studio.apps.calls | Android | incoming, outgoing and connected calls, the phone app |
| :apps:photos | apps/photos | studio.apps.photos | Android | albums, picture details, a phone under examination |
| :apps:social | apps/social | studio.apps.social | Android | posts, stories, reels, comments |
| :apps:casefile | apps/casefile | studio.apps.casefile | Android | people, days, proved facts, open questions |
| :surfaces | surfaces | studio.surfaces | Android | decision sheet, dialog, search, clock, compare, cross-exam |
| :app | app | studio.app | Android | activity, composition root, wiring |
| :benchmark | benchmark | studio.benchmark | Android | macrobenchmarks, baseline profile |

## 4.2 Dependency rules

- Pure modules depend only on pure modules. `:kernel` depends on nothing but the Kotlin standard library.
- `:engine` depends on `:kernel` and `:script:model`. It never depends on the compiler: the phone ships no compiler.
- `:ui:kit` never depends on `:engine`. `:ui:phone` depends on `:ui:kit` and `:engine`.
- App plugins and `:surfaces` depend on `:ui:phone`, `:ui:kit`, `:engine` and, when they need them, `:media` and `:render:*`. They never depend on each other; they reach each other through routes and the host.
- `:media:video` is seen by `:apps:evidence`, `:apps:calls`, `:apps:photos`, `:apps:social`, `:surfaces` and `:app`. Everything else shows a clip through a slot of `:ui:phone`.
- `:desk` is seen only by `:script:cli`, so neither it nor the compiler reaches the phone. `:panel` is seen by `:app`, `:ui:hub`, `:ui:settings` and `:script:cli`.
- Only `:app` depends on everything that runs on the phone. `checkModuleGraph` enforces `docs/architecture/modules.toml`.

## 4.3 Kernel types

Typed ids (`TitleId`, `ThreadId`, `ContactId`, `PinId`, `FlagId`, `MeterId`, `AssetId`, `AppId`, `PlaceId`); `Outcome<T>` and `Problem` (errors as values, with a stable code and a source reference); `StoryDate`, `StoryClock`, `StoryInstant` (time inside the fiction); `FlagExpr`; `Rng` (SplitMix64, immutable); `Split.outsideQuotes`; `Fold` (search normalisation); `Hash`; `Lexicon` (every visible string by key); `Registry`.

## 4.4 Model types

`TitleManifest` (identity, `engineApi`, seasons, `Vocab`, apps, meters, card series, event patterns, `ProofRules`, `PacingProfile`, `PhoneProfile`); `Cast` of `Contact` (aliases, `TypingProfile`, brush-off lines); `ThreadDef` (kind: chat, group, SMS, archive, unknown number, app); `Catalog`.

## 4.5 Instruction set and pack

An episode compiles to one flat list of twelve instructions: `Enter(context)`, `Say`, `Sys(event)`, `Narrate`, `Scene`, `Grant(pin)`, `Ask(interaction)`, `Page`, `Lock`, `Hold`, `Jump`, `JumpUnless(flag expression)`. Branches become forward jumps. An interaction holds its options; each option holds its result, effects (flags, meter changes), the targets that satisfy it and a short list of instructions for its outcome. A pack is canonical JSON, gzip, a content hash and a structure hash. JSON is a deliberate first choice behind a `PackCodec` interface, measured against a decode budget.

## 4.6 Engine model

- **VM.** `Vm.apply(pack, world, input)` is a pure function. It runs instructions until the player is needed and returns the new immutable `World` plus a list of `Emit` facts. Inputs are a closed set: send, choose, present a pin, submit a target, fill a page, accept a pin offer, save or drop a player pin, act, dismiss, hint, timeout.
- **Journal.** The list of inputs since the episode began. Pack plus starting carry plus journal is a complete save.
- **Director.** Reveals what the VM has already decided, one item at a time, with typing, pauses compressed from story time, written silences, and notices that lead the player between chats. It owns one number, `revealed`. It never decides or reorders anything. All waiting goes through one port and is tested in virtual time.
- **Session.** `TitleSession` is the single doorway: a single-writer actor. `intent(...)` in, `StateFlow<SessionState>` out, plus narrow selector flows for each screen.
- **Pending.** At most one blocking interaction; any number of optional ones and pin offers, each with a closing point.
- **What the UI can never see.** Flags, meters, result tags of options, unrevealed items.

## 4.7 Save policy

One automatic slot per title. Saved after every input, atomically, with a backup copy. A save stores indexes, never story text. On a content update: same pack, resume; wording-only change, resume; structural change, the current episode restarts with everything earned in earlier episodes intact. Finished episodes are never invalidated.

## 4.8 UI contracts

`AppPlugin` (an app on the fictional phone, selected by kind), `SurfacePlugin` (a tool or decision surface, selected by kind), and renderer registries for message bodies and system pills. Every plugin receives a `PhoneHost`: selectors, `intent`, navigator, the title pack, lexicon, cue requests, image and audio slots. Plugins never reach around the host.
