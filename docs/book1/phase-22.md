# Phase 22: Tools II: compare, cross-examine, the day page, rule cards

**Goal.** Finish the detective's kit. Compare: lay one picture over another and touch what moved, or choose the paper that matches. Cross-examine: pick the claim to break and the evidence to break it with, or build a case in order. The day page: write down what you now know, once, in ink. Rule cards: small things a mentor says that the player keeps. Then play Episode 1 from its first notification to its last lock-screen line through nothing but the real interface.

**After this phase.** Episode 1 of Tareekh is complete in the app. The two stage photographs slide over each other and a tap on one of four changed places sends the constable there. The day page fills from a word bank and is committed once. Rule cards are earned and kept. The cross-examination board works on the mini title and waits for Tareekh's Episode 3.

**Exit gate**

- UI end-to-end: Episode 1 plays from cold open to its ending lock-screen line on three routes with world hashes equal to their engine-only twins
- Compare: each of four regions submits its own target, a tap elsewhere is a miss, and dragging the divider recomposes nothing (counter)
- The day page commits exactly once and no state reachable from the UI tells which blanks were right (reflection test)
- Cross board on mini: a claim with evidence and an ordered sequence both resolve to the expected options
- Goldens match
- Divider drag holds frame time on device (pending-device)

**Reads.** Part 7.7 (tools), Part 7.8 (ledger lines), Part 4.8 (surfaces), docs/bindings.md, Law 3, Law 9

## P22.01 [U] :script:model: Two target forms an argument needs

Depends on: P21.25, P08.10, P06.03

Files:
- `script/model/src/main/kotlin/studio/script/model/ir/ArgumentTargets.kt`
- `engine/src/main/kotlin/studio/engine/vm/Targets.kt`
- `script/compiler/src/main/kotlin/studio/script/compiler/bind/TargetBinding.kt`
- `engine/src/test/kotlin/studio/engine/vm/ArgumentTargetsTest.kt`

Add two forms to the sealed `Target` family and to the binding syntax. `against(claim, target)`: this evidence, used against that claim; equal when the claim ids match and the inner targets are equal by their own rule. An open sequence, written `sequence(a, b, *)`: equal to any submitted sequence that begins with the listed targets in order, so a writer can say "anything that starts with the wrong paper". A closed sequence keeps its exact-length rule. The pack format gains the two forms under a new minor pack version; packs without them are unchanged byte for byte. No other target kind changes.

Contract:
```kotlin
data class Against(val claim: ClaimId, val target: Target) : Target ; data class Sequence(val items: List<Target>, val openTail: Boolean = false) : Target
```

Done when:
- [JVM] ArgumentTargetsTest: `against` equal and unequal by claim and by inner target; open sequence matches three longer submissions and rejects a wrong first item; closed sequence still rejects a longer one; Tareekh Episode 1's pack bytes are unchanged

## P22.02 [U] :surfaces: The compare surface: one picture over another

Depends on: P22.01, P19.05, P19.07

Files:
- `surfaces/src/main/kotlin/studio/surfaces/compare/CompareSurface.kt`
- `surfaces/src/main/kotlin/studio/surfaces/compare/CompareState.kt`
- `surfaces/src/test/kotlin/studio/surfaces/CompareStateTest.kt`
- `surfaces/src/test/kotlin/studio/surfaces/CompareShotsTest.kt`

Registered for kind `compare`. In its overlay form two images of the same aspect ratio are drawn in the same frame, the later one above. A vertical divider with a round handle splits the frame: left of it the earlier image shows through, right of it the later. Dragging the handle wipes between them. Pressing and holding the "earlier" button under the frame swaps the whole frame to the earlier image for as long as it is held, which lets the eye catch what jumps. Both images share one `ZoomState`, so pinch and pan move them together. The divider offset is read only in the draw phase through a clip, so a drag redraws and recomposes nothing. Captions under the frame give each image's time from its metadata.

Done when:
- [JVM] CompareStateTest: divider clamps to the frame; zoom and pan apply to both layers; sixty divider moves cause zero recompositions
- [SHOT] `CompareShots`: divider at 25, 50 and 75 percent; held on earlier; zoomed 2 times; both themes

## P22.03 [U] :surfaces: Touching what changed

Depends on: P22.02, P21.06

