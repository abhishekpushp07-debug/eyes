# Phase 64: Video calls, live rooms, and every clock the player can feel

**Goal.** A voice on the line is another person in the room. Make a spoken call the most natural thing the phone does: it rings, it is
answered with a thumb, the other person speaks, waits, and hangs up. Then give the same call a face, for the few times it is worth it.
And give the whole platform one honest clock: a question that runs out, an evening in real time, a ring that ends.

**After this phase.** A writer types `* 15:20 · Incoming voice call · Ravi`, `@ CALL · Ravi`, the lines, and
`* Voice call ended · Ravi · 0 min 52 sec`, and the phone rings, connects, speaks and ends, with no binding at all. A binder may add:
the player's own hand on the call button, a choice on the ringing phone, short filmed pieces joined at the choices, a call that is kept.
A deadline and a stretch of real time are two lines in a binding, and no other code in the app owns a timer.

**Exit gate**
- The fixture title `p64` plays every form through the real interface: answered, declined, answered with a message, rung out, dialled by hand,
  a lapse, a filmed call, a kept call, a live room; each with a world hash equal to its engine-only twin
- The voice-only form reaches the same worlds as the filmed one on every road (robot, 200 runs each)
- The three time policies reach the same set of worlds (robot, 200 runs each); an expiry wins an exact tie; ten minutes in the background cost nothing
- A live room ends at its minute, whichever app of the fictional phone is in front
- Joined pieces lose no frame at a cut on a mid-tier phone (pending-device); in the fake engine the frame after a cut is the next frame of the sequence
- No recomposition while a ring breathes, a fuse burns or a call timer runs (counted in a test)
- Everything works by semantics actions only, at font scale 1.5 on 360 dp, with sound and vibration off, and with reduced motion

**Reads.** docs/director.md, docs/notification-cues.md, survey/book2-a.md (P28, P29.11, P33.04), survey/media-render.md

**Stands on.** `Playback`, `RevealLoop`, `Focus`, `DirectorSnapshot` (P09), `Input.Timeout` and `choice.deadline` (P08.12: accepted by the VM, issued by
nobody until now), `CallRows`, `PillText` (P15.11), `ReadyToSend` (P09.16). Book 2: P28.02 to P28.14, P29.10 to P29.12, P33.02 to P33.05, P41.09.
**From other crews.** S02: pack tables, save format 3, `SessionStoryIndex`, `StoryPhone`. S04: `VideoEngine`, `ClipSequence`, `VideoSlot`. S09: `StreamDef`, comments.
S01: `EpisodeTable`, `BindingFile`, the notes parser. S11: `:apps:calls`, wiring.

**Gives, frozen since P64.01.** `TimePolicy`, `DeadlineState`, `SpanState`, `DirectorState.{timePolicy, deadline, span, call}`; `RealtimeSpan`; `CallRole`, `CallDef`,
`CallScript`, `VideoCall`; `CallState`, `SessionState.call`.

## Seven decisions

1. **Answering is not an input.** Whether the thumb moved is no fact of the story, as opening a chat is none. The director waits for the focus of the call's
   thread, exactly as it waits for a chat. No interaction, no journal entry, no binding for 52 calls. This replaces the performed `call.answer` and `call.end` of P28.16.
