# Phase 09: The director: time, typing, silence and attention

**Goal.** The VM decides everything at once; the director makes the player live through it. It reveals what has already been decided one item at a time, with typing dots, pauses that follow the story's own clock, silences where the script calls for them, and notifications that pull the player from chat to chat. This layer is where suspense is made, and it must be exact, testable in virtual time and free of jank.

**After this phase.** Episode 1 can be played through `TitleSession` in a test with a virtual clock: notifications arrive in script order, each chat types at its character's speed, the player's own lines wait for a tap, and the whole episode takes a measured, tunable number of virtual minutes. Nothing in this layer can change what the story decides.

**Exit gate**

- The first 60 virtual seconds of Episode 1 match a committed timeline of events
- Episode 1 at NORMAL pace lasts between 14 and 22 virtual minutes with a player who answers after 2 seconds; FAST lasts at most 60 percent of that
- Pausing, saving and resuming at 50 random instants gives the same final world hash and the same remaining timeline
- No story op is ever revealed out of order (property test over 500 random focus patterns)

**Reads.** Part 4.6 (director and session), Part 6 (pacing budgets), Law 4

## P09.01 [U] :engine: Director design: reveal, never decide

Depends on: P08.24

Files:
- `docs/director.md`
- `engine/src/main/kotlin/studio/engine/director/Director.kt`
- `engine/src/test/kotlin/studio/engine/DirectorContractTest.kt`

Fix the contract in half a page and an interface. After each input the VM has produced items up to the next block; each item has a rising `seq`. The director owns one number, `revealed`: the highest `seq` the player has been shown. Its whole job is to raise that number over time and to say what is happening meanwhile (someone is typing, a silence is running, a notification is waiting). States: `IDLE` (everything revealed, waiting for the player), `REVEALING`, `WAITING_FOCUS`, `HOLDING`, `PAUSED`, `ENDED`. The director never reorders items, never skips one, never creates story state, and never lets the UI act on an interaction whose preceding items are not yet revealed.

Contract:
```kotlin
interface Director { val state: StateFlow<DirectorState>; fun onStep(step: Step); fun focus(ctx: Ctx?); fun hurry(); fun setPace(pace: Pace); fun pause(); fun resume() }
```

Done when:
- [DOC] `docs/director.md` at most 40 lines with the state diagram
- [JVM] `DirectorContractTest` (a stub director) shows `revealed` never decreases and never exceeds the world's highest `seq`

## P09.02 [U] :engine: What the player has been shown

Depends on: P09.01

Files:
- `engine/src/main/kotlin/studio/engine/director/Revealed.kt`
- `engine/src/test/kotlin/studio/engine/RevealedTest.kt`

`RevealedWorld(world, revealed)` is the only view of story state the UI may read. For a context it returns the prefix of that context's persistent item list with `seq` at most `revealed`, found by binary search and exposed as a count over the same list, so revealing an item copies nothing. Open interactions, pin offers and the ending are visible only when every item before them is revealed. Flags, meters and the cursor are not exposed at all. Search and thread previews are built from this view, so nothing unrevealed can leak through a side door.

Contract:
```kotlin
class RevealedWorld(val world: World, val revealed: Int) { fun items(ctx: Ctx): ItemsPrefix; val interaction: InteractionView?; val storyClock: StoryInstant? }
```

Done when:
- [JVM] RevealedTest: with 10 items across two threads and `revealed = 6` each thread shows exactly its items up to 6; the pending interaction is hidden until `revealed` reaches the last item before it

## P09.03 [U] :engine: Pacing arithmetic

Depends on: P09.01, P02.14, P03.11

Files:
- `engine/src/main/kotlin/studio/engine/director/PacingMath.kt`
- `engine/src/test/kotlin/studio/engine/PacingMathTest.kt`

All delays come from pure functions of the title's `PacingProfile`, the contact's `TypingProfile`, the pace setting and the item. `gapBefore(item, previous)` compresses the story-time gap between two timed items with `Curve.compressGap`; items with no time or no gap use the profile's base gap. `typingFor(bubble)` is graphemes divided by the contact's characters per second, clamped to the profile's range, with media bubbles using a fixed "sending" time; system contacts and contacts whose profile says `none` have zero. Bubbles in a run from one sender use the shorter burst gap. `FAST` multiplies every result by the profile's factor; `INSTANT` makes them zero. No randomness: the same item always waits the same time, so timelines are testable.