Files:
- `surfaces/src/main/kotlin/studio/surfaces/compare/CompareAnswer.kt`
- `surfaces/src/test/kotlin/studio/surfaces/CompareAnswerTest.kt`

A tap on the frame drops a small ring at that point on the image (it stays under zoom and pan) and raises the answer bar of P21.06: "Answer with this spot?". Confirming submits `hotspot(asset, region)` for the region under the ring on the image the question names, using the hit-testing of P19.07; a ring on no region submits nothing to the engine and shows the tool's miss line for two seconds. Regions are never drawn, never highlighted on approach and never counted on screen. In commit mode the confirmation is the only guard between a careless tap and a wrong decision, so the bar needs a deliberate press and cannot be confirmed by a second tap on the picture.

Done when:
- [JVM] CompareAnswerTest with the mini pair: a ring inside each region submits that region after confirm; a ring outside all regions sends nothing; tapping the picture twice never submits

## P22.04 [S] :surfaces: Compare by choosing the second thing

Depends on: P22.02, P21.09

Files:
- `surfaces/src/main/kotlin/studio/surfaces/compare/ComparePick.kt`
- `surfaces/src/test/kotlin/studio/surfaces/ComparePickTest.kt`
- `surfaces/src/test/kotlin/studio/surfaces/ComparePickShotsTest.kt`

The second form of compare: one reference is given (a document, a pin, a photograph) and the player must choose what to lay beside it. The surface shows the reference on the left half, or on top in portrait, and an empty slot labelled from the lexicon. Tapping the slot opens a chooser over the files app and the evidence board, filtered to the kinds the binding allows; nothing in the chooser marks the candidates the writer listed, so every file of that kind is offered. Once chosen, both are shown together and the answer bar asks for confirmation, submitting `file(id)` or `pin(id)`. The player can swap the choice freely before confirming.

Done when:
- [JVM] ComparePickTest: choosing a listed file and confirming submits its target; an unlisted file submits and is a miss in the engine; swapping before confirm sends nothing
- [SHOT] `ComparePickShots`: empty slot; two typed pages together

## P22.05 [S] :surfaces: Two papers, side by side

Depends on: P22.04, P19.14

Files:
- `surfaces/src/main/kotlin/studio/surfaces/compare/DocPair.kt`
- `surfaces/src/test/kotlin/studio/surfaces/DocPairShotsTest.kt`

When both sides are typed pages, draw them with `TypedPage` at the same scale, top-aligned, with scrolling linked so that the same line number stays level on both. A "details" toggle shows each document's file information (the fields the binding supplies, such as page size, margins, typeface and numbering style) in two aligned columns under the pages. Nothing is highlighted as matching or differing; margins and numbering are visible because the pages are drawn truthfully from their templates. On narrow screens the pages are shown one above the other with a small swap control.

Done when:
- [SHOT] `DocPairShots`: two templates side by side with details open; the stacked narrow layout

## P22.06 [S] :script:compiler: Binding a compare question

Depends on: P22.01, P06.05

Files:
- `script/compiler/src/main/kotlin/studio/script/compiler/bind/CompareBinding.kt`
- `script/compiler/src/test/kotlin/studio/script/compiler/CompareBindingTest.kt`

Extend choice bindings for tool kind `compare` with `form = "overlay"` (fields `earlier`, `later`, `tapOn`) or `form = "pick"` (fields `reference`, `kinds`). Validate: overlay images exist, share an aspect ratio and the tapped image declares at least as many regions as the choice has bound options; every `hotspot` target names a region of the tapped image; in pick form every target is a file or a pin of an allowed kind. A compare choice with no `form` stays in option-list form and is counted in the coverage report as unbound.

Done when:
- [JVM] CompareBindingTest: Episode 1's stage question binds in overlay form with four hotspot targets on the later photograph; a hotspot on the other image is `BIND_COMPARE_WRONG_IMAGE`; mismatched aspect ratios are `BIND_COMPARE_ASPECT`

## P22.07 [S] :surfaces: Comparing before the art exists

Depends on: P22.03, P19.03

Files:
- `surfaces/src/main/kotlin/studio/surfaces/compare/ComparePlaceholder.kt`
- `surfaces/src/test/kotlin/studio/surfaces/ComparePlaceholderTest.kt`

