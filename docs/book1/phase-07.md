# Phase 07: Story engine I: the world, the journal and pure execution

**Goal.** Build the heart: a pure function that takes a compiled episode, a world and one player input, and returns the next world. No clock, no files, no threads, no Android. If this function is right and deterministic, saves are tiny, bugs are replayable and a robot can play the whole season in seconds.

**After this phase.** The engine executes all six Tareekh episodes and the mini title from first line to lock screen when driven by a test script that always picks the first right option. Running the same inputs twice gives the same world hash, on any machine.

**Exit gate**

- The same pack and journal produce an identical world hash across 1,000 seeded random journals
- Episodes 1 to 6 run to their ending `Lock` on the first-right path with 0 engine faults
- The script lines visited on that path equal those of the owner's path walker for every episode (same line set, same final flags)
- `:engine` has no Android, clock, file or random import (purity guard) and coverage at or above 90 percent

**Reads.** Part 4.6 (engine model), Part 4.5 (instruction set), Law 2 and Law 8

## P07.01 [U] :engine: Engine design note and package layout

Depends on: P05.18, P02.25

Files:
- `docs/engine.md`
- `engine/src/main/kotlin/studio/engine/Engine.kt`

Write one page that later pockets must not contradict. Three layers: the VM (this phase and the next) is pure and instant, and decides what happens; the Director (Phase 09) decides when the player sees it; the Session (Phase 09) is the single doorway the UI uses. Packages: `world` (immutable state), `vm` (execution, inputs, journal), `director`, `session`, `query`, `search`, `save`. Invariants stated in the note: the VM never reads time or randomness except the `Rng` stored in the world; the world is a value, never mutated; every change of world comes from applying one input; content problems at run time become an `EngineFault` state, never an exception across the public API.

Done when:
- [DOC] `docs/engine.md` exists, at most 60 lines, with one small diagram of VM, Director and Session and the list of invariants
- [BUILD] `:engine` depends only on `:kernel`, `:script:model`, kotlinx-coroutines-core, kotlinx-collections-immutable and kotlinx-serialization (checked by `checkModuleGraph`)

## P07.02 [U] :engine: World: the whole story state as one immutable value

Depends on: P07.01

Files:
- `engine/src/main/kotlin/studio/engine/world/World.kt`
- `engine/src/test/kotlin/studio/engine/WorldTest.kt`

`World` holds everything the story has decided: title and episode identity, the `Cursor`, the set of flags, meter values, the `Inventory` of pins, a persistent map of `ThreadState` by thread id, the current scene if any, the current context, the `Pending` interactions, patience per contact, ledger page results, earned cards, the story clock, the `Rng`, counters for statistics, and a `Status` (`RUNNING`, `ENDED`, `FAULTED`). All collections are kotlinx persistent collections with stable iteration order. `World.start(title, pack, carry, seed)` builds the first world of an episode from what earlier episodes carried forward. There is no `copy` call outside `:engine.vm`; other packages read.

Contract:
```kotlin
data class World(val episode: EpisodeKey, val cursor: Cursor, val flags: PersistentSet<FlagId>, val meters: PersistentMap<MeterId, Int>, val inventory: Inventory, val threads: PersistentMap<ThreadId, ThreadState>, val context: Ctx, val pending: Pending, val rng: Rng, val status: Status, ...)
```

Done when:
- [JVM] WorldTest: `World.start` for mini episode 1 has no flags, meters at their declared start values, the preexisting threads present and empty, and status `RUNNING`; starting episode 2 with a carry restores flags, pins and meters

## P07.03 [U] :engine: Timeline items

Depends on: P07.02

Files:
- `engine/src/main/kotlin/studio/engine/world/Item.kt`
- `engine/src/main/kotlin/studio/engine/world/ThreadState.kt`
- `engine/src/test/kotlin/studio/engine/ItemTest.kt`

What a player can see in a thread, an app or a scene is a list of `Item` values, a sealed interface: `Bubble(from, body, meta)`, `Pill(event)`, `Narration(beats)`, `SceneHeader(place)`, `PinDrop(pin)`, `PlayerAction(label)`, `CardEarned(series, n, text)`, `Deleted(from)`. Every item has a `seq`, a number that rises by one for each item created in the episode across all contexts: it is the single ordering the director reveals by and the search index sorts by. Every item has an optional story instant. `ThreadState` holds the persistent list of items, the members, and presence facts set by events (online, last seen). Item text is the compiled text; nothing is formatted or localised at this level.

