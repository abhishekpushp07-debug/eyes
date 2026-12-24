# Phase 20: Choices, pins and proof: the core loop

**Goal.** This is the game. A piece of evidence drops; the player keeps it; someone lies; the player swipes on the lie and shows the right thing; the liar breaks, or does not. Build the decision sheet that makes every unbound choice playable, the evidence app, and the swipe-and-attach flow with its consequences, so that being right feels earned and being wrong costs something.

**After this phase.** Episode 1 is playable through its two proof moments and every card-style choice: pins drop into an evidence dock, the evidence app shows them, a swipe on the Inspector's line opens the evidence picker, the right pin makes her answer, a near miss gets a shrug, and a wrong one visibly costs her patience.

**Exit gate**

- UI end-to-end: Episode 1's first proof resolves three ways through the interface (right pin, near miss, unlisted pin) with the engine results the script specifies
- Every choice of Episodes 1 to 6 is answerable through the decision sheet with no binding (smoke test over all 90)
- Evidence picker with 60 pins opens within one frame of composition budget on the JVM proxy and within 100 ms on device (pending-device)
- Option results are never exposed to the UI layer (reflection test from P08.21 extended to surfaces)
- All goldens match

**Reads.** Part 7.7 (presentation, resolve), Part 4.6 (pending), Part 4.8 (surfaces), docs/design.md

## P20.01 [U] :surfaces: The decision sheet

Depends on: P19.25, P14.04

Files:
- `surfaces/src/main/kotlin/studio/surfaces/card/DecisionSheet.kt`
- `surfaces/src/main/kotlin/studio/surfaces/CardSurface.kt`
- `surfaces/src/test/kotlin/studio/surfaces/DecisionSheetTest.kt`
- `surfaces/src/test/kotlin/studio/surfaces/DecisionSheetShotsTest.kt`

The universal fallback surface, registered for kind `card`: a bottom sheet (or full screen in a scene) with the prompt in header style and the options as `OptionChip` rows in script order. It serves any interaction: an unbound tool, a card choice, and any proof or reply when the player asks for the option list. Commit mode: one tap sends `Choose`, the sheet closes, the outcome plays where it belongs. Retry mode: a wrong pick closes the sheet, the outcome plays, then the sheet returns with that option disabled and a one-line reminder of the prompt. The sheet never shows which options are right; it cannot, because the view model does not carry that. A prompt that begins with a tool keyword has the keyword removed and shown as a small label.

Done when:
- [SHOT] `DecisionSheetShots`: two, three and four options; long prompt; retry with one tried; scene style; both themes
- [JVM] DecisionSheetTest: commit sends one `Choose` and closes; retry reopens with the tried option disabled

## P20.02 [S] :surfaces: Where an outcome plays

Depends on: P20.01

Files:
- `surfaces/src/main/kotlin/studio/surfaces/card/OutcomeRouting.kt`
- `surfaces/src/test/kotlin/studio/surfaces/OutcomeRoutingTest.kt`

After a choice made on a sheet, the player must see the consequence. Rule: when the interaction's context is a thread, close the sheet and focus that thread so messages and narration arrive there; when it is an app, show the outcome as narration rows on that app's main screen; when it is a scene, the outcome's beats continue in the scene layer. If the sheet was opened from somewhere else (the player wandered), route to the interaction's context first. A retry sheet reappears only after the director has finished revealing the wrong pick's outcome.

Done when:
- [JVM] OutcomeRoutingTest: the three contexts route as stated; a retry sheet reopens after the last outcome item is revealed in virtual time

## P20.03 [S] :surfaces: Weighty choices

Depends on: P20.01, P06.02

Files:
- `surfaces/src/main/kotlin/studio/surfaces/card/HeavyChoice.kt`
- `surfaces/src/test/kotlin/studio/surfaces/HeavyChoiceTest.kt`

A binding can mark a choice `weight = "heavy"`. For such a choice each option requires a deliberate press: holding for 600 ms fills a ring around the option's leading mark with a rising haptic, and releasing early cancels. Nothing asks "are you sure?": the hold is the confirmation and it keeps the player inside the moment. With accessibility services active or reduce motion on, the hold is replaced by a second tap on a "confirm" button that appears beside the chosen option. Ordinary choices remain a single tap.