2. **So is dialling.** `stage.<pc>.hand = "call"` (the writer's note `HOW: place a call`) makes the dialling event wait for the same focus. Without it the story dials.
3. **A ring is a deadline.** A choice on a ringing phone is a decision with roles and the seconds of its ring. One mechanism, not two.
4. **The player's line is said, not typed.** In a call the letters do not run in: the line stands there, and a tap says it. It is the same `Input.Send`.
5. **Spoken words leave no trace.** A call leaves a row and its length. Its lines are not in search, not quotable, not in any chat, unless the call is kept.
6. **Pictures hang beside the call.** `direction["call.<pc>"]` holds still, pieces and `kept`. The structure hash and the worlds cannot see it.
7. **Inside a stretch the phone does not wait for the player's eyes.** A message arrives when it is due, wherever he is. Outside, the story waits as always.

Builders: **W1** clocks, **W2** the call in script and engine, **W3** everything on the screen, **L** lead. Checker is the next in the ring W1, W2, W3, L.

## P64.01 [U] :engine: :script:model: The types of every countdown and every call

Depends on: nothing. Builder L.

Files: `engine/src/main/kotlin/studio/engine/director/TimePolicy.kt`, `script/model/src/main/kotlin/studio/script/model/story/CallScript.kt`, `engine/src/test/kotlin/studio/engine/CountdownTest.kt`, `script/model/src/test/kotlin/studio/script/model/CallScriptTest.kt`

The shapes of the sealed Book 2 contracts, plus the exact arithmetic of a countdown in thirds of a millisecond.

Done when:
- [JVM] CountdownTest: Extended lasts three times as long to the millisecond; Untimed never ends; 8,000 changes of policy lose nothing
- [JVM] CallScriptTest: a spoken call is read from a pack without any direction; pictures change neither the call nor the structure hash

## P64.02 [U] :engine: A question that runs out

Depends on: P64.01. Builder W1.

Files: `engine/src/main/kotlin/studio/engine/director/ClockTrack.kt`, `engine/src/main/kotlin/studio/engine/session/SessionClock.kt`, `engine/src/test/kotlin/studio/engine/DeadlineTest.kt`, `engine/src/test/kotlin/studio/engine/DeadlineLoopTest.kt`

A blocking question with `choice.<pc>.deadline` starts its countdown when the player can answer it: focused, unlocked, idle. A clock he has not seen cannot beat
him. The director publishes `DeadlineState` at the start and again only on pause, resume and a change of policy. When it is spent it calls `expire(interaction)`
once; the session submits `Input.Timeout`. An answer that arrives in the very millisecond of the expiry loses. `hurry` and pace do not touch it. Pausing, the lock
screen, a gate and a recap stop it. It ends with its question. `ClockTrack` is the only place where a countdown is spent, for the stretch of P64.03 too.

Contract:
```kotlin
internal class ClockTrack { val nextDelayMs: Long; fun elapse(ms: Long); fun spentAt(ms: Long): Int? }
```

Done when:
- [JVM] DeadlineTest in virtual time: 8 seconds expire at 8,000 ms and not at 7,999; a choice sent at 8,000 is refused and the timeout option resolves; ten minutes paused at second 3 leave 5; Extended lasts 24 seconds; a change to Extended at second 4 leaves 12; three publications in all for one pause; receipts and presence that fire meanwhile cost it nothing
- [JVM] every test of `:engine` that passed before passes

## P64.03 [U] :engine: A stretch in real time

Depends on: P64.02. Builder W1.

Files: `engine/src/main/kotlin/studio/engine/director/SpanRun.kt`, `engine/src/test/kotlin/studio/engine/SpanRunTest.kt`, `engine/src/test/kotlin/studio/engine/SpanEdgeTest.kt`

When the item of a `RealtimeSpan` is reached the phone keeps real time: a story minute lasts `cap / minutes`. A timed item appears at its moment. Typing,
gaps and speech before it are cut to fit and never push it. An untimed item follows the one before it after the short gap. An item that is already late comes at
once. The span ends when an item timed at or after its end is shown, or when its time is spent. A question inside dies with the span if its own time is longer. In a
span nothing waits for focus, except a call that rings. Under Untimed, at the player's pace (`cap` absent) and with `Pace.INSTANT` the story keeps its ordinary
rhythm; the first two still publish the span, so that the evening has its clock.

Done when:
- [JVM] SpanRunTest in virtual time: items due at 60 and 120 seconds appear exactly then with a long typing before each; `hurry` and FAST change nothing; a pause of ten minutes at second 30 leaves 90; Extended lasts 360 seconds; a message for a chat that is not open arrives in time and does not stop the span; a question left open at the end times out at 120; under Untimed it waits for ever and the world is the same

## P64.04 [S] :engine: Time survives, and time that waits

Depends on: P64.02, P64.03, S02's save format 3. Builder W1.

Files: `engine/src/main/kotlin/studio/engine/director/DirectorSnapshot.kt`, `engine/src/test/kotlin/studio/engine/TimePolicyTest.kt`

What is left of a deadline and of a stretch is saved and comes back within a millisecond of what the player saw. `TitleSession.setTimePolicy` works at any
moment. `TitleSession.letPass(expected)` issues the same `Input.Timeout` and works only under Untimed, only for the question on the screen.

Contract:
```kotlin
// TitleSession
public fun setTimePolicy(policy: TimePolicy)
public fun letPass(expected: SessionState, completed: (Boolean) -> Unit = {})
// DirectorSnapshot.clocks, saved since format 1.4. Milliseconds of TimePolicy.Extended, so that no policy rounds them.
@Serializable public data class Clocks(
    val question: Int? = null, val questionMs: Long = 0, val questionTotalMs: Long = 0,
    val stretch: Long? = null, val stretchEnd: Long = 0, val stretchMs: Long = 0, val stretchTotalMs: Long = 0,
)
```

Done when:
- [JVM] TimePolicyTest: save and restore at second 5 of 8 leaves 3; a save without the field restores as today; `letPass` under Standard does nothing, under Untimed gives the journal a real timeout would; killing the process at the last millisecond expires at once after the restore, once

## P64.05 [U] :script:compiler: :script:model: Bound and proved

Depends on: P64.01, S01's split of `BindingFile`. Builder W1.

Files: `script/compiler/src/main/kotlin/studio/script/compiler/bind/ClockBinding.kt`, `script/model/src/main/kotlin/studio/script/model/PacingProfile.kt`, `script/compiler/src/test/kotlin/studio/script/compiler/ClockBindingTest.kt`, `docs/bindings.md`

`choice.deadline` is seconds, as today, or a story time (`"06:00"`): then the compiler turns the minutes left into seconds with the title's curve inside its range (25 to 90)
unless `seconds` says otherwise. `stage.realtime = { until = "21:15", cap = 120 }` opens a stretch, `cap` absent means the player's pace. Title values with their defaults:
one timed stretch an episode, at most 150 seconds, at least 60; stretches at the player's pace are not counted. Refused: a deadline on a question that can be tried again,
one that has passed, a timeout that leads nowhere, a scene away or a retry question inside a timed stretch, an end before its beginning.

Done when:
- [JVM] ClockBindingTest: one case for every refusal, with its code and line; the season's shape (one chapter with three stretches, two at the player's pace) compiles; old packs are byte for byte the same