Contract:
```kotlin
sealed interface Item { val seq: Int; val at: StoryInstant?; data class Bubble(...) : Item; data class Pill(...) : Item; ... }
```

Done when:
- [JVM] ItemTest: appending three items to two threads yields `seq` 1, 2, 3 in creation order; a `ThreadState` with 5,000 items appends in amortised constant time (measured with `Bench`, under 1 ms per 100 appends)

## P07.04 [S] :engine: Inventory of pins

Depends on: P07.02

Files:
- `engine/src/main/kotlin/studio/engine/world/Inventory.kt`
- `engine/src/test/kotlin/studio/engine/InventoryTest.kt`

The inventory maps `PinId` to `PinState(grantedSeq, source, usedIn)` in grant order. Granting a pin the player already holds changes nothing and is not an error (two paths may reach the same grant). `usedIn` records each interaction where the pin was presented and with what result, for the evidence screen and for statistics. Besides story pins the inventory holds player pins: messages the player chose to save, identified by thread and item `seq`, which have no story id and can be removed again; story pins can never be removed.

Done when:
- [JVM] InventoryTest: double grant is idempotent; order is grant order; removing a story pin returns the unchanged inventory; adding and removing a player pin works and keeps story pins intact

## P07.05 [S] :engine: Flags and meters

Depends on: P07.02

Files:
- `engine/src/main/kotlin/studio/engine/world/Meters.kt`
- `engine/src/test/kotlin/studio/engine/MetersTest.kt`

Flags are a persistent set: setting twice is a no-op and there is no operation to clear a flag, because nothing in the script language can undo a choice. Meters are integers clamped to the range declared in the title manifest; applying a delta returns the new value and whether it actually changed, so the engine can report a change only when one happened. Both operations return a new world and an optional emit; neither throws for an unknown meter id (that is a pack error caught by the verifier).

Done when:
- [JVM] MetersTest: delta +1 at max leaves the value and reports no change; -1 from 0 gives -1; a flag set twice appears once

## P07.06 [U] :engine: Cursor and frames

Depends on: P07.02

Files:
- `engine/src/main/kotlin/studio/engine/world/Cursor.kt`
- `engine/src/test/kotlin/studio/engine/CursorTest.kt`

Execution position is a `Cursor(pc, frame)`. `pc` indexes the episode's main op list. `frame` is null on the main line, or `OutcomeFrame(interaction, option, index)` while the ops of a chosen option's outcome are running; when the frame's ops are exhausted the frame is dropped and the main line continues after the `Ask`. Outcomes cannot contain interactions or jumps (verified at compile time), so one frame is always enough; do not build a general call stack.

Done when:
- [JVM] CursorTest steps through a five-op main list with one two-op outcome and visits the seven positions in the expected order

## P07.07 [U] :engine: Inputs and the journal

Depends on: P07.06

Files:
- `engine/src/main/kotlin/studio/engine/vm/Input.kt`
- `engine/src/main/kotlin/studio/engine/vm/Journal.kt`
- `engine/src/test/kotlin/studio/engine/JournalTest.kt`

Everything the player does that the story cares about is one `Input`, a sealed interface: `Send`, `Choose(interaction, option)`, `Present(interaction, pin)`, `Submit(interaction, target)`, `Fill(page, values)`, `PinIt(pin)`, `SavePin(thread, seq)`, `DropPin(thread, seq)`, `Act(target)`, `Dismiss(interaction)`, `Hint(interaction)`, `Timeout(interaction)`. A `Journal` is the append-only list of inputs applied since the episode began. Inputs carry indexes and ids, never text. The journal, the pack and the starting world are together a complete save: this is the property every later phase leans on.

Contract:
```kotlin
sealed interface Input { data object Send : Input; data class Choose(val interaction: Int, val option: Int) : Input; data class Present(val interaction: Int, val pin: PinId) : Input; ... }
```

Done when:
- [JVM] JournalTest: appending returns a new journal; two journals with equal inputs are equal and hash equally; every `Input` member round-trips through `CanonicalJson`

## P07.08 [U] :engine: Emits: what just happened

Depends on: P07.07