Done when:
- [JVM] HeavyChoiceTest: a 300 ms press sends nothing; a 600 ms press sends once; the accessible path needs two taps

## P20.04 [U] :apps:evidence: A pin arrives

Depends on: P19.04, P12.06, P14.03

Files:
- `apps/evidence/src/main/kotlin/studio/apps/evidence/drop/PinDrop.kt`
- `apps/evidence/src/main/kotlin/studio/apps/evidence/drop/EvidenceDock.kt`
- `apps/evidence/src/test/kotlin/studio/apps/evidence/PinDropTest.kt`
- `apps/evidence/src/test/kotlin/studio/apps/evidence/PinDropShotsTest.kt`

When the engine grants a pin, the player must feel they now own something. The `PinDropRow` in the conversation shows a compact pin card that appears with the `pinDrop` motion: it lifts from its source (the message, photograph or page it came from, when on screen), travels along a short arc to the evidence dock at the edge of the screen, and the dock's count ticks up with the `confirm` haptic and `ui.pin` cue. The row itself remains in the conversation as a small card with the pin's title. The dock is a small persistent tab on the right edge of the phone, present in every app, showing the count; tapping it opens the evidence app. Travel is a single layer animation and never blocks input.

Done when:
- [SHOT] `PinDropShots`: the in-thread card; frame strip of the travel at 0, 140, 280, 420 ms; the dock at counts 1 and 12
- [JVM] PinDropTest: a grant while another app is open increments the dock without a travel animation

## P20.05 [S] :apps:evidence: Pins the player must take

Depends on: P20.04, P07.11

Files:
- `apps/evidence/src/main/kotlin/studio/apps/evidence/drop/ManualPin.kt`
- `apps/evidence/src/test/kotlin/studio/apps/evidence/ManualPinTest.kt`

For a pin offered manually, nothing drops by itself. The source item becomes pinnable: long press shows "Save as evidence" as usual, and choosing it issues `PinIt` for the offered pin (the engine matches the source) with the full drop animation. If the title's hint setting allows and the offer has been open for 8 seconds with the source on screen, the source gets one soft glint (a light sweep, no outline, no arrow). An offer that expires simply stops being special. The player is never told that something on screen is "important".

Done when:
- [JVM] ManualPinTest: saving the offered source grants the story pin, not a player pin; with hints off no glint is scheduled; after expiry the same gesture creates an ordinary player pin

## P20.06 [U] :apps:evidence: The evidence app

Depends on: P20.04, P13.04

Files:
- `apps/evidence/src/main/kotlin/studio/apps/evidence/EvidencePlugin.kt`
- `apps/evidence/src/main/kotlin/studio/apps/evidence/board/Board.kt`
- `apps/evidence/src/main/kotlin/studio/apps/evidence/board/BoardState.kt`
- `apps/evidence/src/test/kotlin/studio/apps/evidence/BoardTest.kt`
- `apps/evidence/src/test/kotlin/studio/apps/evidence/BoardShotsTest.kt`

`EvidencePlugin` implements `AppPlugin` for kind `evidence`; its label comes from the title's lexicon. The board is a two-column grid of pin cards, newest first, with a filter row: all, by episode, by conversation, and "mine" for player pins. Each card shows the pin's id in small type, its title, a thumbnail when it has an image, and where it came from. The board reads the `pins` selector and is the same list the picker uses. It shows what the player holds and nothing about how any pin has been or could be used correctly.

Done when:
- [SHOT] `BoardShots`: 1, 6 and 30 pins; filtered by episode; player pins tab; empty state
- [JVM] BoardTest: a new grant inserts one card and composes one card

## P20.07 [S] :apps:evidence: Pin detail

Depends on: P20.06

Files:
- `apps/evidence/src/main/kotlin/studio/apps/evidence/detail/PinDetail.kt`
- `apps/evidence/src/test/kotlin/studio/apps/evidence/PinDetailShotsTest.kt`