## P64.06 [S] :sim: The robot lets time run out

Depends on: P64.04, P64.05, P64.24's title. Builder W1.

Files: `sim/src/main/kotlin/studio/sim/WaitPolicy.kt`, `sim/src/test/kotlin/studio/sim/WaitPolicyTest.kt`

At a question with a deadline the robot sometimes does nothing, with a seeded chance. Coverage counts a timeout as an outcome and names a deadline whose timeout was never taken.

Done when:
- [SIM] on `p64` in 200 runs every timeout is taken and no run is stuck; the sets of end worlds under the three policies are equal

## P64.07 [U] :script:compiler: A call, from the plain script

Depends on: P64.01. Builder W2.

Files: `script/compiler/src/main/kotlin/studio/script/compiler/resolve/CallResolver.kt`, `script/compiler/src/main/kotlin/studio/script/compiler/sem/DefaultGrammar.kt`, `script/compiler/src/test/kotlin/studio/script/compiler/CallResolverTest.kt`

New event `call.incoming`: `Incoming voice call · <who>` and `Incoming video call · <who>`. `@ CALL · <who>` is a thread of kind CALL whose one member is that contact, hosted by the
title's app of kind `calls`, or by the phone itself (`calls`) when it declares none. Problems, each with its line: a call that never ends, a second call while one is open, a call with nobody
in the cast, an end without its call (a note, not an error: it happened off the screen). Every system line of the six old episodes is read exactly as before.

Done when:
- [JVM] CallResolverTest: the call of the writer's example compiles to ring, line, end with 52 seconds; each problem once; the old episodes' packs are byte for byte the same

## P64.08 [U] :engine: One call at a time

Depends on: P64.07. Builder W2.

Files: `engine/src/main/kotlin/studio/engine/director/CallTrack.kt`, `engine/src/main/kotlin/studio/engine/director/CallBook.kt`, `engine/src/test/kotlin/studio/engine/CallTrackTest.kt`

`DirectorState.call` follows the revealed events: Idle, Dialing, Ringing, Connected, Ended, on the pattern of `PresenceTrack`, rebuilt by the same replay after a restore. `elapsedMs` maps the spoken
lines onto the written length, so that the clock on the screen lands on 0:52 when she hangs up. A missed call never rings. An end without a call changes nothing.

