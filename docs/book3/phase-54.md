# Phase 54 · Camera walls, sync and capture

**Goal.** One clip is a witness. Four cameras over the same ten minutes are a map of who could not have done it. The player follows a
man out of one frame, says where he will come in, and he does. Or the corridor stays empty, and that is worse.

**After this phase** a wall of two to six cameras opens from a message and runs on one clock. The player drags one line and all of it moves,
follows somebody from frame to frame, finds that one camera's clock is wrong and slides it right, marks the minutes nobody saw, and
keeps a frame, a stretch or a gap to lay before somebody. A single film can be answered inside: this moment, from here to here, this
thing. Two takes run in step until the eye finds what moved. Without a decoder, without sight or without sound the same answers are given.

**Exit gate**
1. Every camera of a wall shows the frame of one shared millisecond, at every position and after every drag: 0 frames apart. [JVM]
   On a phone within one frame on the middle tier and three on Lite. [DEV]
2. Ten minutes with the wall open: never more than one decoder on Lite and two anywhere, every one given back on leaving. [JVM]
   Memory under the Phase 47 limit. [DEV]
3. A gap that no camera covers, kept on the fixture title, wins a proof. [SIM]
4. Every question of the fixture is solved three times: by hand, from stills only, and through the described list alone. [SIM, SHOT]
5. The robot plays the fixture on every road: 0 stuck states; no name of a camera, a thing or a mark leaves the pack before its message has come. [SIM]

**Reads** `survey/media-render.md`, `survey/book2-b.md`, `CONTRACT.md` 2 to 6, `docs/chat-motion.md`, Book 2 phases 48, 26, 27 through
`tools/book3/book2.sh`, `phase-67.md` for `Span`, `phase-69.md` for `FloorPlan`.

**Stands on** `Body.Media`, `Body.Doc`, `ImageRegion`, `Target.Hotspot`, `Target.Sequence`, `SurfacePlugin`, `ResolveTool`, `VisibleToolOptions`, `TitleSound`,
`PackDataSource`; from the foundation `EpisodePack.tables`, `Moment`, `Stretch`, `Span`, `ToolKinds`, `PlayerPin.part` (S02), `TableSpec`, the asset
kind `clip` (S01), `P54Wiring.kt` and the lexicon file of the phase (S11), `FloorPlan` (S13).

**Gives** `studio.media.video.api` (`VideoEngine`, `ClipPlayback`, `ClipSequence`, `ClipRole`, `ClipRef`), `FakeVideoEngine`, `ClipSurface`, `VideoSlot`; in
`studio.script.model.story` `FrameClock`, `FilmDef`, `FilmTable`, `MomentMark`, `HeardLine`, `WallSpec`, `WallTable`, `WallClock`; the lease of the speech slot.

## Decisions of this phase

- **A camera records only when something moves**, as real ones do. A feed is an empty view, a few short films at their minutes, and dark
  spans. An hour on six cameras weighs as much as its few films, one large picture decodes, the small ones show their stills.
- **One line under the finger.** Each camera has one lane: its picture, and the marks where something moved. One line crosses all of them.
  Between two events the clock races, 1.2 seconds for any quiet stretch; with less motion it jumps.
- **The empty corridor is the answer.** The player touches the way out and picks the camera. The wall goes there and runs on. Right: he walks
  in. Wrong: nobody comes. No buzzer, no red. The way he went is drawn, and that drawing is what is submitted.
- **A wrong clock is found, not told.** Lanes lie by the time each camera prints. The player slides one until a door closes on two
  cameras at once. Set right, a hole may open across the wall that was not there before.
- **Printed time is drawn by us**, not burnt into the film, so it stays sharp, can be wrong by story, and can be read out.
- **Zoom ends where the pixels end:** at most three times, and never past one film pixel for one screen pixel. No line says "enhance".
- **Seconds and frames, never "warm or cold".** A touch on nothing rings nothing and costs nothing until it is given as the answer.
- **No new target where an old one says it.** A camera is `Hotspot(wall, camera)`, a thing in a film `Hotspot(film, thing)`, a trail a `Sequence` of
  cameras, a gap `Span` of S12 with the wall as its lane. Only `Moment` and `Stretch` are new.