Files:
- `engine/src/main/kotlin/studio/engine/vm/Emit.kt`
- `engine/src/test/kotlin/studio/engine/EmitTest.kt`

Each step of the VM returns, besides the new world, an ordered list of `Emit` values describing what changed, so that the director, the UI and statistics never have to diff worlds. Members: `ItemAdded(context, item)`, `ContextEntered(context)`, `PinGranted(pin, how)`, `PinOffered(pin)`, `FlagSet(flag)`, `MeterChanged(meter, from, to)`, `Opened(interaction)`, `Closed(interaction, how)`, `PatienceChanged(contact, left)`, `PageOpened(page)`, `PageCommitted(page, correct, total)`, `Locked(text, endsEpisode)`, `Held(storyMinutes)`, `Ended(result)`, `Faulted(problem)`. Emits are facts in story order; they carry no timing.

Done when:
- [JVM] EmitTest: applying a choice that sets a flag and delivers two messages produces `Closed`, `FlagSet`, `ItemAdded`, `ItemAdded` in that order

## P07.09 [U] :engine: The run loop

Depends on: P07.08

Files:
- `engine/src/main/kotlin/studio/engine/vm/Vm.kt`
- `engine/src/test/kotlin/studio/engine/VmRunTest.kt`

`Vm.run(pack, world)` executes ops from the cursor until something needs the player, and returns `Step(world, emits, block)`. `Block` is `NeedsSend` (the next op is a message from the player), `NeedsChoice(interaction)`, `NeedsPage(page)`, `Ended`, or `Faulted`. One call may execute hundreds of ops; it is a plain loop with an op budget of 100,000 per call, after which it faults with `ENGINE_RUNAWAY` (a guard against a bad jump, not a feature). The function is pure: same pack and world in, same step out. It never suspends and never allocates more than the items it creates.

Contract:
```kotlin
object Vm { fun run(pack: EpisodePack, world: World): Step; fun apply(pack: EpisodePack, world: World, input: Input): Outcome<Step> }
```

Done when:
- [JVM] VmRunTest runs the mini episode from the start and stops at `NeedsSend` at the first player message with the expected number of items delivered; a pack whose jump points at itself faults with `ENGINE_RUNAWAY`

## P07.10 [S] :engine: Ops: enter, say, system, narrate, scene

Depends on: P07.09

Files:
- `engine/src/main/kotlin/studio/engine/vm/OpsDeliver.kt`
- `engine/src/test/kotlin/studio/engine/OpsDeliverTest.kt`

Implement the five delivery ops. `Enter` sets the world's context and emits `ContextEntered`. `Say` from a contact appends a `Bubble` to the context's item list and advances the story clock when the op has an instant. `Sys` appends a `Pill` and applies the event's state effect when it has one: presence events update the thread's presence, membership events update members, a card event adds to earned cards and emits. `Narrate` appends a `Narration`. `Scene` sets the scene place, switches context to the scene and appends a `SceneHeader` and its beats. Each handler is a small pure function of at most twenty lines; the dispatch is one exhaustive `when`.

Done when:
- [JVM] OpsDeliverTest: a `group.removed` event removes the member from the thread and still appears as a pill; a `presence.seen` event sets last-seen; a card event adds the card once even if executed on two paths

## P07.11 [S] :engine: Ops: grant and pin offers

Depends on: P07.10

Files:
- `engine/src/main/kotlin/studio/engine/vm/OpsPins.kt`
- `engine/src/test/kotlin/studio/engine/OpsPinsTest.kt`

`Grant(pin, AUTO)` adds the pin to the inventory, appends a `PinDrop` item in the current context and emits `PinGranted`. `Grant(pin, MANUAL)` does not add it: it registers a pin offer in `Pending` with the source declared by the binding and emits `PinOffered`; the story continues without waiting. Input `PinIt(pin)` accepts an open offer, adds the pin and closes the offer. An offer stays open until the end of the episode unless the binding gave an `until` point. A pin that is never accepted is simply not in the inventory, and proof moments that need it cannot be won on that playthrough: that is a consequence the story intends.

Done when:
- [JVM] OpsPinsTest: auto grant yields inventory, item and emit; manual grant yields an offer and no inventory entry; `PinIt` on an open offer grants; `PinIt` with no offer returns `ENGINE_INPUT_INVALID` and leaves the world unchanged

