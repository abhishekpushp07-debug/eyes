# Phase 08: Story engine II: choices, proof, tools and what a wrong answer costs

**Goal.** Implement every way the player answers the story: picking a reply, showing a pin against a line, pointing a tool at something on the phone, filling the day's page, or doing nothing at all. The rules are few and strict, because suspense depends on the player believing that choices are final and evidence matters.

**After this phase.** Every one of the 90 choices in Episodes 1 to 6 can be resolved through the engine in each of its listed ways, wrong pins cost patience, near misses cost nothing, retry questions stay open, committed choices cannot be undone, and twelve named routes through Episode 1 end with exactly the flags the script says they should.

**Exit gate**

- Episode 1 scenario suite: 12 named routes, each ending with its expected flag set and pins
- Episodes 2 to 6: first-right and wrong-first routes complete with 0 faults
- A deliberate change of the commit and retry rule makes at least one scenario fail (the tests bite)
- Public API of `Vm`, `Input`, `Emit` and `World` reviewed and dumped

**Reads.** Part 7.7 (presentation, resolve, say), Part 4.6 (pending model), the script legend on pins quoted in Part 7.7

## P08.01 [U] :engine: Pending: what is open right now

Depends on: P07.13

Files:
- `engine/src/main/kotlin/studio/engine/world/Pending.kt`
- `engine/src/test/kotlin/studio/engine/PendingTest.kt`

`Pending` holds at most one blocking interaction (the story waits for it), any number of optional interactions and pin offers (the story does not wait), and per open interaction its `Attempt` record: which options were tried, how many times, and whether it has been dismissed for now. An interaction is `OPEN`, then exactly one of `RESOLVED` (an option settled it), `EXHAUSTED` (patience ran out), `EXPIRED` (the story passed its closing point) or `TIMED_OUT`. Closed interactions are remembered by index with their outcome so that the same `Ask` reached again on another path is not reopened.

Done when:
- [JVM] PendingTest: opening, trying, resolving and expiring move through the states; a second blocking interaction while one is open is `ENGINE_INVARIANT`

## P08.02 [U] :engine: Commit: the first pick is final

Depends on: P08.01, P07.15

Files:
- `engine/src/main/kotlin/studio/engine/vm/ResolveCommit.kt`
- `engine/src/test/kotlin/studio/engine/ResolveCommitTest.kt`

For an interaction in `COMMIT` mode, `Choose(i, option)` is settled at once, whatever the option's result tag: apply the option's effects (flags, then meters), close the interaction as `RESOLVED`, run the option's outcome ops in a frame, then continue the main line. There is no confirmation step in the engine and no undo; the UI may ask for a deliberate press on heavy choices, but once the input arrives it is history. An option marked wrong in a commit choice is a real misstep with real consequences, as in the scripts.

Done when:
- [JVM] ResolveCommitTest: in Episode 1 choosing "Seedha dikha do." closes the choice without the ASKED flag and the following ASKED block is skipped; choosing the first option sets ASKED and the block runs

## P08.03 [U] :engine: Retry: wrong picks answer back, the question stays

Depends on: P08.02

Files:
- `engine/src/main/kotlin/studio/engine/vm/ResolveRetry.kt`
- `engine/src/test/kotlin/studio/engine/ResolveRetryTest.kt`

For `RETRY` mode, picking an option whose result is wrong applies that option's effects (this is how a penalty flag such as a slowness marker gets set), runs its outcome ops, marks the option as tried so it cannot be picked again, and leaves the interaction open and blocking. Picking an option that is not wrong resolves the interaction as in commit mode. When every wrong option has been tried, only right options remain and the UI will show them; the engine never auto-resolves. Outcome ops of wrong picks are delivered normally: the character's correction is part of the story.

Done when:
- [JVM] ResolveRetryTest: the first JIRAH of Episode 3 accepts three wrong picks in any order, each setting the penalty flag once and delivering its reply, then resolves on a right pick; a tried option picked again is `ENGINE_INPUT_INVALID`

## P08.04 [S] :engine: The player's line when an option is picked

Depends on: P08.02