- **Fair or refused.** The compiler turns down a question that needs a steady hand or a decoder.

Order: 01, 02 · then side by side 03 to 06 (A), 07 to 11 (C), 12 to 16 (B) · 17 to 19 (A), 20, 21 (B) · 22, 23 (L) · 24 (C) · 25 (L).
Ring: A checks C, B checks A, C checks B; whoever checks breaks the code once and sees the test fall. L looks at every picture.

---

## P54.01 [U] :media:video: The seam and its fake

Files:
- `media/video/src/main/kotlin/studio/media/video/api/VideoEngine.kt`
- `media/video/src/main/kotlin/studio/media/video/host/ClipSurface.kt`
- `ui/phone/src/main/kotlin/studio/ui/phone/plugin/VideoSlot.kt`
- `media/video/src/test/kotlin/studio/media/video/FakeVideoEngineTest.kt`

Builder L.

P48.03 with three additions: roles `MAIN`, `SECOND`, `NEXT`; a sequence whose pieces join; the number of decoders as a value. The time is ours: a
clip without a decoder keeps its place and its frame, so no answer ever depends on a decoder. The fake runs the same clock as the real one.

Done when:
- [JVM] FakeVideoEngineTest: no decoder, one, two; a permit lost in the middle; a looping piece ends its pass and gives way; a late piece starts at once
- [BUILD] `ClipSurface` and `VideoSlot` compile

## P54.02 [U] :script:model: A film and a wall as data

Depends on: P54.01

Files:
- `script/model/src/main/kotlin/studio/script/model/story/Films.kt`
- `script/model/src/main/kotlin/studio/script/model/story/Walls.kt`
- `script/model/src/main/kotlin/studio/script/model/story/WallFaults.kt`
- `script/model/src/test/kotlin/studio/script/model/story/WallTableTest.kt`

Builder L.

`films` and `walls` in `EpisodePack.tables`. Frames everywhere, seconds only in what the writer types. `faults()` says in the writer's words what does
not hold together: two films of one camera at once, a film longer than the wall, a way out that leads to itself or to one camera only.

Done when:
- [JVM] WallTableTest: both tables come back from JSON the same; every fault has its own case; a table from a later version is refused, not guessed

## P54.03 [U] :script:model: One clock for every camera

Depends on: P54.02

Files:
- `script/model/src/main/kotlin/studio/script/model/story/WallClock.kt`
- `script/model/src/test/kotlin/studio/script/model/story/WallClockTest.kt`

Builder L, checked by A.

What every camera shows at one millisecond of the shared line. The line `at` is the printed time as the player has laid the lanes:
printed = at + shift, true = at + shift - fastMs. A camera with `known` starts with shift = fastMs, every other with 0; it is right when shift = fastMs.
A film ends on its last frame and the empty view comes back; before the first and after the last millisecond of the wall a camera is `Outside`,
which is not dark. Integer sums only, no drift, no state.
A camera cut its record by the clock it prints, so a wrong clock covers other true minutes than its neighbours: its lane looks like all others until it is set right, and
only then an end of it is empty.

Contract:
```kotlin
public class WallClock(wall: WallSpec, films: FilmTable) {
    public val places: LongRange
    public fun picture(feed: WallFeed, place: Long): FeedPicture      // Quiet, Film(film, frame), Dark, Outside
    public fun printed(feed: WallFeed, place: Long): Long
    public fun shifted(feed: WallFeed, ms: Long): WallClock
    public fun right(): WallClock
}
```

Done when:
- [JVM] WallClockTest: six cameras at 10,000 positions, each camera shows the frame of the same true millisecond once all are right, 0 frames apart; a camera four minutes fast; a film that crosses the end of the wall; shift there and back gives the first picture again

## P54.04 [U] :script:model: Lanes, quiet and the hole

Depends on: P54.03

Files:
- `script/model/src/main/kotlin/studio/script/model/story/WallLanes.kt`
- `script/model/src/test/kotlin/studio/script/model/story/WallClockTest.kt`