Two placeholder cards cannot be compared by eye. In a development pack whose compare images are placeholders, draw each declared region on the tapped image's placeholder as a faint outlined shape with its binding label, and leave the other placeholder plain. This makes the question playable by testers and makes region geometry reviewable. The outlines are composed only when the pack is a development pack and the build is debuggable; with either condition false the surface falls back to the option list, because a compare without pictures would be a guessing game.

Done when:
- [JVM] ComparePlaceholderTest: outlines exist in a development pack on a debuggable build; with the flag off the surface shows the option list and no region label is composed

## P22.08 [U] :surfaces: The cross-examination board

Depends on: P22.01, P14.04

Files:
- `surfaces/src/main/kotlin/studio/surfaces/cross/CrossSurface.kt`
- `surfaces/src/main/kotlin/studio/surfaces/cross/CrossState.kt`
- `surfaces/src/test/kotlin/studio/surfaces/CrossStateTest.kt`
- `surfaces/src/test/kotlin/studio/surfaces/CrossShotsTest.kt`

Registered for kind `cross`. The board has up to three parts, shown as the binding requires. Claims: the other side's statements as numbered cards, one selectable at a time; a question with a single claim shows it already selected. Evidence: one slot, or an ordered row of slots when the answer is a sequence. A commit button labelled from the lexicon, enabled only when the required parts are filled. Submitting sends `against(claim, target)`, a bare target when there are no claims, or `sequence(...)` in slot order. The engine's reply plays in the question's own conversation, and in retry mode the board returns with its contents kept so the player changes one thing rather than starting again. Without a binding the surface is the option list.

Done when:
- [JVM] CrossStateTest: the button is disabled until claim and evidence are set; submit builds the three target shapes for the three forms; a retry keeps the board contents
- [SHOT] `CrossShots`: three claims with one selected and evidence attached; single-claim form; three ordered slots with two filled

## P22.09 [U] :surfaces: Evidence comes from the whole phone

Depends on: P22.08, P21.06, P21.17

Files:
- `surfaces/src/main/kotlin/studio/surfaces/cross/EvidenceGather.kt`
- `surfaces/src/test/kotlin/studio/surfaces/EvidenceGatherTest.kt`

The evidence slot's "find" action folds the board down to the question bar and lets the player roam. While the board is waiting, every answerable item on the phone (a message, a photograph, a pin, a file, a log row, a whole conversation from the list) offers "Use in argument" in place of "Use as answer"; choosing it returns to the board with that item in the waiting slot as a compact chip showing what it is and where it came from. Pins can also be added straight from the evidence picker. Nothing is submitted until the board's own button is pressed, so collecting is free and reversible.

Done when:
- [JVM] EvidenceGatherTest: picking a message in another conversation returns to the board with one chip and zero inputs sent to the engine; a whole conversation can be attached from the list; removing a chip empties the slot

## P22.10 [S] :surfaces: Putting things in order

Depends on: P22.08

Files:
- `surfaces/src/main/kotlin/studio/surfaces/cross/OrderRow.kt`
- `surfaces/src/test/kotlin/studio/surfaces/OrderRowTest.kt`

The sequence form shows numbered slots. A chip is dragged to reorder with the others sliding aside (the `settle` spring), or moved with "earlier" and "later" actions for accessibility; a chip dragged out of the row is removed. The number of slots is the longest sequence any option declares, and the player may commit with fewer filled when a shorter sequence is declared by some option, because leaving something out can be the decision. The row never shows which positions are right.

Done when:
- [JVM] OrderRowTest: reorder by drag and by actions gives the same list; commit is allowed at each declared length and at no other; removing the middle chip closes the gap

## P22.11 [S] :script:compiler: Binding a cross-examination

Depends on: P22.01, P06.03

Files:
- `script/compiler/src/main/kotlin/studio/script/compiler/bind/CrossBinding.kt`
- `script/compiler/src/test/kotlin/studio/script/compiler/CrossBindingTest.kt`

Extend choice bindings for tool kind `cross`: `[[claim]]` entries with an id and the claim's wording, which must be given by the writer either as `from = message(...)` or `from = text("...")` quoting words that occur in the episode's script; the compiler rejects wording it cannot find, so a builder cannot invent a claim. Options bind to `against(claim, target)`, bare targets or sequences. Validate that every claim id used exists, that sequences have at least two items, and that an open sequence is not shadowed by an earlier option that would always match first.

Done when:
- [JVM] CrossBindingTest on mini: three claims quoted from its script bind; a claim whose words are not in the script is `BIND_CLAIM_NOT_IN_SCRIPT`; an option made unreachable by an earlier open sequence is `BIND_SEQUENCE_SHADOWED`