Files:
- `engine/src/main/kotlin/studio/engine/vm/PlayerLine.kt`
- `engine/src/test/kotlin/studio/engine/PlayerLineTest.kt`

The compiler already placed the player's bubble at the head of an outcome when the option is something said. For options that are actions (`SayMode.None`), record the act visibly but differently: append a `PlayerAction(label)` item in the current context, which the UI renders as a small right-aligned action line, not as a chat bubble. A title may switch this off (`showActions = false` in the manifest) for a cleaner look. In card presentations inside apps and scenes the action line goes to that context's item list.

Done when:
- [JVM] PlayerLineTest: picking `Open "Yash Bhatia".` yields a `PlayerAction`; picking `Bolo. Kaun tha?` yields a player `Bubble` and no `PlayerAction`; with `showActions = false` the action item is absent

## P08.05 [U] :engine: Proof: showing a pin against a line

Depends on: P08.01, P07.04

Files:
- `engine/src/main/kotlin/studio/engine/vm/ResolveProof.kt`
- `engine/src/test/kotlin/studio/engine/ResolveProofTest.kt`

`Present(interaction, pin)` on a `PROOF` interaction requires that the player holds the pin. If an option lists the pin: a right result applies effects, runs the outcome and resolves the interaction; a near miss runs its outcome, applies only meter effects and leaves the interaction open with no penalty; a wrong result runs its outcome, costs one patience and leaves it open. If no option lists the pin, it is unlisted: the contact answers with a brush-off (next pocket) and, when the title's proof rules say so, it costs one patience. Every presentation is appended to the pin's `usedIn`. A pin already shown in this interaction cannot be shown again. A proof in `COMMIT` mode (the story records whichever pin is shown) differs in three ways: the first listed pin settles it with that option's effects and outcome, whatever its result; an unlisted pin gets a brush-off at no cost; and it cannot be dismissed or exhausted.

Done when:
- [JVM] ResolveProofTest on Episode 1's first proof with the Inspector: P02 resolves with her long reply; P01 is a near miss and patience is unchanged; an unlisted pin gives a brush-off and patience drops by one; presenting a pin not held is `ENGINE_INPUT_INVALID`
- [JVM] on the last proof of Episode 5 (commit mode) each of its three listed pins settles it at once with its own flags, and an unlisted pin leaves it open at no cost

## P08.06 [U] :engine: Patience

Depends on: P08.05

Files:
- `engine/src/main/kotlin/studio/engine/vm/Patience.kt`
- `engine/src/test/kotlin/studio/engine/PatienceTest.kt`

Each contact has a patience counter starting at the title's `ProofRules.patience`. It drops on wrong and (if configured) unlisted pins shown to that contact and never rises within an episode. At zero, the open proof interaction with that contact closes as `EXHAUSTED`: deliver the contact's `exhausted` line (or the lexicon default), emit `Closed`, and continue the main line as if the proof had never been won; later proof moments with the same contact in the same episode open already exhausted and close at once with the same line. Patience resets at the start of each episode when the rules say so. The counter belongs to the contact, not to the interaction, exactly as the script legend says: their patience drops by one.

Done when:
- [JVM] PatienceTest: three wrong pins exhaust the Inspector at patience 3 and the story continues; a second proof with her in the same episode closes immediately; in the next episode her patience is 3 again

## P08.07 [S] :engine: Brush-offs

Depends on: P08.05, P02.07

Files:
- `engine/src/main/kotlin/studio/engine/vm/BrushOff.kt`
- `engine/src/test/kotlin/studio/engine/BrushOffTest.kt`

When a contact is shown an unlisted pin, pick the reply from that contact's `brushOffs` in a fixed rotation that starts at an index chosen by the world's `Rng` forked with the contact id, so two playthroughs with the same save agree and a player does not see the same line twice in a row. With no lines written for the contact, use the lexicon key `proof.brushoff.default`. The reply is delivered as an ordinary bubble from the contact in the interaction's thread. In groups, the brush-off comes from the sender of the anchored message.

Done when:
- [JVM] BrushOffTest: a contact with three lines cycles through all three before repeating; the same seed gives the same first line; a contact with none uses the default key