Builder L, checked by A.

The lane of a camera: its films, dark spans and quiet, in order and without holes. `next` and `before` from any place to the nearest film of any
camera, `busy` while there is one. `holes`: where every camera is dark at once, in the time of the line as it lies now; `Outside` never counts as dark. A hole becomes `Span`
with the lane named after the wall, its start rounded down and its end up to a whole minute. The same gap on S12's timeline is the same target.

Done when:
- [JVM] WallClockTest: with one clock wrong there is no hole, set right there is one of the declared minutes, and not one minute more; a camera whose record ends early makes no hole; random walls against a slow count millisecond by millisecond

## P54.05 [U] :script:model: Following somebody from frame to frame

Depends on: P54.04

Files:
- `script/model/src/main/kotlin/studio/script/model/story/WallTrail.kt`
- `script/model/src/test/kotlin/studio/script/model/story/WallClockTest.kt`

Builder L, checked by A.

A trail is where the player looked for somebody: cameras in order, each with the moment he left the one before. `behind(exit)` gives the cameras
behind a way out in the order of the wall and never of the truth. `follow(from, place, to)` goes on, or starts anew from another camera, `back()` takes the last
step off, a camera can come twice. Every way out can be used at any time, somebody there or not, so that trying teaches nothing by itself.
The answer is `Sequence(Hotspot(AssetId(wall.id), feed.id), …)` from the first camera to the last.

Done when:
- [JVM] WallClockTest: a right way, a wrong way and back; six cameras in a ring; the answer of the wrong trail differs from the declared one and is no error

## P54.06 [U] :engine: Answers in time

Depends on: P54.04, P54.05, S02's targets and `ToolKinds`

Files:
- `engine/src/main/kotlin/studio/engine/query/FilmQuery.kt`
- `engine/src/test/kotlin/studio/engine/FilmQueryTest.kt`

Builder A.

One tool, kind `film`, three pages: one film, two takes, a wall. The page asks what a question wants and is told the form only: moment, stretch, thing,
camera, way, gap; never the place. Three misses open the list. Nothing of a film or a wall is given out before its item is revealed, not its length,
not a label. A `Moment` fits within its tolerance; a `Stretch` when each end does, so one that merely contains the right one is another answer.

Done when:
- [JVM] FilmQueryTest: one frame inside and one outside each tolerance; a wall one item ahead gives null for everything; the third miss opens the list
- [SIM] FilmQueryTest: every declared answer of P54.11 matches itself

## P54.07 [S] tools: A film from a drawing, and the door for a real one

Files:
- `tools/video/make_film.py`
- `tools/video/intake.py`
- `tools/video/tests/test_make_film.py`
- `tools/video/tests/test_video_intake.py`

Builder C.

`make_film.py` draws a film from a short description (a room, figures that walk, doors) at no cost, the same bytes every time, in two sizes with
the same frames, a strip of stills and the empty view. `intake.py` measures what comes in: H.264, constant rate, first frame is a key frame and one at least every
half second, both sizes of equal length, called `<name>.mp4` and `<name>.large.mp4` for `assets/clip/e<N>/` (decision 29), no name of a place, a person or a device in the file. It repairs nothing silently.

Done when:
- [JVM] test_video_intake: both run on this computer; a film with a variable rate, one with sizes of different length and one with a place in its header are each refused by name

## P54.08 [S] :kernel or :script:compiler: Reading a film's header

Files:
- `script/compiler/src/main/kotlin/studio/script/compiler/assets/FilmHeader.kt`
- `script/compiler/src/main/kotlin/studio/script/compiler/assets/Mp4Boxes.kt`
- `script/compiler/src/test/kotlin/studio/script/compiler/FilmHeaderTest.kt`

Builder C.

Frames, rate, size, key frames, codec and stray names from the bytes of an MP4, in pure Kotlin, so that the compiler can hold the table against the
file. Broken bytes give a problem and never a crash; no length in the file is trusted before it is held against the size.

Done when:
- [JVM] FilmHeaderTest: the two made films agree with ffprobe; 2,000 broken copies give a problem within 50 ms each