Opening a pin shows its full description (the script's own words for it), its image or document excerpt, when and where it was saved, a "Show source" action that jumps to the originating message, page or info row, and "Shown to" with the names of contacts it has been presented to, in order, without results. A slot for a "View in 3D" action appears when the pin has a model asset (filled in Phase 24). For player pins the detail shows the saved message and a remove action; story pins cannot be removed.

Done when:
- [SHOT] `PinDetailShots`: a text pin, a photograph pin, a pin shown to two contacts, a player pin

## P20.08 [S] :apps:evidence: The pin card

Depends on: P12.09

Files:
- `apps/evidence/src/main/kotlin/studio/apps/evidence/card/PinCard.kt`
- `apps/evidence/src/test/kotlin/studio/apps/evidence/PinCardShotsTest.kt`

One component, three sizes: `Row` (in conversations and in quoted replies: icon, title, one line), `Tile` (board and picker: thumbnail or icon, title up to two lines, source), `Full` (detail header). It is drawn on the `pin` token colour with the pin glyph and uses the stable card shape. The card takes a small immutable `PinCardData`; images go through the image slot at the tile bucket size. Titles never truncate to nothing: at least 12 characters remain visible in the smallest size.

Done when:
- [SHOT] `PinCardShots`: three sizes by text-only and with thumbnail, short and long titles, font scale 1.3

## P20.09 [U] :apps:evidence: The evidence picker

Depends on: P20.06, P20.08

Files:
- `apps/evidence/src/main/kotlin/studio/apps/evidence/picker/Picker.kt`
- `apps/evidence/src/main/kotlin/studio/apps/evidence/picker/PickerState.kt`
- `apps/evidence/src/test/kotlin/studio/apps/evidence/PickerTest.kt`
- `apps/evidence/src/test/kotlin/studio/apps/evidence/PickerShotsTest.kt`

The sheet that opens when the player is about to show evidence: every pin the player holds, as tiles, most recently saved first, with a search field that filters by title and description as the player types, and a row of the three pins most recently looked at. One tap selects and confirms; there is no second "attach" button. Pins already shown in this interaction are marked "already shown" and disabled. The picker is composed lazily and its data is ready before it opens (the selector is hot), so opening is one sheet animation with no loading state. Budget: first frame of the open sheet within 16 ms of composition on the JVM proxy for 60 pins, and under 100 ms from tap to full sheet on the floor device.

Done when:
- [JVM] PickerTest: 60 pins, typing three letters filters within one frame; an already-shown pin cannot be chosen; composition time for the first frame measured and recorded
- [SHOT] `PickerShots`: full, filtered, with disabled tiles

## P20.10 [U] :apps:chat: Swipe, attach, send

Depends on: P20.09, P18.09, P18.14

Files:
- `apps/chat/src/main/kotlin/studio/apps/chat/proof/ProofFlow.kt`
- `apps/chat/src/test/kotlin/studio/apps/chat/ProofFlowTest.kt`
- `apps/chat/src/test/kotlin/studio/apps/chat/ProofFlowShotsTest.kt`

The signature gesture. Swiping on a bubble while a proof is open in this conversation, on the anchored line, opens the picker with a quote bar above it showing whose line is being answered. Choosing a pin closes the picker; the composer shows the quoted line and the pin card as an attachment, already "ready"; it sends by itself after 250 ms (the choice was the commitment) with the send flight, and `Present(interaction, pin)` is issued. The outgoing bubble is a quoted reply containing the pin card. Swiping on any other line while a proof is open opens the same picker but the player's reply is not part of the story: the engine is not told, and the sheet shows the lexicon's "nothing to challenge here" and closes. With no proof open, a swipe shows only the quote preview and dismisses.

Done when:
- [JVM] ProofFlowTest: swipe on the anchor, choose a pin, exactly one `Present` is sent; swipe on another line sends nothing
- [SHOT] `ProofFlowShots`: quote bar with picker; composer with quote and attachment; the sent quoted reply

## P20.11 [U] :apps:chat: What the answer feels like

Depends on: P20.10, P08.05

Files:
- `apps/chat/src/main/kotlin/studio/apps/chat/proof/ProofFeedback.kt`
- `apps/chat/src/test/kotlin/studio/apps/chat/ProofFeedbackTest.kt`

The engine reports how a presentation went only through what follows: the contact's messages and one `Closed` or patience emit. Turn these into feeling without ever labelling the outcome. Resolved by a right pin: the contact's typing starts after a deliberately longer beat (the profile's "caught" hold), and the first reply arrives with the `ui.right` cue at low volume and the `confirm` haptic. Near miss: an ordinary reply, no cue. Wrong or unlisted: the reply arrives quickly, with the `reject` haptic, and one patience pip dims in the header. Exhausted: the header pips are all dim and the proof strip disappears. No text ever says "correct", "wrong" or "try again".

Done when:
- [JVM] ProofFeedbackTest in virtual time: the three paths produce the stated cues and timing; the string resources and lexicon keys of the module contain none of the words correct, wrong, right answer, try again

## P20.12 [S] :apps:chat: Patience, shown quietly

Depends on: P20.11

Files:
- `apps/chat/src/main/kotlin/studio/apps/chat/proof/PatiencePips.kt`
- `apps/chat/src/test/kotlin/studio/apps/chat/PatiencePipsShotsTest.kt`

While a proof is open with a contact, three small pips (or as many as the title's patience) appear beside that contact's name in the header; they are lit to the number of chances left. They appear when the first wrong or unlisted pin is shown, not before, so a player who is right first time never sees them. They fade when the proof closes. A title may hide them entirely; the haptic and the contact's shortening replies then carry the information alone.

Done when:
- [SHOT] `PatiencePipsShots`: three lit, two lit, none lit; hidden mode
- [JVM] pips are absent until the first failed presentation

## P20.13 [S] :apps:chat: Knowing that a line can be challenged

Depends on: P20.10, P18.14

Files:
- `apps/chat/src/main/kotlin/studio/apps/chat/proof/ProofStrip.kt`
- `apps/chat/src/test/kotlin/studio/apps/chat/ProofStripTest.kt`

By default the game does not announce proof moments: the player decides when someone is lying. The title sets one of three modes. `none`: nothing is shown; the swipe simply works on the anchored line. `subtle` (default): after the interaction has been open and idle for 25 seconds, the bottom area shows a quiet strip from the lexicon ("Something here does not add up"), without pointing at the line. `explicit`: the anchored bubble gets a small glyph from the start. The strip offers "Show options" only when the title allows the option list for proofs, which opens the decision sheet listing the pins the script names.

Done when:
- [JVM] ProofStripTest: the three modes behave as stated in virtual time; "Show options" is absent unless enabled

## P20.14 [S] :apps:evidence: Saving anything the player finds

Depends on: P20.06, P08.15, P18.10

Files:
- `apps/evidence/src/main/kotlin/studio/apps/evidence/mine/PlayerPins.kt`
- `apps/evidence/src/test/kotlin/studio/apps/evidence/PlayerPinsUiTest.kt`

"Save as evidence" on any message, photograph, document line or info row issues `SavePin` and plays a shorter drop animation. Player pins appear on the board under "mine" and in the picker with a small mark. They can be renamed (a short label the player types, stored in view state, never sent to the engine) and removed. The limit of 60 comes from the engine; at the limit the action explains that an old one must be removed. A player pin made from the same message as a story pin's source is shown merged with that story pin once the story grants it.

Done when:
- [JVM] PlayerPinsUiTest: save, rename, remove; the 61st save shows the limit message and sends nothing; merge with a later story pin leaves one card

## P20.15 [S] :apps:evidence: The dock and badges

Depends on: P20.04

Files:
- `apps/evidence/src/main/kotlin/studio/apps/evidence/drop/DockBehaviour.kt`
- `apps/evidence/src/test/kotlin/studio/apps/evidence/DockBehaviourTest.kt`

The evidence dock is drawn by the shell through a slot the evidence plugin fills, so it exists in every app and on the home screen but not on the lock screen or in scenes. It shows the total count and pulses once when a pin is added. It tucks itself to a thin tab when the keyboard is open or a full-screen viewer is showing, and moves to the left edge when a title's phone profile says so (for left-handed play as a setting later). The app's launcher icon shows no badge for pins: pins are possessions, not notifications.

Done when:
- [JVM] DockBehaviourTest: present on home and in apps, absent on lock and in scenes; tucks with the keyboard; pulses once per grant

## P20.16 [S] :apps:evidence: Using a pin from where it lives

Depends on: P20.07, P20.10

Files:
- `apps/evidence/src/main/kotlin/studio/apps/evidence/detail/UseFromDetail.kt`
- `apps/evidence/src/test/kotlin/studio/apps/evidence/UseFromDetailTest.kt`

From a pin's detail, when a proof or a tool that accepts pins is open, show one action: "Show to name" or "Use as answer", which routes to the interaction's conversation and performs the same flow as a swipe followed by choosing this pin. When several interactions could take it, list them by conversation. When none is open the action is absent. This gives players who think from the evidence outward the same power as players who think from the conversation.

Done when:
- [JVM] UseFromDetailTest: with a proof open the action sends one `Present` after routing; with none open the action is not composed

## P20.17 [S] :surfaces: Wrong answers on a retry question

Depends on: P20.01

Files:
- `surfaces/src/main/kotlin/studio/surfaces/card/RetryFeedback.kt`
- `surfaces/src/test/kotlin/studio/surfaces/RetryFeedbackShotsTest.kt`

For deductions in retry mode, feedback is the story's own reply to the wrong pick (already delivered as messages or narration). The interface adds only: the tried option greyed and struck through when the sheet returns; the `reject` haptic when the pick is made; and after two wrong picks, if hints exist, a quiet "Need a nudge?" link that issues `Hint`. Nothing counts mistakes on screen. When only one option remains the sheet still requires the player to pick it: the game never completes a thought for the player.

Done when:
- [SHOT] `RetryFeedbackShots`: after one and after two wrong picks with the hint link
- [JVM] the last remaining option is not auto-selected

## P20.18 [S] :surfaces: Hints

Depends on: P20.17, P08.16

Files:
- `surfaces/src/main/kotlin/studio/surfaces/card/HintSheet.kt`
- `surfaces/src/test/kotlin/studio/surfaces/HintSheetTest.kt`

A title may give hints a voice: the hint link's wording and the sheet's title come from the lexicon, so a title can frame hints as asking a particular character. The sheet shows hints one at a time, each revealed by a tap, with the count remaining. Hints never appear by themselves and never state the answer unless the writer wrote one that does. Taking a hint is recorded by the engine. With no hints written for an interaction the link is not shown at all.

Done when:
- [JVM] HintSheetTest: two hints reveal in order with one `Hint` input each; an interaction with no hints shows no link

## P20.19 [U] :surfaces: Every choice in six episodes is answerable

Depends on: P20.01, P20.02, P11.14

Files:
- `surfaces/src/test/kotlin/studio/surfaces/AllChoicesSheetTest.kt`

Prove Law 3 at the interface. With all binding files ignored, drive the session bot through Episodes 1 to 6 on the first-right route and on a seeded random route using only the decision sheet for every interaction (the sheet is forced for proofs and replies through a test flag). At each of the 90 choices assert the sheet shows the prompt and as many enabled options as the engine's view lists, and that choosing advances the story. No interaction may leave the player without a way to answer.

Done when:
- [JVM] AllChoicesSheetTest: both routes finish all six episodes; the number of choices answered through the sheet is recorded and every choice of the first-right route appears once

## P20.20 [U] :apps:chat: Episode 1's proofs through the interface

Depends on: P20.10, P20.11, P18.21

Files:
- `apps/chat/src/test/kotlin/studio/apps/chat/E1ProofUiTest.kt`

Extend the end-to-end play of Episode 1 to script line 145 with real proof flows. First proof (the Inspector): on three separate runs swipe on her line and choose the group-info pin (she replies at length and the proof closes), the five-names pin (her dismissive reply, proof stays open, patience unchanged), and an unlisted pin (a brush-off, one pip dims). Second proof (the father, only on the route that asked before showing): choose the son's last message and assert that the narration beat and his four messages arrive in order. Also play the route that showed him the message straight away: the second proof never opens, a swipe on any of his lines sends nothing, and the conversation continues with his 10:28 message. Compare world hashes with engine-only runs.

Done when:
- [JVM] E1ProofUiTest: five runs pass with matching hashes; the picker's contents equal the engine's inventory in each

## P20.21 [S] :apps:evidence: Goldens

Depends on: P20.06, P20.07, P20.09, P20.10

Files:
- `apps/evidence/src/test/kotlin/studio/apps/evidence/EvidenceShotsTest.kt`

Full-screen goldens: the board with Episode 1's six pins; a pin's detail; the picker over a conversation with the quote bar; the composer holding quote and pin; the sent quoted reply with the Inspector's answer beneath; the header with two pips; the decision sheet over a conversation and in a scene; `PhoneTall` in both themes and `PhoneSmall` at font scale 1.3 for picker and sheet.

Done when:
- [SHOT] `EvidenceShots` verifies its goldens; count recorded

## P20.22 [S] :benchmark: Picker and sheet on a device

Depends on: P20.09, P17.21

Files:
- `benchmark/src/androidTest/kotlin/studio/benchmark/PickerBenchmark.kt`
- `tools/device/bench-picker.sh`

A macrobenchmark with a synthetic title holding 60 pins with thumbnails: open a conversation, swipe on a line, wait for the picker, type three letters, choose a pin; repeat ten times. Report frame timing for the open animation and the time from touch-up to the sheet being fully drawn. Budgets: no janky frame in the open animation on the reference device, at most one on the floor device; touch to full sheet under 100 ms on both.

Done when:
- [BUILD] the benchmark compiles
- [DEV] figures recorded against budget (pending-device)

## P20.23 [S] :apps:evidence: Evidence for screen readers

Depends on: P20.10, P12.18

Files:
- `apps/evidence/src/main/kotlin/studio/apps/evidence/A11y.kt`
- `apps/evidence/src/test/kotlin/studio/apps/evidence/EvidenceA11yTest.kt`

Every bubble exposes the custom action "Attach evidence" when a proof is open in the conversation (on all bubbles, so the action's presence does not reveal the anchored line; on other lines it leads to the "nothing to challenge here" message). The picker is a grid announced with its count; each tile reads title, source and whether already shown. A granted pin is announced once: "Saved as evidence:" and its title. The decision sheet announces the prompt as a heading and options as a list. Heavy choices use the two-tap path.

Done when:
- [JVM] EvidenceA11yTest: the action exists on every bubble while a proof is open and on none otherwise; a grant produces one announcement

## P20.24 [S] :script:model: Words for all of this

Depends on: P03.20

Files:
- `script/model/src/main/kotlin/studio/script/model/Lexicons.kt`
- `titles/tareekh/lexicon.toml`
- `apps/evidence/src/test/kotlin/studio/apps/evidence/EvidenceStringsTest.kt`

Add the keys this phase uses to the engine lexicon with neutral English defaults: evidence app title, "Save as evidence", "Use as answer", "Show source", "Shown to", "already shown", "nothing to challenge here", the proof strip line, hint link and sheet titles, picker search hint, player-pin limit message, announcements. For Tareekh override only what its story establishes (the evidence app's name). Do not invent story-flavoured wording for the rest: where a title wants a voice, the writer supplies it through the lexicon and it is listed in the writing brief.

Done when:
- [JVM] EvidenceStringsTest: every key used by `:apps:evidence` and `:surfaces` exists; Tareekh's lexicon overrides one key in this group

## P20.25 [S] :apps:evidence: Phase 20 gate

Depends on: P20.19, P20.20, P20.21

Files:
- `docs/book1/phase-20-report.md`
- `docs/ledger.csv`

Report: the five proof runs and their hashes; the all-choices result (90 of 90 answerable); picker composition time; goldens count; and a paragraph for the owner describing, in order, what the player sees and feels in the first proof of Episode 1 from the moment the Inspector's line arrives to her answer, with the timings in milliseconds as built. Ask him to play exactly that moment on a phone when a build is available and to say whether catching her feels like something. If it does not, the remedy is in pacing and sound numbers, which are data.

Done when:
- [BUILD] `gate` green
- [DEV] owner's verdict on the first proof (pending-device)
- [DOC] report with the figures and the described sequence