## P07.12 [U] :engine: Ops: jumps

Depends on: P07.09, P02.06

Files:
- `engine/src/main/kotlin/studio/engine/vm/OpsFlow.kt`
- `engine/src/test/kotlin/studio/engine/OpsFlowTest.kt`

`JumpUnless(expr, to)` evaluates the flag expression against the world's flags and either falls through or sets `pc` to the target; `Jump` always sets it. Both only move forward: a target at or before the current `pc` is a fault `ENGINE_BACKWARD_JUMP` (this language has no loops, and the compiler never produces one). Because branch blocks do not nest and contexts are re-entered after blocks by the compiler, the handler needs no knowledge of blocks at all.

Done when:
- [JVM] OpsFlowTest runs the lowered three-block passage of Episode 1 (lines 229 to 255) for the eight combinations of RIG, WHY and the choice inside the third block, and matches the item lists in a committed golden (item kinds and sender ids only)

## P07.13 [U] :engine: Ops: ask, page, hold, lock, end

Depends on: P07.12

Files:
- `engine/src/main/kotlin/studio/engine/vm/OpsBlock.kt`
- `engine/src/test/kotlin/studio/engine/OpsBlockTest.kt`

`Ask` opens the interaction: a blocking one stops the run loop with `NeedsChoice`; an optional one (resolve mode `OPTIONAL`) is added to `Pending.optional`, emits `Opened` and lets the loop continue. `Page` opens the ledger page and stops with `NeedsPage`. `Hold` emits `Held` and continues: waiting is the director's business. `Lock` with `endsEpisode = false` emits `Locked` and continues; with `endsEpisode = true` it builds the `EpisodeResult`, sets status `ENDED`, emits `Locked` and `Ended` and stops. Reaching the end of the op list without an ending lock is a fault.

Done when:
- [JVM] OpsBlockTest: an optional interaction does not stop the loop; a mid-episode lock does not end the episode; the ending lock produces a result whose flags equal the world's flags

## P07.14 [U] :engine: The player's own messages wait for a tap

Depends on: P07.13

Files:
- `engine/src/main/kotlin/studio/engine/vm/OpsSend.kt`
- `engine/src/test/kotlin/studio/engine/OpsSendTest.kt`

A `Say` whose sender is the player on the main line stops the run loop with `NeedsSend` before it is delivered; input `Send` delivers it and continues. This gives the player a hand on the rhythm of every exchange and makes each sent line a journal entry. Consecutive player messages each need their own `Send`. Player lines inside an outcome are different: they were chosen by the pick itself and are delivered without a further tap. Whether the UI auto-sends is not the VM's concern: an auto-send setting makes the director issue the same `Send` input.

Done when:
- [JVM] OpsSendTest: two consecutive main-line player messages need two `Send` inputs; a player line that opens an outcome is delivered by the `Choose` alone; `Send` when the block is not `NeedsSend` is `ENGINE_INPUT_INVALID`

## P07.15 [U] :engine: Applying an input

Depends on: P07.14

Files:
- `engine/src/main/kotlin/studio/engine/vm/Apply.kt`
- `engine/src/test/kotlin/studio/engine/ApplyTest.kt`

`Vm.apply(pack, world, input)` validates the input against the world, applies it, and continues with `run` until the next block. Validation rejects, without changing the world: an input for an interaction that is not open; an option index out of range or already used up; `Send` when nothing waits to be sent; any input once the status is `ENDED` or `FAULTED`. A rejected input returns `Err(ENGINE_INPUT_INVALID)` with a precise message; it is not a fault and is not added to the journal. Only `Apply.kt` and the op handlers create new `World` values.

Done when:
- [JVM] ApplyTest: each rejection case leaves `world` referentially unchanged; a valid `Choose` returns a step whose emits start with `Closed` for that interaction

## P07.16 [U] :engine: Determinism, proved

Depends on: P07.15, P02.23

Files:
- `engine/src/test/kotlin/studio/engine/DeterminismTest.kt`
- `engine/src/main/kotlin/studio/engine/vm/WorldHash.kt`

`WorldHash.of(world)` is a SHA-256 over a canonical text dump of the world (flags sorted, maps in key order, items by `seq`, the cursor, the `Rng` state). The test generates 1,000 seeded random playthroughs of the mini title (random valid input at each block), and for each one applies the recorded journal a second time from the start and compares hashes after every input. It then repeats 50 of them in a fresh JVM process started by the test and compares final hashes with the first process. Any use of an unordered collection, identity hash or ambient state makes this test fail, which is its purpose.