## P22.12 [S] titles: The mini title exercises every form

Depends on: P22.06, P22.11, P03.03

Files:
- `titles/_fixtures/mini/seasons/s1/e1.bind.toml`
- `surfaces/src/test/kotlin/studio/surfaces/MiniToolsTest.kt`

Bind the mini title's two remaining tool questions so each new form is exercised by a story that is not Tareekh: its `DIFF` question in overlay form using the two fixture images of P19.25, and its `CROSS` question with claims and an ordered answer. If the mini script lacks an ordered question, add one to the mini script under the rules of P03.03 and re-verify it with the reference parser. Drive both through their surfaces to every option and to a miss.

Done when:
- [JVM] MiniToolsTest: every option of both questions is reached through the surface; one miss each leaves the journal unchanged; mini's tool coverage is 100 percent

## P22.13 [U] :apps:ledger: The notebook app and its day page

Depends on: P13.04, P12.03, P08.13

Files:
- `apps/ledger/src/main/kotlin/studio/apps/ledger/LedgerPlugin.kt`
- `apps/ledger/src/main/kotlin/studio/apps/ledger/page/DayPage.kt`
- `apps/ledger/src/main/kotlin/studio/apps/ledger/page/PageLayout.kt`
- `apps/ledger/src/test/kotlin/studio/apps/ledger/PageLayoutTest.kt`
- `apps/ledger/src/test/kotlin/studio/apps/ledger/DayPageShotsTest.kt`

`LedgerPlugin` implements `AppPlugin` for kind `ledger`; its name and icon come from the title. The day page is ruled paper with the story date at the top and the writer's lines set in the serif italic role with blanks in place of the bracketed answers. Every blank on a page is drawn at one width, that of the longest entry in the page's bank, so the size of a gap says nothing about its answer. Lines wrap by a layout computed once per width: text runs and blanks are placed as inline boxes, and a blank never splits across lines. When the engine reports `NeedsPage` the app's icon is badged and the page opens when the player enters the app, or at once if the context is already the notebook.

Done when:
- [JVM] PageLayoutTest: Episode 1's line of eight blanks lays out at three widths with all blanks equal in width and none split
- [SHOT] `DayPageShots`: empty page, half filled, full; `PhoneSmall` at font scale 1.3

## P22.14 [U] :apps:ledger: Filling a blank

Depends on: P22.13

Files:
- `apps/ledger/src/main/kotlin/studio/apps/ledger/page/WordBank.kt`
- `apps/ledger/src/main/kotlin/studio/apps/ledger/page/FillState.kt`
- `apps/ledger/src/test/kotlin/studio/apps/ledger/FillStateTest.kt`
- `apps/ledger/src/test/kotlin/studio/apps/ledger/WordBankShotsTest.kt`

The word bank sits under the page as wrapping chips in the bank's seeded order. Tap a blank to select it, then a chip to write it in; or drag a chip onto a blank. A chip is never used up, because the same answer may belong in two blanks and a shrinking bank would give answers away. The title's unknown token is always the last chip and is drawn like the others. A filled blank can be tapped to clear or overwritten. Written words appear in the handwriting role with a short ink-in animation. `FillState` is a plain list of nullable values and lives in view state so that a half-filled page survives leaving the app and process death.

Done when:
- [JVM] FillStateTest: fill, overwrite, clear; the same chip fills two blanks; state survives a save and restore of view state
- [SHOT] `WordBankShots`: a bank of 14 chips wrapped on a small screen with one blank selected

## P22.15 [U] :apps:ledger: Signing the page

Depends on: P22.14

Files:
- `apps/ledger/src/main/kotlin/studio/apps/ledger/page/CommitPage.kt`
- `apps/ledger/src/test/kotlin/studio/apps/ledger/CommitPageTest.kt`

The page is committed once. When every blank holds a value, a "close the day" control from the lexicon appears at the foot of the page and needs a 600 ms hold, like a heavy choice. On commit: `Fill(page, values)` is sent, the ink darkens, the bank slides away, the page becomes read-only and the ledger's synced event from the script is shown as a small line under it when the director reveals it. Nothing is marked right or wrong, no score is shown, and `PageResult.correctCount` is not exposed by any selector the UI can reach; what the page was worth is for the story to show later. An incomplete page cannot be committed; the unknown token is how the player says "I do not know".