## P54.09 [U] :script:compiler: Binding a film

Depends on: P54.02, P54.08, S01's `TableSpec`

Files:
- `script/compiler/src/main/kotlin/studio/script/compiler/film/FilmBinding.kt`
- `script/compiler/src/test/kotlin/studio/script/compiler/FilmBindingTest.kt`
- `docs/bindings/films.md`

Builder C.

`[[film]]` in seconds and parts of the picture: the file, what is seen, what is heard and by whom, things with their places. `moment(film, 12.4)`,
`stretch(film, 12, 15.5)`, `thing(film, door)` as answers. Words say what is to be seen and never what it proves: a line that holds the words of a right option is
refused. A film without words for the unseeing and the unhearing is refused in a release.

Done when:
- [JVM] FilmBindingTest: seconds become the right frames at 24, 25 and 30; a table that lies about its file is refused with both numbers

## P54.10 [U] :script:compiler: Binding a wall, and refusing the unfair

Depends on: P54.04, P54.05, P54.09

Files:
- `script/compiler/src/main/kotlin/studio/script/compiler/film/WallBinding.kt`
- `script/compiler/src/main/kotlin/studio/script/compiler/film/FairAnswer.kt`
- `script/compiler/src/test/kotlin/studio/script/compiler/WallBindingTest.kt`
- `docs/bindings/walls.md`

Builder C.

`[[wall]]`: when, which cameras, what each recorded and when, where one can leave and where that leads, whose clock is wrong. Refused, each with its own code
and what to change: an answer outside its film; tolerance under half a second; a stretch under one second; two options that touch; the first or last frame; a
thing not visible; a moment that falls between two stills without a mark of its own; a hole shorter than two minutes; a hole that exists already
while a clock is still wrong and unknown; a trail with a step no way out leads to.

Done when:
- [JVM] WallBindingTest: each refusal is raised by its own fixture and by no other; the good one passes
- [JVM] WallBindingTest: whatever passes can be answered from the stills alone, checked over every option

## P54.11 [S] titles/_fixtures/p54: A small story with a wall

Depends on: P54.06, P54.10

Files:
- `titles/_fixtures/p54/title.toml`
- `sim/src/test/kotlin/studio/sim/P54FixtureTest.kt`

Builder C.

Dull names. Four cameras, one of them four minutes fast, one hole of five minutes, one man followed through three of them, one film with a moment, a
stretch and a thing, two takes in which one object moved, a proof won with the kept hole, and a wrong answer for each that the story goes on from.

Done when:
- [SIM] P54FixtureTest: the robot takes every option, misses each question three times and takes the list: 0 stuck, same hash twice

## P54.12 [U] :media:video: One owner of the decoders

Depends on: P54.01

Files:
- `media/video/src/main/kotlin/studio/media/video/host/rules/StudioVideo.kt`
- `media/video/src/main/kotlin/studio/media/video/host/rules/FilmPlayback.kt`
- `media/video/src/test/kotlin/studio/media/video/StudioVideoTest.kt`
- `media/video/src/test/kotlin/studio/media/video/StudioVideoOrdersTest.kt`

Builder B.

Everything between the seam and a player: roles, permits, takeover from NEXT to MAIN, joined pieces, the speech slot. A decoder is given back before
another is asked for; leaving, the screen going off and the system asking for memory give back all. A film never silences a call: while a call has the voice a
film plays without sound and its words stand below it (decision 36). The deck behind it is an interface with a fake.

Done when:
- [JVM] StudioVideoOrdersTest: with one, two and no permits, 5,000 random orders never hold more than allowed and end with none held; the lease is given back when its owner dies

## P54.13 [U] :media:video: The real player and the exact frame

Depends on: P54.12

Files:
- `media/video/src/main/kotlin/studio/media/video/exo/ExoDeck.kt`
- `media/video/src/main/kotlin/studio/media/video/host/rules/FilmNumbers.kt`
- `media/video/src/main/kotlin/studio/media/video/host/rules/DecoderBudget.kt`
- `media/video/src/test/kotlin/studio/media/video/FilmNumbersTest.kt`