Done when:
- [JVM] PacingMathTest: a 3-word reply types for the minimum; a 60-word message is clamped at the maximum; a one-minute and a two-hour story gap both fall between floor and ceiling and the second is longer; `FAST` halves a sample of 20 values with the default factor

## P09.04 [U] :engine: The reveal loop

Depends on: P09.02, P09.03

Files:
- `engine/src/main/kotlin/studio/engine/director/RevealLoop.kt`
- `engine/src/test/kotlin/studio/engine/RevealLoopTest.kt`

One coroutine reveals items in `seq` order. For each next item: wait `gapBefore`; if it is a contact's bubble, publish `Typing(context, contact)` for `typingFor`, then clear it; raise `revealed` by one; publish the item's cue if any. The loop wakes when `onStep` delivers new items and sleeps when none remain. Waiting uses a `Sleeper` port backed by the coroutine delay in production and by the test scheduler in tests, and measures elapsed time with `WallClock.monotonicMs` so that a slow frame or a suspended app never causes two items to be revealed at once to "catch up": after any wait, exactly one item is revealed.

Done when:
- [JVM] RevealLoopTest in virtual time: three bubbles from one contact are revealed at the computed instants with a typing state before each; advancing the clock by ten minutes at once still reveals them one at a time in order

## P09.05 [S] :engine: Typing, hesitation and scripted typing events

Depends on: P09.04

Files:
- `engine/src/main/kotlin/studio/engine/director/Typing.kt`
- `engine/src/test/kotlin/studio/engine/TypingTest.kt`

Typing state shown to the UI is `Typing(context, contact)` or none, per context. Scripted events override the automatic behaviour around them: a `typing.start` pill shows the dots with no bubble following until `typing.stop` clears them after the profile's hesitation time, which is how the scripts show someone starting to answer and thinking better of it; while a scripted typing state is up, automatic typing for that contact is suppressed. Typing for the player's own line is separate (`Composing`) and is driven by the composer, not by this state.

Done when:
- [JVM] TypingTest: the Episode 1 passage "is typing…", "typing stopped", then her two messages plays as dots, a visible pause without dots, then dots and bubbles; no instant has two typing states in one thread

## P09.06 [S] :engine: Holds and written silences

Depends on: P09.04, P05.05

Files:
- `engine/src/main/kotlin/studio/engine/director/Holds.kt`
- `engine/src/test/kotlin/studio/engine/HoldsTest.kt`

A `Held(storyMinutes)` emit (from a delay hint such as "Nobody types for a full minute") becomes a silence: the director enters `HOLDING` for the profile's silence time scaled by the compressed gap, publishes `Silence(context, remainingMs)` so the UI and audio can react, and reveals nothing. A binding `hold` adds a fixed unskippable wait before one item; a binding `pause` adds a skippable one. Unskippable waits are capped at 12 seconds in total between two player inputs; the excess is treated as skippable.

Done when:
- [JVM] HoldsTest: a written one-minute silence lasts the profile's silence time at NORMAL and half at FAST; two binding holds of 8 seconds before consecutive items give 12 unskippable seconds and 4 skippable

## P09.07 [S] :engine: The story clock

Depends on: P09.02

Files:
- `engine/src/main/kotlin/studio/engine/director/StoryClockView.kt`
- `engine/src/test/kotlin/studio/engine/StoryClockViewTest.kt`

The time shown in the phone's status bar and on its lock screen is story time: the instant of the latest revealed item that has one, never the device's time. Expose `storyClock` and `storyDate` from the revealed view, plus `nextTimed`, the instant of the next unrevealed timed item, which lets the UI tick the minute forward during a long gap instead of jumping. Old messages in archive threads never move the clock.

Done when:
- [JVM] StoryClockViewTest: revealing Episode 1's first items moves the clock 06:00, 06:41, 06:42, 06:44; revealing an archive message dated 2026 leaves it unchanged

## P09.08 [U] :engine: Attention: one conversation at a time

Depends on: P09.04

Files:
- `engine/src/main/kotlin/studio/engine/director/Attention.kt`
- `engine/src/test/kotlin/studio/engine/AttentionTest.kt`