Done when:
- [JVM] CommitPageTest: commit is impossible with an empty blank; one `Fill` is sent; a second hold sends nothing
- [JVM] a reflection walk from the ledger selectors finds no path to `correctCount`

## P22.16 [S] :apps:ledger: Earlier pages

Depends on: P22.15, P10.16

Files:
- `apps/ledger/src/main/kotlin/studio/apps/ledger/book/Notebook.kt`
- `apps/ledger/src/test/kotlin/studio/apps/ledger/NotebookShotsTest.kt`

The app's home is the notebook: committed pages newest first as a vertical stack of paper edges with their dates, each opening read-only with the player's own answers as written. An episode without a page leaves no gap marker. Pages from finished episodes come from history. A page can be saved to evidence as a whole (a player pin), and its lines are searchable through the index like any revealed text. There is no editing of a past page and no indication of how it scored.

Done when:
- [SHOT] `NotebookShots`: three past pages and today's open page; a past page opened read-only

## P22.17 [S] :apps:ledger: A question asked on the page

Depends on: P22.13, P20.01

Files:
- `apps/ledger/src/main/kotlin/studio/apps/ledger/page/PageChoice.kt`
- `apps/ledger/src/test/kotlin/studio/apps/ledger/PageChoiceTest.kt`

Some choices happen in the notebook's context after the page. Present such a choice inline at the foot of the page as a card with the prompt and options in the handwriting-neutral body style, using the decision sheet's logic but not its sheet, so the player decides while looking at what they wrote. The outcome's narration appears under the card. In retry mode a tried option is struck through in place.

Done when:
- [JVM] PageChoiceTest: Episode 3's choice at script line 172 is presented in the notebook with its options and resolves through `Choose`; nothing opens as a bottom sheet

## P22.18 [S] :ui:phone: Earning a card

Depends on: P17.11, P12.06

Files:
- `ui/phone/src/main/kotlin/studio/ui/phone/cards/CardMoment.kt`
- `ui/phone/src/main/kotlin/studio/ui/phone/cards/CardShelf.kt`
- `ui/phone/src/test/kotlin/studio/ui/phone/CardMomentTest.kt`
- `ui/phone/src/test/kotlin/studio/ui/phone/CardShotsTest.kt`

A card-series event is a small reward and a tool for later thought. When one is revealed in the open conversation it appears as a card-shaped row (series name and number from the title, the text in quotes as written) that flips in once with the `ui.card` cue and the `confirm` haptic; revealed elsewhere, it arrives as a notice. `CardShelf` is a composable any app can embed: all earned cards of a series in number order, unearned numbers not shown at all (the player must not learn how many exist). The notebook embeds the shelf as its second tab; a title without a notebook can place it in another app through its phone profile.

Done when:
- [JVM] CardMomentTest: Episode 1's second card flips once and is on the shelf; a restore does not replay the flip; the shelf shows two cards and no empty places
- [SHOT] `CardShots`: the row in a conversation; a shelf of seven

## P22.19 [S] :surfaces: Showing a gesture once

Depends on: P22.02, P22.08, P21.04

Files:
- `surfaces/src/main/kotlin/studio/surfaces/coach/GestureCoach.kt`
- `surfaces/src/test/kotlin/studio/surfaces/GestureCoachTest.kt`

The first time each tool surface opens in a title, play a wordless demonstration over it: a translucent fingertip performs the surface's main gesture once (dragging the divider, placing a ring, dragging a chip into a slot, typing in the search field) in about 1.2 seconds, then fades. It demonstrates the gesture only, on neutral positions that are not derived from any target. It is shown once per surface kind per title, recorded in view state, skipped under reduce motion (a one-line caption is shown instead) and can be turned off by the title.

Done when:
- [JVM] GestureCoachTest: shown on the first open and not the second; positions do not change when the bound regions change; reduce motion shows the caption

## P22.20 [S] :surfaces: Misses, limits and the way back to the list

Depends on: P22.03, P22.08, P21.08

Files:
- `surfaces/src/main/kotlin/studio/surfaces/tool/MissPolicy.kt`
- `surfaces/src/test/kotlin/studio/surfaces/MissPolicyTest.kt`