Done when:
- [JVM] DeterminismTest: 1,000 of 1,000 playthroughs give equal hashes at every step; 50 of 50 give equal final hashes across two JVM processes

## P07.17 [U] :engine: Replay

Depends on: P07.16

Files:
- `engine/src/main/kotlin/studio/engine/vm/Replayer.kt`
- `engine/src/test/kotlin/studio/engine/ReplayerTest.kt`

`Replayer.replay(pack, start, journal)` applies a journal to a starting world and returns the final step, or the index of the first input that was rejected. It is how a save is loaded and how a bug report is reproduced. Speed matters because loading a save replays the whole current episode: the target is at least 20,000 inputs per second on the JVM for the mini title, measured with `Bench`. Replay of a journal recorded by live play must give a world equal to the live one, input by input.

Done when:
- [JVM] ReplayerTest: replay equals live for 200 seeded playthroughs; a journal with a corrupted third input stops at index 2 with the world before it; measured throughput recorded and above 20,000 inputs per second

## P07.18 [S] :engine: Readable world dump and transcripts

Depends on: P07.16

Files:
- `engine/src/main/kotlin/studio/engine/vm/Dump.kt`
- `engine/src/test/kotlin/studio/engine/DumpTest.kt`

Two debugging views, both plain text. `Dump.world(world)` prints the state compactly: episode, cursor, flags, meters, pins, pending interactions, item counts per thread. `Dump.transcript(world)` prints what the player has seen in `seq` order as lines of `context | sender | kind | text`, which is the form golden transcripts use. A `redact` option replaces every text with its length and a short hash, so transcripts of real story content can be committed as goldens without committing the story.

Done when:
- [JVM] DumpTest: the redacted transcript of mini episode 1 on the first-right path matches its golden; the unredacted one contains the first message text of the fixture

## P07.19 [S] :engine: Invariant checks on every step in tests

Depends on: P07.15

Files:
- `engine/src/main/kotlin/studio/engine/vm/Invariants.kt`
- `engine/src/test/kotlin/studio/engine/InvariantsTest.kt`

`Invariants.check(pack, world)` returns the list of broken invariants: `pc` within range; a frame refers to an open or just-resolved interaction; `seq` values strictly increasing per context and unique overall; every pending interaction index exists; no pin both offered and held; patience never negative; status `ENDED` implies an episode result. All engine tests run through a helper that calls it after every step and fails on the first violation. In release builds it is not called; in debug builds the session calls it after every input.

Done when:
- [JVM] InvariantsTest: a healthy playthrough of mini reports none at any step; six hand-broken worlds each report exactly the invariant that was broken

## P07.20 [U] :engine: Episode result, carry and season state

Depends on: P07.13

Files:
- `engine/src/main/kotlin/studio/engine/world/Carry.kt`
- `engine/src/main/kotlin/studio/engine/world/SeasonState.kt`
- `engine/src/test/kotlin/studio/engine/CarryTest.kt`

What survives from one episode to the next is small and explicit: `Carry(flags, pins with their states, meters, earned cards, player pins, counters)`. `EpisodeResult` is the carry at the ending lock plus statistics (inputs, wrong attempts, hints). `SeasonState` holds the results of finished episodes in order and yields the carry for starting episode N as the result of episode N-1, or an empty carry for episode 1. Patience is not carried when the title's proof rules reset it each episode. Thread contents are not carried inside `Carry`: finished episodes' threads are rebuilt for display from their packs and results (Phase 10), which keeps saves small.

Done when:
- [JVM] CarryTest: finishing mini episode 1 with a flag set and starting episode 2 from its result makes the episode 2 branch on that flag run; meters and pins arrive unchanged; patience is back at its start value

## P07.21 [U] :engine: Faults: bad content never crashes the player

Depends on: P07.15

Files:
- `engine/src/main/kotlin/studio/engine/vm/Fault.kt`
- `engine/src/test/kotlin/studio/engine/FaultTest.kt`