The UI reports which context is on screen with `focus(ctx)` (null for the home screen or lock screen). In the title's default `FOLLOW` mode, when the next item belongs to a context other than the focused one, the director does not reveal it: it publishes a `Notice` for that context (next pocket), enters `WAITING_FOCUS`, and resumes when the player focuses that context. Items for the focused context are revealed in place. A scene context is different: entering a scene is not a notification, the director publishes `SceneStarts(place)` and the UI switches to the scene layer by itself. In `FREE` mode nothing waits for focus and unseen items simply accumulate as unread.

Done when:
- [JVM] AttentionTest: while the player sits in one chat, the first message of another chat raises a notice and nothing more is revealed until `focus` moves there; a scene start is published without a notice

## P09.09 [S] :engine: Notices

Depends on: P09.08

Files:
- `engine/src/main/kotlin/studio/engine/director/Notice.kt`
- `engine/src/test/kotlin/studio/engine/NoticeTest.kt`

A `Notice` is the director's request for a notification: context, sender, a short preview and a kind (`MESSAGE`, `GROUP`, `APP`, `CALL`, `REMINDER`, `SYSTEM`). The preview is the first 80 graphemes of a text bubble; for media it is a lexicon phrase by kind (photo, voice note with its length, document with its name, forwarded messages with their count); for an app context it is the title's label for that app. Notices are plain state: the list of outstanding notices, newest last, cleared for a context when it gains focus. Whether a notice is drawn as a lock-screen row, a banner or a badge is the UI's decision.

Done when:
- [JVM] NoticeTest: a photo message previews as the lexicon's photo phrase; a 300-character message is cut at 80 graphemes without splitting an emoji; focusing a thread clears its notices and leaves others

## P09.10 [S] :engine: The player's turn to send

Depends on: P09.04, P07.14

Files:
- `engine/src/main/kotlin/studio/engine/director/Composer.kt`
- `engine/src/test/kotlin/studio/engine/ComposerTest.kt`

When the VM's block is `NeedsSend` and everything before it is revealed, publish `Composing(context, text, typedGraphemes)`: the player's next line appears in the composer as if being typed, at the title's player typing speed, and when fully typed the state becomes `ReadyToSend`. A tap on send issues `Input.Send`. A tap before the text is fully typed completes it at once and a second tap sends. With the auto-send setting on, the director sends by itself after the profile's auto-send delay. Outside the focused context nothing is composed: the player must be in the chat to send.

Done when:
- [JVM] ComposerTest: text of 40 graphemes becomes `ReadyToSend` after the computed time; an early tap completes it; auto-send issues exactly one `Send`

## P09.11 [S] :engine: Deleted drafts

Depends on: P09.10

Files:
- `engine/src/main/kotlin/studio/engine/director/Drafts.kt`
- `engine/src/test/kotlin/studio/engine/DraftsTest.kt`

The scripts show the player what the protagonist typed and then deleted (`Draft, deleted at 20.41 · "..."`). A `draft.deleted` event is revealed as a composer performance in its thread: the text is typed at player speed, rests for the profile's draft-rest time, and is deleted backwards at three times the typing speed, leaving an empty composer; only then is the pill item itself revealed. Publish this as `DraftGhost(context, text, phase)` so the composer can draw it. It is not skippable by tapping, because the story later depends on the player having seen it; it is shortened only by the FAST pace factor.

Done when:
- [JVM] DraftsTest: the Episode 1 draft plays type, rest, delete in the computed durations and the next item is revealed only after the composer is empty

## P09.12 [S] :engine: Receipts for the player's messages

Depends on: P09.04

Files:
- `engine/src/main/kotlin/studio/engine/director/Receipts.kt`
- `engine/src/test/kotlin/studio/engine/ReceiptsTest.kt`

Each bubble sent by the player has a receipt state the UI draws as ticks: `SENT` at once, `DELIVERED` after the profile's delivery delay, `READ` when the contact next types or replies, or after the read delay when the contact is shown online. In groups it becomes `READ` when any member replies. Receipts are presentation only: they are derived from revealed items and timers, stored in the director state, and never read by the VM. A contact removed from a group or marked by an event as gone never produces `READ`.

Done when:
- [JVM] ReceiptsTest: a player message followed by a reply turns `READ` at the moment typing starts; a message to a contact who never replies again stays `DELIVERED`