## P08.08 [S] :engine: Stepping away from a proof

Depends on: P08.05

Files:
- `engine/src/main/kotlin/studio/engine/vm/Dismiss.kt`
- `engine/src/test/kotlin/studio/engine/DismissTest.kt`

A proof is an opportunity, not a wall. `Dismiss(interaction)` on a proof or optional interaction marks it set aside: it stops blocking and the main line continues. It remains open and can be taken up again, with the same anchor, until its closing point, which the compiler set to the next change of context on the main line unless a binding said otherwise; then it closes as `EXPIRED` silently. Dismissing a commit or retry choice, or a proof in commit mode, is not allowed: those are questions the story is waiting on.

Done when:
- [JVM] DismissTest: dismissing the Episode 1 proof with the lights man lets the story continue; presenting the right pin before the context changes still works; after the context changes the same input is `ENGINE_INPUT_INVALID`

## P08.09 [U] :engine: Tools: answering by pointing at something

Depends on: P08.01, P05.12

Files:
- `engine/src/main/kotlin/studio/engine/vm/ResolveTool.kt`
- `engine/src/test/kotlin/studio/engine/ResolveToolTest.kt`

`Submit(interaction, target)` answers a `TOOL` or `ACTION` interaction with a thing on the phone rather than an entry in a list. The engine finds the first option whose target list contains a target equal to the submitted one and treats it as if that option had been picked, under the interaction's commit or retry mode. A target that matches no option is a miss: emit `ToolMiss`, deliver nothing to any thread, change no flag, count it in statistics, and leave the interaction open; a title may cap misses per interaction, after which the option list is offered. `Choose` with an option index remains valid for every interaction, so an unbound or partly bound tool is always answerable.

Done when:
- [JVM] ResolveToolTest with Episode 1 bindings: submitting the vendor-group message of 16.21 to the reason search sets WHY; submitting the voice note commits the wrong option and WHY stays unset; submitting an unrelated message is a miss and nothing changes

## P08.10 [U] :engine: Target equality

Depends on: P08.09

Files:
- `engine/src/main/kotlin/studio/engine/vm/Targets.kt`
- `engine/src/test/kotlin/studio/engine/TargetsTest.kt`

Define when a submitted target equals a declared one, per kind. `Message`: same thread and the delivered item's folded text contains the declared fragment (the player may select the message itself or a player pin made from it). `Pin`: same id. `Hotspot`: same asset and region id. `Time`: the submitted instant or range lies within the declared range, or overlaps it by at least half of the submitted range. `File`, `Thread`, `App`: same id. `Text`: the folded submitted text contains every folded word of the declaration. `Sequence`: same length and pairwise equal in order. Equality is a pure function with a table of tests; it is the piece most likely to be wrong in subtle ways.

Done when:
- [JVM] TargetsTest has at least four cases per kind including the boundaries (a time one minute outside the range, a sequence in the wrong order, a text missing one word)

## P08.11 [S] :engine: Optional interactions resolved by ordinary phone use

Depends on: P08.09

Files:
- `engine/src/main/kotlin/studio/engine/vm/ResolveAct.kt`
- `engine/src/test/kotlin/studio/engine/ResolveActTest.kt`

Some decisions are simply things the player may do on the phone: open an old chat, read a group's info page, uninstall an app. `Act(target)` reports such an act. If an open optional or action interaction has an option with that target, it resolves through that option. If nothing matches, the input has no effect, returns `Ok` with an unchanged world and is not added to the journal, so that ordinary navigation costs nothing and saves stay small. The UI reports acts only for targets that some open interaction lists; the session exposes that small set.

Done when:
- [JVM] ResolveActTest with Episode 1 bindings: `Act(Thread(yash-bhatia))` while "Scroll to his chat?" is open resolves it and offers pin P03; the same act when nothing is open leaves the journal length unchanged

## P08.12 [S] :engine: Dialogs and timed interactions

Depends on: P08.09

Files:
- `engine/src/main/kotlin/studio/engine/vm/ResolveDialog.kt`
- `engine/src/test/kotlin/studio/engine/ResolveDialogTest.kt`