Done when:
- [JVM] CallTrackTest: every state of an answered, a dialled, a missed and an unended call; the state after a restore at every step equals the live one; elapsed time never runs backwards and ends on the written length

## P64.09 [U] :engine: What a call feels like

Depends on: P64.03, P64.08. Builder W2.

Files: `engine/src/main/kotlin/studio/engine/director/CallPlayback.kt`, `script/model/src/main/kotlin/studio/script/model/SpeechProfile.kt`, `engine/src/test/kotlin/studio/engine/CallPlaybackTest.kt`, `script/model/src/test/kotlin/studio/script/model/SpeechProfileTest.kt`

The ring comes over whatever is open and never waits for the caller's chat. It lasts at least two cycles of three seconds and is not hurried. When a spoken line follows, it rings until the player takes
the call; after six cycles it rests in the status bar, and the story goes on waiting. A line lasts as long as it is spoken (`SpeechProfile`, 150 words a minute, a breath at a full stop, half a second
before an answer); there are no typing dots. A tap goes on. The player's own line stands ready without being typed. After the last word the line closes, stays 1.8 seconds, and the phone is free. A dialling event
marked `hand` waits until the player calls. A ring followed by nothing but a length passes as a lapse of 4 seconds.

Contract:
```kotlin
@Serializable data class SpeechProfile(val wordsPerMinute: Int = 150, val answerPauseMs: Int = 500, val stopPauseMs: Int = 250) { fun durationMs(text: String): Long }
```

Done when:
- [JVM] CallPlaybackTest in virtual time: a ring not answered for ten minutes is still ringing and nothing was revealed; the first word comes 500 ms after the answer; 30 words last 12 seconds; a tap ends the wait and never two lines; the player's line needs one tap; two free seconds after the end the chat goes on; the world equals the VM's own

## P64.10 [S] :engine: What a call leaves behind

Depends on: P64.08, S02's story index. Builder W3.

Files: `engine/src/main/kotlin/studio/engine/query/CallLog.kt`, `engine/src/main/kotlin/studio/engine/query/CallRoles.kt`, `engine/src/test/kotlin/studio/engine/CallLogTest.kt`

`callLog(state)`: every call of the season in story order, with direction, person, minute, length, and whether it was missed or kept; missed ones not yet seen. The words of a call are in no search result, no
quotable message and no chat row, unless it is kept. Then all three find them, under the call.

Done when:
- [JVM] CallLogTest: five kinds of call, two episodes, one restore; a word that was only spoken is found nowhere; the same word in a kept call is found once

## P64.11 [S] :script:compiler: A choice on a ringing phone, and a hand on the button

Depends on: P64.07, P64.05. Builder W2.

Files: `script/compiler/src/main/kotlin/studio/script/compiler/bind/CallBinding.kt`, `script/compiler/src/test/kotlin/studio/script/compiler/CallBindingTest.kt`, `docs/bindings.md`

`choice.ring = 6` (cycles) and `choice.option.call = "answer" | "decline" | "message" | "ringout"`. A ring sets the deadline (cycles times three seconds) and makes the `ringout` option its timeout. Each option has one role, no role
twice, `message` only where the label is sent as text, `ringout` only with a ring. `stage.hand = "call"` only on a dialling event, for a call the title can place. The same choice without a phone layer is an ordinary sheet.

Done when:
- [JVM] CallBindingTest: each refusal with its code; the bound pack has the same structure hash as the unbound one

## P64.12 [U] :apps:calls: A call comes in

Depends on: P64.09, P64.11, `:apps:calls`. Builder W3.

Files: `apps/calls/src/main/kotlin/studio/apps/calls/IncomingCall.kt`, `apps/calls/src/main/kotlin/studio/apps/calls/CallsPlugin.kt`, `apps/calls/src/test/kotlin/studio/apps/calls/IncomingCallTest.kt`, `apps/calls/src/test/kotlin/studio/apps/calls/IncomingCallShotsTest.kt`

A quiet dark screen of our own: the name large, one line "voice call", the picture breathing with the ring in the draw phase. One control travels: up answers, down declines; a tap on either end does the same, for a hand that
cannot slide. What the story does not offer is drawn and gives a small shake. `message` opens the lines the writer wrote and nothing else. Three dots fill while the ring runs out; no number counts down. Back does not refuse the call: it
shrinks to the chip.