One policy for every tool surface, read from the title with a per-choice override: the miss line shown for each kind, how many misses before "Show options" is offered (default 3 for compare and cross, as for search), and whether a miss costs anything (default nothing). After the limit the question bar gains the options entry with a soft pulse, and the surface stays usable. Record misses per interaction in statistics so a writer can see which questions players cannot find the answer to by pointing.

Done when:
- [JVM] MissPolicyTest: the options entry appears after the third miss for compare and cross; the per-choice override of 1 is honoured; statistics hold the miss count

## P22.21 [U] :surfaces: Episode 1, first notification to last line

Depends on: P22.06, P22.13, P22.15, P22.18, P21.22, P15.07

Files:
- `surfaces/src/test/kotlin/studio/surfaces/E1FullUiTest.kt`

The whole episode through the interface, no engine shortcuts, in virtual time. Route A (scenario 1 of P08.18): every right answer; compare solved by ringing the console panel region; the day page filled with the script's own answers; ends on the lock-screen line. Route B (scenario 2): a different region is chosen and confirmed, the reason search never opens, and the cue block that follows is the other one. Route C (scenario 3): console guarded, the reason search answered with the voice note, the second chance taken in the conversation. On each route assert flags, pins held, cards earned, the page committed, the episode-end state, and the world hash against the engine-only twin; assert no surface or sheet is left open at the end.

Done when:
- [JVM] E1FullUiTest: three routes pass with matching hashes; counts of inputs by kind per route recorded in the ledger

## P22.22 [S] :surfaces: Goldens for the kit's second half

Depends on: P22.02, P22.04, P22.08, P22.13, P22.18

Files:
- `surfaces/src/test/kotlin/studio/surfaces/ToolsTwoShotsTest.kt`

Full-screen goldens: the compare surface over the Inspector's conversation with the question bar; the answer bar over a placed ring; the pick form with two pages; the cross board in its three forms on the mini title; the day page empty, filled and signed; the notebook; a card earned; `PhoneTall` in both themes and `PhoneSmall` at font scale 1.3 for compare, the board and the page.

Done when:
- [SHOT] `ToolsTwoShots` verifies its goldens; count recorded

## P22.23 [S] :surfaces: The second half for screen readers

Depends on: P22.03, P22.08, P22.14, P19.23

Files:
- `surfaces/src/main/kotlin/studio/surfaces/ToolsTwoA11y.kt`
- `surfaces/src/test/kotlin/studio/surfaces/ToolsTwoA11yTest.kt`

Compare cannot depend on sight alone: the frame exposes "Describe earlier" and "Describe later" (the images' alt texts) and a list "Places you can choose" built from the tapped image's region `altLabel`s plus an entry for "somewhere else"; choosing an entry is the same as placing a ring there and still needs the confirmation. The cross board's claims are a radio group, slots are a list with move actions, and the commit button reads what will be submitted. Each blank on the day page is a button announcing its position in the sentence and its current word; activating it opens the bank as a list.

Done when:
- [JVM] ToolsTwoA11yTest: the compare question, a sequence answer and a full day page are each completed using semantics actions only

## P22.24 [S] :benchmark: The divider on a device

Depends on: P22.02, P17.21

Files:
- `benchmark/src/androidTest/kotlin/studio/benchmark/CompareBenchmark.kt`
- `tools/device/bench-compare.sh`

A macrobenchmark on the mini title's compare question with two 1600 by 1200 images: open the surface, drag the divider across and back five times, pinch to 2.5 times, pan, hold "earlier" twice. Budgets: no frame over budget on the reference device at its native refresh rate, at most two on the floor device; image memory for the surface at or under two decoded frames at window size.

Done when:
- [BUILD] the benchmark compiles
- [DEV] frame timing and memory recorded against budget (pending-device)

## P22.25 [S] :surfaces: Phase 22 gate

Depends on: P22.21, P22.22, P22.23

Files:
- `docs/book1/phase-22-report.md`
- `docs/ledger.csv`

Report: the three full-episode routes with hashes and input counts; binding coverage of Episode 1 (every tool and proof bound) and of Episodes 2 to 6 (unbound, playable by option list, bound in Book 2); goldens count; the reflection results for the day page. List for the owner what Episode 1 now needs from people rather than from code: the six photographs and one voice note from the briefs, and any wording he wants for the lexicon keys that still carry neutral defaults.

Done when:
- [BUILD] `gate` green
- [DEV] divider benchmark (pending-device)
- [DOC] report with figures and the list