A `DIALOG` interaction (a permission prompt, a system question) resolves by `Choose` like a card; the difference is presentation only. `Timeout(interaction)` is the one way time enters the VM: the director may issue it for an interaction whose binding declares a deadline, and the engine then resolves the interaction through the option marked `onTimeout`, or closes it as `TIMED_OUT` with no effects if none is marked. The VM never measures time itself; a timeout is just another journal entry, so replays stay exact.

Done when:
- [JVM] ResolveDialogTest: Episode 1's "Allow?" resolves either way and both outcomes deliver their text; a fixture interaction with `onTimeout` resolves through that option when `Timeout` is applied and rejects `Timeout` when no deadline was declared

## P08.13 [U] :engine: The ledger page

Depends on: P08.01, P05.16

Files:
- `engine/src/main/kotlin/studio/engine/vm/ResolvePage.kt`
- `engine/src/test/kotlin/studio/engine/ResolvePageTest.kt`

`Fill(page, values)` commits the day page once. Validation: one value per blank; every value is in that page's bank. The engine stores `PageResult(values, correctCount, total)` and emits `PageCommitted`; it does not reveal which blanks were wrong and does not allow a second commit, because the story treats the page as something written down and read by others. The title's unknown token counts as correct only where the script's own answer is that token. After the commit the main line continues. Whether the UI lets the player review before committing is not the engine's concern.

Done when:
- [JVM] ResolvePageTest: Episode 1's page of eight blanks commits with a mixed answer and reports the right count; a value outside the bank or a short list is `ENGINE_INPUT_INVALID`; a second `Fill` is rejected

## P08.14 [S] :engine: Order of effects

Depends on: P08.02, P08.05

Files:
- `engine/src/main/kotlin/studio/engine/vm/Effects.kt`
- `engine/src/test/kotlin/studio/engine/EffectsOrderTest.kt`

Fix one order for everything that happens when an option settles, and test it, so that no two code paths differ: (1) record the attempt; (2) apply flags in written order; (3) apply meter deltas; (4) change patience if due; (5) close the interaction if it resolves; (6) push the outcome frame; (7) run. Emits appear in the same order. A flag set in step 2 is visible to a `JumpUnless` that follows on the main line but outcome ops themselves never branch.

Done when:
- [JVM] EffectsOrderTest asserts the emit order for a resolving right pick, a retry wrong pick and a wrong pin, against three short expected lists

## P08.15 [S] :engine: Player pins as evidence

Depends on: P08.10, P07.04

Files:
- `engine/src/main/kotlin/studio/engine/vm/PlayerPins.kt`
- `engine/src/test/kotlin/studio/engine/PlayerPinsTest.kt`

The bible promises that the player can search the phone and pin any old message. `SavePin(thread, seq)` adds a player pin for a delivered item; `DropPin` removes it. A player pin can be shown in a proof: it counts as the story pin whose bound `source` is that same message when one exists, and otherwise as an unlisted pin. It can be submitted to a tool: it equals a `Message` target for the message it was made from. This makes evidence the player found by their own search work exactly like evidence the story handed over, which is the feeling the game is built on. Limit player pins to 60.

Done when:
- [JVM] PlayerPinsTest: a player pin made from the vendor-group line of 16.21 satisfies the Episode 1 reason search; a player pin made from a story pin's source message wins the proof that story pin would win; the 61st pin is rejected

## P08.16 [S] :engine: Hints as data

Depends on: P08.01

Files:
- `engine/src/main/kotlin/studio/engine/vm/Hints.kt`
- `engine/src/test/kotlin/studio/engine/HintsTest.kt`

An interaction may carry an ordered list of hints from its binding. `Hint(interaction)` reveals the next one: it is recorded in the attempt, counted in statistics and returned in an emit; it changes no story state. When no hints were written, the input returns the lexicon's generic nudge once and then nothing. The engine imposes no cost; a title can read the hint counters in its ending rules later. Hints are never shown unless asked for.

Done when:
- [JVM] HintsTest: two written hints come out in order, a third request returns none, and the hint count in statistics is 2