Done when:
- [JVM] IncomingCallTest: each role sends its one choice, once; an inert control sends nothing; 0 recompositions in ten seconds of ringing; the whole screen by semantics actions
- [SHOT] contact, unknown number, message sheet, font 1.5 on 360 dp, dark and light, reduced motion

## P64.13 [U] :apps:calls: On the line

Depends on: P64.12. Builder W3.

Files: `apps/calls/src/main/kotlin/studio/apps/calls/OpenCall.kt`, `apps/calls/src/main/kotlin/studio/apps/calls/Captions.kt`, `apps/calls/src/test/kotlin/studio/apps/calls/OpenCallTest.kt`, `apps/calls/src/test/kotlin/studio/apps/calls/OpenCallShotsTest.kt`

Dialling, connected, ended, lapse: one screen that changes, not four. Her words appear at the size of a voice and stay for two lines. While the call stands her earlier words can be pulled down over the picture and read again, and they go when the call goes; under Extended a line
stays three times as long, under Untimed it stays until a tap. When it is the player's turn her picture settles, a slow breath, and his line stands at the bottom: "tap to
say". Mute, keypad and speaker are furniture. The clock runs between the two times the engine gives. After the end the length stays, and the screen lets go.

Done when:
- [JVM] OpenCallTest: a caption per line, polite and once for a screen reader; saying a line sends one input; the timer recomposes nothing; a lapse shows at least ten times and lands on the written length
- [JVM] OpenCallTest: a line that has gone is read again while the call stands and is nowhere after it; three times as long under Extended; under Untimed nothing goes without a tap
- [SHOT] calling, her turn, my turn, a choice over the call, ended, lapse; font 1.5 on 360 dp

## P64.14 [U] :ui:phone: A call over everything, and the way back

Depends on: P64.12, S02 for `StoryPhone`. Builder W3.

Files: `ui/phone/src/main/kotlin/studio/ui/phone/call/CallLayer.kt`, `ui/phone/src/main/kotlin/studio/ui/phone/call/CallChip.kt`, `ui/phone/src/test/kotlin/studio/ui/phone/CallLayerTest.kt`

A layer above apps, tools and lock screen, below system dialogs. The player may leave a call: it goes on ringing or waiting in the chip, never speaking to nobody. A tap returns. A banner falls over a call as over any app. When the call is over he is
where he was.

Done when:
- [JVM] CallLayerTest: over a chat, over the lock screen, over an open question; back shrinks it and the engine's state is the same; the route after the call equals the route before

## P64.15 [S] :ui:phone: The clock you can see

Depends on: P64.02, P64.03. Builder W1 (the line and the ring), L (the first countdown).

Files: `ui/phone/src/main/kotlin/studio/ui/phone/clock/Fuse.kt` with the ring, the three choices and the first countdown beside it, `app/src/main/kotlin/studio/app/book3/PlayerClock.kt` (the line in the settings), `ui/phone/src/test/kotlin/studio/ui/phone/FuseTest.kt`, `ui/phone/src/test/kotlin/studio/ui/phone/FirstCountdownTest.kt`

For everybody who shows a countdown (63, 65, 70, 71): `rememberFuse(deadline)` returns a fraction that is read only in the draw phase; `FuseLine` drains over it, takes the alert colour in the last fifth and a mark that is not colour. `MinuteRing` runs around the status clock
once a story minute. Under Untimed there is no line, and `LetItPass` stands as the last option in the writer's order. No digits, nothing flashes. Ten ticks in the last minute, five in the last five seconds, by touch.
With a screen reader or switch control on, a title begins under Untimed and says so in one line with the way back; everybody else meets the three choices beside the
first countdown of a title, before it runs, and again in the settings.

Done when:
- [JVM] FuseTest: a full drain recomposes nothing; it stops with the app; reduced motion steps in tenths; `LetItPass` sends one input
- [JVM] FirstCountdownTest: a screen reader begins Untimed and is told so once; without one the three choices stand before the first countdown runs, once for a title; the settings change it later
- [SHOT] full, half, last fifth, untimed, minute ring

## P64.16 [S] :apps:calls: The ring, and one voice at a time

Depends on: P64.08, S04's `TitleSound.lease`. Builder L.