## P09.13 [U] :engine: Locked, unlocked, and the end of an episode

Depends on: P09.08

Files:
- `engine/src/main/kotlin/studio/engine/director/LockState.kt`
- `engine/src/test/kotlin/studio/engine/LockStateTest.kt`

The phone begins every episode locked. While locked, focus is null, so the first items raise notices that stack on the lock screen; unlocking by choosing a notice focuses its context. A `Locked(text, endsEpisode = true)` emit ends the episode: after the profile's end hold the director publishes `EpisodeEnding(text)`, the UI shows the lock screen with that single line, and after it has been on screen for the minimum time the state becomes `ENDED`. A mid-episode lock does the same without ending: the phone locks, the line shows, and play continues when the player unlocks. The director reports `ENDED` only after the last item is revealed.

Done when:
- [JVM] LockStateTest: at the start of Episode 1 the first notice is the judge's forwarded message and nothing is revealed until a notice is chosen; the last state of the episode is `ENDED` with the Inspector's line as ending text

## P09.14 [S] :engine: Pause and resume

Depends on: P09.04

Files:
- `engine/src/main/kotlin/studio/engine/director/PauseResume.kt`
- `engine/src/test/kotlin/studio/engine/PauseResumeTest.kt`

`pause()` stops the reveal loop at once and remembers how much of the current wait had elapsed; `resume()` continues with the remainder, except that a typing state interrupted by a pause restarts from the beginning (dots that resume mid-way look broken). While paused, no story time passes and no notice is raised. The session pauses when the app goes to the background and on low-memory signals; it resumes when the app returns. If more than the profile's recap threshold of real time has passed, resume first publishes `Recap(lastNotices)` so the UI can remind the player where they were.

Done when:
- [JVM] PauseResumeTest: pausing 400 ms into a 1,000 ms gap and resuming reveals the item 600 ms later; pausing during typing restarts the full typing time

## P09.15 [S] :engine: Pace settings and hurrying

Depends on: P09.03, P09.14

Files:
- `engine/src/main/kotlin/studio/engine/director/Pace.kt`
- `engine/src/test/kotlin/studio/engine/PaceTest.kt`

`Pace` is `NORMAL`, `FAST` or `INSTANT`. Changing pace applies to the remainder of the current wait proportionally. `hurry()` (a tap on the conversation) completes the current skippable wait or typing immediately and reveals the next item; it never skips more than one item per call, never skips an unskippable hold or a deleted draft, and is ignored while waiting for focus. `INSTANT` is for the robot player and the debug menu and is not offered to players.

Done when:
- [JVM] PaceTest: switching to FAST halfway through a 2-second wait ends it after 1.5 seconds in total; `hurry` during an unskippable hold does nothing; three quick hurries reveal exactly three items

## P09.16 [S] :engine: Cues

Depends on: P09.04, P06.06

Files:
- `engine/src/main/kotlin/studio/engine/director/Cues.kt`
- `engine/src/test/kotlin/studio/engine/CuesTest.kt`

Sound and vibration are requested, not played, by the engine. When an item is revealed, publish at most one `Cue(id, context)` chosen in this order: a cue bound to the item; the default cue for the item's kind from a table (incoming message in focus, incoming elsewhere, sent, pin saved, member removed, reminder, call, card earned, episode end); none. Also publish `Tension(level)` when a binding changes it and `Ambient(id)` when the context or place changes. Cues are a flow of events with no replay: a cue missed while paused is dropped, never played late.

Done when:
- [JVM] CuesTest: revealing a bound item publishes its cue instead of the default; a burst of five messages publishes five cues with the item instants; cues produced while paused are not delivered after resume

## P09.17 [S] :engine: Things happening elsewhere while one chat is open

Depends on: P09.08, P09.09

Files:
- `engine/src/main/kotlin/studio/engine/director/Interleave.kt`
- `engine/src/test/kotlin/studio/engine/InterleaveTest.kt`

Scripts interleave chats, and the story order across chats is sacred. When the next item belongs to another context the director waits for focus (P09.08), but the player may also wander to a third chat. Define the behaviour: the outstanding notice stays; nothing is revealed anywhere; returning to the earlier chat does not resume, only the context of the next item does. To keep the player from feeling stuck, publish `Nudge(context)` after the profile's nudge delay so the UI can pulse that chat's row or repeat the banner once. Events of kind `banners` reveal as several notices at once without waiting for focus on each.