## P08.17 [U] :testkit: Scenario language for story tests

Depends on: P07.23

Files:
- `testkit/src/main/kotlin/studio/testkit/Scenario.kt`
- `engine/src/test/kotlin/studio/engine/ScenarioTest.kt`

Story-level tests must read like the story. `scenario(title, episode) { ... }` offers: `send()`, `sendAll()` (send until something else is needed), `choose(promptStart, labelStart)`, `present(promptStart, pinId)`, `submit(promptStart, target)`, `fill(answers)` and `fillCorrect()`, `pinIt(id)`, `act(target)`, `dismiss(promptStart)`, then assertions `expectFlags(...)`, `expectNoFlags(...)`, `expectPins(...)`, `expectDelivered(thread, textStart)`, `expectBlockedOn(promptStart)`, `expectEnded()`. Prompts and labels are matched by their start, uniquely, like binding anchors, so tests survive small wording edits and fail loudly when a line disappears.

Done when:
- [JVM] ScenarioTest plays a six-step mini scenario using every verb and assertion; an ambiguous `choose("Reply", ...)` fails with both candidate lines listed

## P08.18 [U] :engine: Episode 1: twelve named routes

Depends on: P08.17, P08.11, P08.13, P06.09

Files:
- `engine/src/test/kotlin/studio/engine/TareekhE1RoutesTest.kt`

Write twelve scenarios through Episode 1 that together take every branch block both ways, and assert flags and deliveries for each: (1) best route: ASKED, LATA, RIG, WHY, SCREW, GUARD, BLESSED, WENT; (2) console missed: no RIG, no WHY, the cue stays hers; (3) console guarded but reason missed, then the second chance taken: RIG then WHY; (4) second chance refused: RIG without WHY; (5) showed the father first: no ASKED and the proof block skipped; (6) stay versus leave: STAY, and no ride-share items; (7) LEAVE with the ride items delivered; (8) stopped her statement: the meter falls by one; (9) did not go to her: no WENT and no line about the cap; (10) the old chat never opened: P03 absent and the father's proof cannot be won; (11) every proof answered with an unlisted pin until patience runs out; (12) the ledger page filled entirely with the unknown token. Assert in each that the episode ends on the lock screen with the Inspector's summons.

Done when:
- [JVM] TareekhE1RoutesTest: 12 of 12 scenarios pass; together they execute both sides of all 9 branch blocks of Episode 1 (asserted by a coverage counter in the test)

## P08.19 [S] :engine: Episodes 2 to 6: two routes each

Depends on: P08.18

Files:
- `engine/src/test/kotlin/studio/engine/TareekhSmokeRoutesTest.kt`

For each of Episodes 2 to 6, starting from the best-route result of the episode before, play two routes without bindings: first-right, and wrong-first (at every choice pick every wrong option before a right one; at every proof show one unlisted pin, then the wrong pins, then a right one). Assert only what must hold for any route: status `ENDED`, no fault, no invariant violation, the ending lock delivered, and that the wrong-first route delivered strictly more items than the first-right route in every episode that has a retry choice. These are smoke tests of the engine on real, unbound content.

Done when:
- [JVM] TareekhSmokeRoutesTest: 10 of 10 routes end cleanly; item counts recorded in the ledger

## P08.20 [U] :engine: Mutation check: the tests must be able to fail

Depends on: P08.18, P08.19

Files:
- `engine/src/test/kotlin/studio/engine/RuleMutationTest.kt`

Prove that the scenario suites protect the rules that matter. The engine's resolve logic takes the mode from the pack; this test rewrites packs in memory to flip one rule at a time and asserts that at least one Episode 1 scenario fails each time: every `RETRY` turned into `COMMIT`; every `COMMIT` into `RETRY`; near misses made to cost patience; unlisted pins made free; flags of wrong retry picks dropped. A flip that no scenario notices is a hole in the tests and must be closed by adding a scenario, not by deleting the flip.

Done when:
- [JVM] RuleMutationTest: 5 of 5 mutations are detected, each by at least one named scenario

## P08.21 [S] :engine: Interaction view for the UI