If the VM meets something impossible at run time (an index out of range, an op the verifier should have rejected, a runaway loop), it stops that episode cleanly: status becomes `FAULTED`, an `EngineFault(code, opIndex, message)` is stored in the world and emitted, and the last good world before the faulting input is kept so the session can offer to go back one step. No exception leaves `Vm.run` or `Vm.apply` for any pack that `PackReader` accepted or rejected; the only exceptions allowed are for broken engine invariants in debug builds.

Done when:
- [JVM] FaultTest feeds 300 seeded mutated packs (indexes changed after verification is bypassed by a test hook) and gets only `Step` results with `Faulted` blocks, never an exception

## P07.22 [S] :engine: Statistics the story can be tuned with

Depends on: P07.15

Files:
- `engine/src/main/kotlin/studio/engine/world/Stats.kt`
- `engine/src/test/kotlin/studio/engine/StatsCounterTest.kt`

Keep a few counters in the world, advanced only by inputs so they are deterministic: inputs applied, sends, choices, wrong picks, proofs right, partial and wrong, unlisted pins shown, tool misses, hints taken, pins held, per-interaction attempt counts. They cost almost nothing and they are what a designer needs to see where players struggle. They are part of the episode result. No time measurement belongs here; time lives with the director.

Done when:
- [JVM] StatsCounterTest: a scripted mini playthrough with two wrong picks and one partial proof ends with exactly those counts

## P07.23 [S] :testkit: Engine test driver

Depends on: P07.17, P06.20

Files:
- `testkit/src/main/kotlin/studio/testkit/EngineDriver.kt`
- `engine/src/test/kotlin/studio/engine/EngineDriverTest.kt`

Give every later engine test one way to play. `EngineDriver.forTitle(id)` compiles the title from `titles/` through the real compiler (cached per test run), and offers `start(episode)`, `apply(input)`, `block`, `world`, `runPolicy(policy)` and `transcript()`, calling `Invariants.check` after every step. Policy `FirstRight` picks, at each block, the first option that is not wrong, sends when asked, fills pages with the right answers and ends at the ending lock: it is the Kotlin twin of the owner's `pathlen.py`. Because `:testkit` would otherwise need the compiler, the driver takes a `compile` function as a parameter and the `:engine` test source set supplies it.

Done when:
- [JVM] EngineDriverTest plays mini episode 1 and 2 with `FirstRight` to their endings with 0 invariant violations

## P07.24 [U] :engine: The six real episodes run

Depends on: P07.23, P07.20

Files:
- `engine/src/test/kotlin/studio/engine/TareekhFirstRightTest.kt`
- `titles/_fixtures/golden/tareekh/tareekh-first-right.tsv`

Play Tareekh episodes 1 to 6 in order with `FirstRight`, carrying results forward, and compare with what the owner's own path walker (`pathlen.py`) does on the same files: branch text only where the condition holds, and for each choice the prompt plus the first option that is neither wrong nor a near miss. For each episode collect the script line numbers of every op, prompt and option the engine executed (through the op source map, which exists in development compiles) and the flags at the end. The expected values ship with this book in `tareekh-first-right.tsv`: lines visited (250, 139, 114, 147, 110, 132), a hash of the visited line numbers, the words on that path (4,043; 3,224; 2,700; 3,997; 2,723; 3,351) and the cumulative flags (9, 12, 17, 25, 34, 44). Equal line sets mean the engine walks the scripts exactly as their author's tooling does.

Done when:
- [JVM] TareekhFirstRightTest: 6 of 6 episodes end with status `ENDED` and 0 faults; the visited-line hash and the flag set of each episode equal the shipped values
- [JVM] the whole six-episode run takes under 60 ms on the JVM after compilation, measured value recorded

## P07.25 [S] :engine: Phase 07 gate

Depends on: P07.24, P07.16, P07.21

Files:
- `docs/book1/phase-07-report.md`
- `docs/ledger.csv`
- `engine/api/engine.api`

Report: determinism result (1,000 runs, cross-process 50), replay throughput, first-right figures per episode beside the shipped values, fault-injection result, engine coverage, and the count of public declarations in the engine API dump. Commit the API dump. List anything the VM had to assume that Part 4.6 or Part 7 did not settle, as questions; an assumption that changes what players experience must be an ADR, not a comment in code.

Done when:
- [BUILD] `gate` green; `:engine:apiCheck` green
- [DOC] report has the figures above and an "assumptions" section, even if empty