Files: `apps/calls/src/main/kotlin/studio/apps/calls/sound/CallTone.kt`, `apps/calls/src/main/kotlin/studio/apps/calls/sound/CallSound.kt`, `apps/calls/src/test/kotlin/studio/apps/calls/sound/CallToneTest.kt`, `apps/calls/src/test/kotlin/studio/apps/calls/sound/CallSoundTest.kt`

Two tones of our own and one beat: twice, then quiet, three seconds. The sound keeps the beat and the picture breathes with it. The ring is felt as well; the other end is only heard. A silent phone stays silent, one that vibrates is
only felt, and it is asked at each ring. A small click when the line opens and when it closes. One voice at a time is S04's lease, so nothing here owns the voice a second time: the call holds it from the ring to the end, and a note
that was speaking stops. When a real call takes the sound away the story call is on hold: the room says so, the story stands, a tap goes on.

Done when:
- [JVM] CallToneTest: the beat, a new round after a break, the ringer is asked at each ring, the clicks
- [JVM] CallSoundTest: starts and stops with the call; nothing sounds behind another app; a phone that vibrates is felt and not heard
- [DEV] `tools/device/call-interrupt.md` played with a real incoming call

## P64.17 [S] :apps:calls: The phone app

Depends on: P64.10, P64.14. Builder W3.

Files: `apps/calls/src/main/kotlin/studio/apps/calls/CallLogScreen.kt`, `apps/calls/src/main/kotlin/studio/apps/calls/PersonCalls.kt`, `apps/calls/src/test/kotlin/studio/apps/calls/CallLogScreenTest.kt`, `apps/calls/src/test/kotlin/studio/apps/calls/CallLogShotsTest.kt`

Recents and people, for a title that has an app of kind `calls`. Missed calls by a glyph and a word, not by colour alone. The button in a conversation's header places the call the story waits for. When it waits for none the phone rings unanswered for three cycles,
says "no answer", and the engine is never told; after three tries it says so at once.

Done when:
- [JVM] PhoneAppTest: the badge falls when the log is seen, and stays down after a restore; calling somebody the story did not ask for leaves journal and world hash untouched
- [SHOT] recents, a person, empty, font 1.5

## P64.18 [U] :script:compiler: A face for a call

Depends on: P64.07, P64.19, S01's `clip` asset kind. Builder W2.

Files: `script/compiler/src/main/kotlin/studio/script/compiler/bind/VideoCallBinding.kt`, `script/compiler/src/test/kotlin/studio/script/compiler/VideoCallBindingTest.kt`

`[[call]] at = ...` with `still`, `kept` and `[[call.piece]] at, clip, loop`. A looping piece is the face that waits: one at the beginning is enough for a whole call, another one changes her mood from there on. A spoken piece
carries her lines up to the next piece, a fork or his turn, and falls back to the face by itself. The compiler writes the length of each clip (`ms`) beside it. It checks that every piece stands inside its call, that a line has at
most one, that a face stands in front of every point where the player thinks, that no fork lies inside a piece, that a filmed call has a still, and that every speaker who is filmed has the owner's yes in the cast file. It lists the
seconds of film per road.

Done when:
- [JVM] VideoCallBindingTest: each refusal with its code; the call without its pictures has the same ops, interactions and structure hash

## P64.19 [U] :script:model: :engine: :apps:calls: Joined at the choice

Depends on: P64.01, S04's `ClipSequence`. Builder L.

Files: `engine/src/main/kotlin/studio/engine/director/FilmTrack.kt`, `script/model/src/test/kotlin/studio/script/model/CallReelTest.kt`, `engine/src/test/kotlin/studio/engine/FilmTrackTest.kt`, `apps/calls/src/test/kotlin/studio/apps/calls/video/CallFilmTest.kt`

The film never chases the story. The director knows how long a pass of the waiting face is, and lets the player's own line last until the pass that ends closest to it: she listens while he speaks, and answers on the frame where the face ends.
Her captions share the length of their piece, with the camera on or off, so that both forms take the same time. Whoever hurries gets a cut, and only then. A clip that is missing or broken is the still, and the next good one brings the film back.

Done when:
- [JVM] CallReelTest: the next pieces on each road, the lines of a piece; FilmTrackTest: every joint of a long call is hit, a new mood waits until she has spoken, no film changes no wait
- [JVM] CallFilmTest with S04's fake engine: over every road the frame after a joint is frame 0 of the next piece, on one and the same surface; a missing and a broken clip