Depends on: P08.01, P08.09

Files:
- `engine/src/main/kotlin/studio/engine/query/InteractionView.kt`
- `engine/src/test/kotlin/studio/engine/InteractionViewTest.kt`

The UI needs a ready-made, spoiler-free description of what is open. `InteractionView` gives: presentation, tool kind, prompt, the options that may be shown (label, whether already tried; never the result tag), the anchor resolved to a concrete delivered item when it is a proof, patience left for the contact, whether it can be dismissed, the hint count, and the set of targets that would be accepted as an act (for P08.11). Result tags, flags and outcomes are never exposed through any query type: a UI bug must not be able to reveal the right answer.

Contract:
```kotlin
data class InteractionView(val index: Int, val present: Present, val tool: String?, val prompt: String, val options: List<OptionView>, val anchor: AnchorView?, val patienceLeft: Int?, val dismissible: Boolean)
```

Done when:
- [JVM] InteractionViewTest: the view of Episode 1's first proof points at the Inspector's line "Abhi tak nahi maange." by thread and `seq`; no property of the view or its children is named or typed so as to carry a result (checked by reflection over the class in the test)

## P08.22 [S] :engine: Closing points and expiry

Depends on: P08.08, P08.11

Files:
- `engine/src/main/kotlin/studio/engine/vm/Expiry.kt`
- `engine/src/test/kotlin/studio/engine/ExpiryTest.kt`

Optional interactions, set-aside proofs and pin offers must not linger into scenes where they make no sense. Each has a `closesAt` op index from the compiler. When the main-line `pc` reaches it, the engine closes the item as `EXPIRED`, emits `Closed`, and for a pin offer removes the offer. Expiry is evaluated at the start of each `run`, before executing the op at `pc`, so that it is deterministic and independent of what the UI is showing.

Done when:
- [JVM] ExpiryTest: an optional interaction open across three ops expires exactly when `pc` reaches its closing index; its emit precedes the emits of the op at that index

## P08.23 [S] :engine: Analytics-ready interaction records

Depends on: P07.22, P08.14

Files:
- `engine/src/main/kotlin/studio/engine/world/Attempts.kt`
- `engine/src/test/kotlin/studio/engine/AttemptsTest.kt`

Keep, per interaction index, a compact record of how it went: presentation, how it closed, number of tries, which option settled it, pins shown in order, hints taken. The list of records for an episode is part of its `EpisodeResult`. Nothing here leaves the device in Book 1; the records exist so that the owner's playtest export (P25.22) and later analytics can show where players stumble, without the engine having to be changed again.

Done when:
- [JVM] AttemptsTest: after the best route of Episode 1 there are 18 records, one per choice, each with a settling option and a closing state

## P08.24 [U] :engine: API freeze, version 0

Depends on: P08.21, P08.23

Files:
- `engine/api/engine.api`
- `docs/engine-api.md`

Review every public declaration of `studio.engine.world`, `vm` and `query` and reduce the surface: make internal whatever only the engine uses; remove anything unused; check that no public type exposes a mutable collection or a result tag. Write `docs/engine-api.md`: one line per public type saying what it is for. From now on a change to this dump needs a sentence of justification in the commit message, and a removal or signature change needs an ADR.

Done when:
- [BUILD] `:engine:apiDump` committed; `apiCheck` in gate
- [DOC] every public type in the dump has a line in `docs/engine-api.md` (a test compares the two lists)

## P08.25 [S] :engine: Phase 08 gate

Depends on: P08.20, P08.24

Files:
- `docs/book1/phase-08-report.md`
- `docs/ledger.csv`

Report: the twelve Episode 1 routes with their final flags; the ten smoke routes with item counts; the five mutations and which scenario caught each; coverage of `:engine`; the number of choices per presentation and resolve mode actually exercised by tests (every combination that occurs in Episodes 1 to 6 must have been executed at least once). List any place where the engine's rule produced an experience that reads oddly against the script, with episode and line, as questions for the writer.

Done when:
- [BUILD] `gate` green
- [DOC] report lists the exercised combinations and the open questions for the writer