Builder B.

ExoPlayer from the pack, straight from the file. While the finger moves the still stands in and the player is asked for the exact frame, one wish at a time and
always the newest: our films have a key frame every half second, so the exact frame costs little more than the nearest key and is never the wrong one.
A codec that fails is tried once in the small size, then the film goes on as stills on its running clock, so no answer changes. `Failed` is only for a film that
is not there or cannot be read. No sound but MAIN's. One function says how many decoders this phone lends us from its tier and its memory: none under 1.5 GB, two
from 5 GB unless the tier is LOW, else one. A film in a sealed pack plays from the middle without being opened as a whole (decision 32).

Done when:
- [JVM] FilmNumbersTest: 0, 1 and 2 decoders at each side of every border of tier and memory; the frame of a time at 24, 25 and 30 a second
- [BUILD] it compiles
- [DEV] the exact frame stands within 200 ms of lifting the finger on the middle tier

## P54.14 [U] :media:video: Two takes in step

Depends on: P54.12

Files:
- `media/video/src/main/kotlin/studio/media/video/time/InStep.kt`
- `media/video/src/main/kotlin/studio/media/video/host/rules/TakesInStep.kt`
- `media/video/src/test/kotlin/studio/media/video/TakesInStepTest.kt`

Builder B.

Two clips, one clock, an offset between them. Drift is measured every half second and taken back by speed, at most two percent, by a jump only beyond four
frames. With one decoder the second runs on stills.

Done when:
- [JVM] TakesInStepTest: with a clock that is 1.5 percent off, never more than one frame apart after the first second, over ten minutes

## P54.15 [U] :surfaces: The film page

Depends on: P54.01, P54.02

Files:
- `surfaces/src/main/kotlin/studio/surfaces/film/FilmPage.kt`
- `surfaces/src/main/kotlin/studio/surfaces/film/FilmStage.kt`
- `surfaces/src/main/kotlin/studio/surfaces/film/FilmStripBar.kt`
- `surfaces/src/test/kotlin/studio/surfaces/FilmPageTest.kt`

Builder B.

The film as large as the phone allows, the strip under the thumb, a tap on the picture stops and goes on, one step forward or back, what is heard as text.
Two fingers zoom to where the pixels end. The strip is dragged and the line stands still, so the thumb never covers what it looks for. Controls leave
after two seconds of play, never while it stands. Words, position and zoom survive a turn of the phone and a visit to the conversation.

Done when:
- [JVM] FilmPageTest: state test with the fake engine
- [SHOT] playing, standing, zoomed, without decoder, at 360 dp, dark and light, font 1.0 and 1.5

## P54.16 [U] :surfaces: Answering inside a film

Depends on: P54.06, P54.15

Files:
- `surfaces/src/main/kotlin/studio/surfaces/film/FilmAnswer.kt`
- `surfaces/src/main/kotlin/studio/surfaces/film/StretchEnds.kt`
- `surfaces/src/main/kotlin/studio/surfaces/film/FilmPlugin.kt`
- `surfaces/src/test/kotlin/studio/surfaces/FilmAnswerTest.kt`

Builder B.

The question stands above the film. A moment: stop, step, "this moment". A stretch: "from here", "to here", both ends can be moved, and it plays by itself before it
is given. A thing: touch it, a ring shows what was touched, another touch moves it. A final answer is held, or pressed and confirmed with a second tap: a hand that shakes or cannot rest can give it
too (PLAYER.md, 10). Every drag has a twin of two taps.

Done when:
- [JVM] FilmAnswerTest: a final answer goes in by holding and by press and confirm, and by nothing else; each form submits what stands on the screen; leaving with half a stretch and coming back keeps it; a touch on nothing submits nothing
- [SHOT] a moment, a stretch, a ringed thing, a held answer

## P54.17 [U] :surfaces: The wall

Depends on: P54.03, P54.04, P54.15's stage