Done when:
- [JVM] InterleaveTest: with the next item in chat B and the player moving from A to C to A, nothing is revealed and one nudge is published; focusing B resumes

## P09.18 [S] :engine: Real-time gates, built but off

Depends on: P09.14

Files:
- `engine/src/main/kotlin/studio/engine/director/Gate.kt`
- `engine/src/test/kotlin/studio/engine/GateTest.kt`

A later book adds a live mode in which the next episode opens with a real notification the next morning. Build only the mechanism now: `Gate(untilEpochMs, reason)` in the director state means nothing is revealed until the device's wall clock passes that time; it survives restarts through the save; a debug intent clears it. No content sets a gate in Book 1 and the default title setting is off. Gates are the single place where device time may delay the story; they still never change what the story decides.

Done when:
- [JVM] GateTest: with a gate one hour ahead nothing is revealed; advancing the fake wall clock past it resumes; the gate is restored from a saved director state

## P09.19 [U] :engine: Scheduler and virtual time

Depends on: P09.04

Files:
- `engine/src/main/kotlin/studio/engine/director/Sleeper.kt`
- `testkit/src/main/kotlin/studio/testkit/VirtualDirector.kt`
- `engine/src/test/kotlin/studio/engine/SleeperTest.kt`

Everything in the director waits through one port, `Sleeper.sleep(ms)`, which in production is a coroutine delay corrected against `WallClock.monotonicMs` (so that ten sleeps of 100 ms take one second, not one second plus accumulated drift) and in tests is the coroutine test scheduler. `VirtualDirector` in the testkit builds a director with a fake clock and offers `advance(ms)`, `advanceUntilIdle()` and `timeline()`, the recorded list of every published state change with its virtual time. All director tests use it; none may call real `delay` or sleep.

Done when:
- [JVM] SleeperTest: 100 sleeps of 100 ms on the production sleeper with a fake clock that adds 3 ms of overhead to each still end within 10,010 ms of virtual clock time; `VirtualDirector.timeline()` records states with exact times

## P09.20 [S] :engine: Director state in the save

Depends on: P09.13, P09.14

Files:
- `engine/src/main/kotlin/studio/engine/director/DirectorSnapshot.kt`
- `engine/src/test/kotlin/studio/engine/DirectorSnapshotTest.kt`

`DirectorSnapshot` holds what must survive a restart: `revealed`, the focused context, lock state, pace, outstanding notices, receipt states, any gate, and the elapsed part of an unskippable hold. It deliberately does not hold typing states or partial skippable waits: after a restart the next item simply begins its wait again. Restoring a snapshot onto a world replayed from the journal must give the same `RevealedWorld` the player last saw.

Done when:
- [JVM] DirectorSnapshotTest: snapshot and restore at 50 seeded random instants of a mini playthrough; the revealed view after restore equals the one before, and play continues to the same final world hash

## P09.21 [U] :engine: Timeline golden for the opening of Episode 1

Depends on: P09.19, P09.13, P09.10

Files:
- `engine/src/test/kotlin/studio/engine/TareekhOpeningTimelineTest.kt`
- `engine/src/test/golden/e1-opening.timeline.txt`

Record the first 60 virtual seconds of Episode 1 with a scripted player (unlock on the first notice after 2 seconds, follow every notice after 1 second, send after 1 second) at NORMAL pace with the default pacing profile, and commit the timeline as a golden: one line per state change with virtual milliseconds, kind (notice, typing, reveal, composing, cue) and context id, without story text. This file is the regression test for feel. When pacing numbers are tuned, the golden is re-recorded in the same commit and the commit message says what changed in words a non-programmer can read ("the judge's message now arrives 0.4 s later").

Done when:
- [JVM] TareekhOpeningTimelineTest matches the golden; changing one pacing number by 10 percent makes it fail

## P09.22 [S] :engine: The UI can be slow without the story slipping

Depends on: P09.04

Files:
- `engine/src/test/kotlin/studio/engine/BackpressureTest.kt`

The director publishes state; it does not drive animations and does not wait for them. Prove the two halves stay independent: a collector that takes 300 ms to process each state (a stand-in for a struggling UI) must still receive the latest state, must never receive an older `revealed` after a newer one, and must not slow the director's virtual timeline by a millisecond. State flows are conflated; cue events are a separate buffered flow of fixed capacity that drops the oldest on overflow.