## P64.20 [U] :apps:calls: The face

Depends on: P64.13, P64.19. Builder W3.

Files: `apps/calls/src/main/kotlin/studio/apps/calls/video/FilmedCall.kt`, `apps/calls/src/main/kotlin/studio/apps/calls/video/OwnTile.kt`, `apps/calls/src/test/kotlin/studio/apps/calls/video/FilmedCallTest.kt`, `apps/calls/src/test/kotlin/studio/apps/calls/video/FilmedCallShotsTest.kt`

The same call screen with her face behind it, captions always on a ground that carries them. The player's own picture is a dark tile that he can put into any corner: he is not shown. "Camera off" is one button, before and during the call, and remembered for the title. Small phones, a full budget
and "no video" start with it off, and nobody is told that he misses something.

Done when:
- [JVM] FilmedCallTest: switching the camera at any moment changes no engine state; the hash at the end is the voice-only one
- [SHOT] her turn, my turn, a choice, own tile in four corners, camera off

## P64.21 [U] :apps:calls: :surfaces: Hold it up to the camera

Depends on: P64.20, P64.13. Builder L.

Files: `apps/calls/src/main/kotlin/studio/apps/calls/ShowThing.kt`, `apps/calls/src/test/kotlin/studio/apps/calls/ShowThingTest.kt`

A question answered with a pin, asked inside a call. The pins stand below, one is lifted into the player's own tile, and letting go shows it to her: `Input.Present`, as in a chat. A voice call says "describe it" and does the same. Tap, tap works as well as the drag.

Done when:
- [JVM] ShowThingTest: one gesture, one input; a wrong pin gives her answer in the call; without a camera the same worlds

## P64.22 [U] :apps:social: The room that does not wait

Depends on: P64.03, P64.15, S09's `StreamDef`. Builder W1.

Files: `apps/social/src/main/kotlin/studio/apps/social/live/LiveRoom.kt`, `apps/social/src/test/kotlin/studio/apps/social/LiveRoomTest.kt`

A clip runs against the stretch: its frame is a function of the time left, so that coming back shows where the room is now, not where he left it. Comments and the number of viewers come from script beats alone. There is no pause. It ends at its minute, whichever app is in front. Without video: a still, the captions and the comments.

Done when:
- [JVM] LiveRoomTest: ends at 120 seconds from three different apps; leaving for 40 seconds skips 40 seconds of film; a count nobody wrote is never shown
- [SHOT] with film, without, in the small window, over a chat

## P64.23 [S] :apps:calls: A call that was kept

Depends on: P64.10, P64.20, S04's player. Builder L.

Files: `apps/calls/src/main/kotlin/studio/apps/calls/KeptCall.kt`, `KeptWords.kt` and `KeptCallScreen.kt` beside it, `apps/calls/src/test/kotlin/studio/apps/calls/KeptCallTest.kt`

A kept call opens from the log and from its pin: her words with their times, the film with the tools of 54 when there is one. A line or a frame can be pinned and shown.

Done when:
- [JVM] KeptCallTest: opens at the line of its pin; a line of a kept call resolves a proof on `p64`; a call that was not kept offers nothing

## P64.24 [U] titles: The title `p64`, and the player's walk

Depends on: each form's own pocket. Builder W2 for the title, L for the walk.

Files: `titles/_fixtures/p64/**`, `app/src/test/kotlin/studio/app/P64WalkTest.kt`

A small made-up title that grows with each pocket and holds every form once. The walk is made by somebody who built none of its screens: by hand, by semantics alone, with the camera off, with time that waits, at font 1.5, with a restore in the middle of each call.

Done when:
- [SIM] the robot plays it with no dead end in the pocket that adds each form
- [JVM] P64WalkTest: ten walks, ten hashes equal to their engine-only twins

## P64.25 [S] docs: Gate and report

Depends on: all. Builder L.

Files: `docs/book3/phase-64-report.md`, `docs/book3/ledger/s10.csv`

One page: what is there, the measured numbers, what waits for a phone, for faces, for the story.

Done when:
- [BUILD] the wider set after the last join, with counts before and after
- [DOC] the report names every check that did not run