Files:
- `surfaces/src/main/kotlin/studio/surfaces/wall/WallPage.kt`
- `surfaces/src/main/kotlin/studio/surfaces/wall/WallLane.kt`
- `surfaces/src/main/kotlin/studio/surfaces/wall/WallRail.kt`
- `surfaces/src/main/kotlin/studio/surfaces/wall/WallState.kt`
- `surfaces/src/main/kotlin/studio/surfaces/wall/CameraPicture.kt`
- `surfaces/src/main/kotlin/studio/surfaces/wall/WallFilm.kt`
- `surfaces/src/test/kotlin/studio/surfaces/WallPageTest.kt`
- `surfaces/src/test/kotlin/studio/surfaces/WallShotsTest.kt`
- `surfaces/src/test/kotlin/studio/surfaces/WallFilmTest.kt`
- `surfaces/src/test/kotlin/studio/surfaces/WallSample.kt`

Builder A.

From top to bottom: the question, the large camera (16 to 9, full width), its own film strip for the exact frame, five controls, then one lane of 60 dp for
each camera: its picture now (80 by 45 dp), its name, its events on a line. The lanes show the whole wall from first to last minute; the strip shows seconds. Two to four
cameras fit at 360 dp by 640, five and six scroll. A tap on a lane makes it large without moving time. Dragging over the lanes moves all cameras; the line catches softly
on events. Play runs one second a second and races through
quiet. The time of each camera is printed on its picture. Dark is dark with the camera's own words, never a loading ring.

Done when:
- [JVM] WallPageTest: a drag over 10,000 positions composes the lanes once, only the line and the pictures draw
- [SHOT] two, four and six cameras, one dark, one large

## P54.18 [U] :surfaces: Where did he go

Depends on: P54.05, P54.17

Files:
- `surfaces/src/main/kotlin/studio/surfaces/wall/WayOut.kt`
- `surfaces/src/main/kotlin/studio/surfaces/wall/TrailBar.kt`
- `surfaces/src/main/kotlin/studio/surfaces/wall/Walk.kt`
- `surfaces/src/main/kotlin/studio/surfaces/wall/LaneLine.kt`
- `surfaces/src/main/kotlin/studio/surfaces/answer/HeldAnswer.kt`
- `surfaces/src/test/kotlin/studio/surfaces/WayOutTest.kt`
- `surfaces/src/test/kotlin/studio/surfaces/WallHands.kt`
- `surfaces/src/test/kotlin/studio/surfaces/WayLookTest.kt`
- `surfaces/src/test/kotlin/studio/surfaces/HeldAnswerTest.kt`

Builder A.

Every way out has a thin mark at the edge of the picture, always, whoever is there. He walks to it. The player touches it, the picture steps back, the cameras he could enter light up, the rest dims. A touch, and that camera comes forward
from its lane while the clock runs on, racing through the empty seconds. He walks in, or nobody does. The way so far stands as a row of small pictures, the last
can be taken off. A plan of S13 is drawn when the title gives one; without it nothing is missing.

Done when:
- [SHOT] the whole movement as ten pictures, once right, once empty; with less motion as three
- [JVM] WayOutTest: the row of pictures submits the trail that was walked

## P54.19 [U] :surfaces: The clock that is wrong and the hole it hides

Depends on: P54.17

Files:
- `surfaces/src/main/kotlin/studio/surfaces/wall/LaneSlide.kt`
- `surfaces/src/main/kotlin/studio/surfaces/wall/HoleMark.kt`
- `surfaces/src/test/kotlin/studio/surfaces/LaneSlideTest.kt`
- `surfaces/src/main/kotlin/studio/surfaces/wall/WallState.kt`, `WallPage.kt`, `WallLane.kt`, `LaneLine.kt`, `Walk.kt`, `WayOut.kt`, `TrailBar.kt`
- `surfaces/src/test/kotlin/studio/surfaces/WallHands.kt`, `WallSample.kt`, `WallShotsTest.kt`, `WallFilmTest.kt`, `WallPageTest.kt`, `WayOutTest.kt`

Builder A.