Done when:
- [JVM] BackpressureTest: with a 300 ms collector the director timeline equals the timeline with an instant collector; the slow collector's last state equals the final state

## P09.23 [U] :engine: TitleSession: the one doorway

Depends on: P09.20, P08.21

Files:
- `engine/src/main/kotlin/studio/engine/session/TitleSession.kt`
- `engine/src/main/kotlin/studio/engine/session/Intent.kt`
- `engine/src/main/kotlin/studio/engine/session/SessionState.kt`
- `engine/src/test/kotlin/studio/engine/TitleSessionTest.kt`

`TitleSession` owns the VM, the journal, the director and (from Phase 10) the save store for one title. It runs as a single actor on the default dispatcher: intents arrive through a channel and are handled strictly one at a time; there is no other way to change anything. `Intent` is a sealed interface: `Play(Input)`, `Focus(ctx)`, `Unlock(notice)`, `Hurry`, `SetPace`, `Pause`, `Resume`, `StartEpisode(n)`, `Close`. `state: StateFlow<SessionState>` publishes the revealed world, the open interaction view, director state (typing, composing, silence, notices, lock), the story clock and a status (`BOOTING`, `PLAYING`, `EPISODE_ENDED`, `FAULTED`, `CLOSED`). A rejected input is reported in `state.lastRejection` and changes nothing else.

Contract:
```kotlin
class TitleSession(...) { val state: StateFlow<SessionState>; val cues: Flow<Cue>; fun intent(intent: Intent) }
```

Done when:
- [JVM] TitleSessionTest: 1,000 intents posted from four coroutines at once are applied one at a time (the journal length equals the number of accepted inputs and the world hash equals a sequential replay)

## P09.24 [U] :engine: Selectors: small, stable slices of state for each screen

Depends on: P09.23

Files:
- `engine/src/main/kotlin/studio/engine/query/Selectors.kt`
- `engine/src/main/kotlin/studio/engine/query/Rows.kt`
- `engine/src/test/kotlin/studio/engine/SelectorsTest.kt`

Screens must not recompose because something changed elsewhere. Provide flows derived from `state`, each `distinctUntilChanged`: `threadRows` (one immutable row per visible thread: id, title, kind, preview, time, unread count, typing flag, receipt of the last player message); `timeline(ctx)` (the `ItemsPrefix` for one context plus its typing and composing state); `notices`; `interaction`; `lock`; `storyClock`; `pins`. Rows are data classes of primitives, ids and strings. Because item lists are persistent and prefixes are counts, emitting a new timeline when one bubble is revealed allocates a few small objects, not a list copy; a test fixes that budget.

Done when:
- [JVM] SelectorsTest: revealing a bubble in thread A emits on `timeline(A)` and `threadRows` only, not on `timeline(B)` or `pins`; revealing one bubble into a 5,000-item thread allocates under 2 KB in the selector path (measured by a counting allocator hook or by heap delta over 1,000 repetitions)

## P09.25 [U] :engine: Phase 09 gate: Episode 1 in virtual time

Depends on: P09.21, P09.24, P09.17

Files:
- `engine/src/test/kotlin/studio/engine/TareekhE1VirtualPlayTest.kt`
- `docs/book1/phase-09-report.md`
- `docs/ledger.csv`

Play Episode 1 from lock screen to ending through `TitleSession` in virtual time with a scripted player who follows notices after 1 second, sends after 1 second and answers choices on the best route after 2 seconds. Record: total virtual duration at NORMAL and at FAST; the longest stretch with nothing new revealed (it must be an intended silence or hold, named in the report with its script line); the number of notices; the number of times the player had to change chat. Repeat with 500 seeded random focus patterns (the player wanders between chats and the home screen at random) and assert that items are always revealed in `seq` order and the final world hash is the same as the scripted run. Tune nothing here: only measure; tuning is P25.23.

Done when:
- [JVM] TareekhE1VirtualPlayTest: duration at NORMAL between 14 and 22 virtual minutes and at FAST at most 60 percent of it, values recorded; 500 of 500 random focus patterns reveal in order and end with the same world hash
- [DOC] report lists the five longest waits with their script lines