Hold a lane and it lifts; slide it, and the printed difference stands beside it: "4 min 00 s". It catches softly on every whole minute, the right one like any
other, and the player sees it is right when a door closes on two cameras at once. Plus and minus one second for a finger that cannot hold. A hole across all lanes is drawn as one dark band; a touch marks
it, and it can be kept or given. The band is there whenever it is there: nothing announces it.

Done when:
- [JVM] LaneSlideTest: slid by finger, by buttons and by the described list gives one shift
- [SHOT] before, lifted, right, hole marked

## P54.20 [U] :surfaces: Two takes side by side

Depends on: P54.14, P54.16

Files:
- `surfaces/src/main/kotlin/studio/surfaces/film/TwoTakes.kt`
- `surfaces/src/test/kotlin/studio/surfaces/TwoTakesTest.kt`

Builder B.

Above one another on a tall phone, one strip, one line. Zoom and place are shared. Hold one picture and it lies over the other, half through, to see what
moved. A touch on either answers.

Done when:
- [SHOT] both, laid over, one on stills
- [JVM] TwoTakesTest: one drag moves both to the same millisecond

## P54.21 [S] :apps:chat, :apps:evidence: In the conversation, and kept

Files:
- `surfaces/src/main/kotlin/studio/surfaces/film/KeptPart.kt`
- `surfaces/src/test/kotlin/studio/surfaces/KeptPartTest.kt`

Builder B.

A film arrives as its picture with its length, a wall as four small pictures and its time, and both open where the player left them. A frame, a stretch and
a hole can be kept: on the board they are the still, or the band, with the time, and go into a proof like everything else kept.

Done when:
- [SIM] KeptPartTest: the kept hole wins the proof of P54.11 and a kept wrong stretch does not
- [SHOT] both rows, the three kept things

## P54.22 [U] :surfaces: Without sight, without sound, without a steady hand

Depends on: P54.16 to P54.20

Files:
- `script/model/src/main/kotlin/studio/script/model/story/SpokenFilm.kt`
- `surfaces/src/main/kotlin/studio/surfaces/film/FilmSpoken.kt`
- `surfaces/src/main/kotlin/studio/surfaces/wall/WallSpoken.kt`
- `surfaces/src/test/kotlin/studio/surfaces/FilmSpokenTest.kt`

Builder L.

The screen reader gets a list of what is seen, by time, for the camera in front, and gives every answer from it: choose "this moment", "from here", "to
here", a thing, a camera to go to, a clock to move, a hole to mark. It reads what is seen and never that it matters. What is heard is always written.

The list stands under the picture for everybody who opens it, on a film and on a wall. A touch on a line moves the picture there and nothing else;
the answer goes through the same buttons as everybody's. So there is one way to answer, and nothing in the list can be right or wrong.

Done when:
- [SIM] FilmSpokenTest: the fixture solved through that list alone
- [SHOT] font 2.0 in the three languages without a cut word

## P54.23 [S] :app: Wired

Depends on: all before

Files:
- `app/src/main/kotlin/studio/app/book3/P54Wiring.kt`
- `app/src/test/kotlin/studio/app/book3/P54WiringTest.kt`
- `docs/decisions/ADR-3054-video.md`

Builder L.

`VideoSlot`, the tool `film`, the pages. The app opens no player before a film is opened. ADR-3054: H.264 only, two sizes, a texture and not a window of its own, decoder permits.

Done when:
- [BUILD] `mountCheck` and the release build
- [DEV] budgets of the wall: frames, memory, start

## P54.24 [U] The player's walk

Depends on: P54.23

Files:
- `sim/src/test/kotlin/studio/sim/P54WalkTest.kt`

Walker C.
writes in the order it happened what was unclear, slow, ugly or gave the answer away. Everything he finds is repaired or named in the report.

Done when:
- [SIM] P54WalkTest: the walk with its pictures in `phase-54-report.md`
- [SHOT] the walk with its pictures in `phase-54-report.md`

## P54.25 [S] Gate and report

Depends on: P54.24

Files:
- `docs/book3/phase-54-report.md`

Builder L.

Done when:
- [DOC] `phase-54-report.md` on one page
- [BUILD] no finding that was not there before
