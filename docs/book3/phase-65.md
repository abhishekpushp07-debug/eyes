# Phase 65: Field kit: stakeouts, tails and raids

**Goal.** Detectives do not only read. They wait outside a building, follow a person, and go through a door at the right minute. Three
scenes a title can use, each decided by reading and judgement, never by the speed of a thumb. This file also holds the build half of the
foundation of Book 3 (P65.01 to P65.07), because the same crew keeps the join.

**After this phase.** The player watches a gate over a stretch of story time and keeps the frame that matters, with three pictures left on
the roll. He follows a man through five corners on a drawn plan, reads from each cue which way he went, and decides how close to stay.
He plans a raid: who covers which door. Then he gives the order, and he watches it happen, minute by minute, with the voices of his own
people in his ear. The outcome is clean, costly or lost, and the story goes on from there. The writer binds a scene in one block; the
compiler proves that every outcome has a road.

**The second.** You sent two men to the wrong door and you watch it happen. You cannot call them back.

**Exit gate**

- On the fixture title `titles/_fixtures/p65` each of the three scenes reaches three different worlds: nine outcomes, each by a robot and by a named test
- The slow form and the text form reach the same worlds as the picture form: the same order, byte for byte the same journal
- A raid is held against an independent reference solver for 100 seeded plans, and against every plan of a small house
- 2,000 random orders for each scene: no crash, no stuck state, the same world when replayed
- Before the order is given nothing on the screen, in a description for screen readers or in a public query tells the truth of the scene
- 360 dp, font 1.5, dark and light, reduced motion: every control visible and at least 48 dp; the plan can be read without colour

**Reads.** docs/laws.md 2, 3, 5, 9; docs/book3/CONTRACT.md sections 4 and 6; `surfaces/clock` as the pattern of a tool.

**Stands on.** `Target.Sequence`, `Against`, `Text`, `ResolveTool`, `TitleSession`, `SurfacePlugin`, `ToolFlow` (Book 1). `EpisodePack.tables` and
`ToolKinds` (P52.01, P52.03), one optional field of save 3 (S02). `TableSpec` (P51.01), `MoveSource` (P51.05). `FloorPlan`, `PlanPoint` (S13).
`VideoSlot`, `MomentMark` (S04). The countdown owner (S10). `SoundMark` (S08).

**Gives.** `Order`, `Degree`, `FieldTruth` (`studio.script.model.story`), frozen with P65.08; Phase 70 uses them.

**One idea carries the phase.** The answer of a scene is an *order*, a list of moves. The option an order belongs to is not found by comparing
words: the engine plays the scene, finds the degree, and takes the option whose own declared order reaches the same degree. So a writer gives
one example for each outcome, the robot has a move for each, every one of a hundred other plans lands somewhere honest, and no option needs a
tag that could leak.

## P65.01 [U] :app: Empty modules for Book 3

Depends on: nothing

Files:
- `settings.gradle.kts`
- `docs/architecture/modules.toml`
- `docs/decisions/ADR-3065-book3-modules.md`
- `build-logic/convention/src/test/kotlin/StudioModulesTest.kt`

Seven modules with their edges, so that no crew waits for a shared file: `:media:video`, `:apps:calls`, `:apps:photos`, `:apps:social`,
`:apps:casefile` for Android, `:desk` and `:panel` pure. A module may be the parent of another one.

Done when:
- [BUILD] checkModuleGraph, checkPurity, checkGenericity and mountCheck name no new problem with all 30 modules
- [JVM] StudioModulesTest: a file of `media/video` belongs to `:media:video` and not to `:media`

## P65.02 [U] :app: One wiring file per phase

Depends on: P65.01

Files:
- `app/src/main/kotlin/studio/app/book3/PhaseWiring.kt`
- `app/src/test/kotlin/studio/app/PluginWiringTest.kt`
- `app/src/test/kotlin/studio/app/book3/PhaseOrderTest.kt`
- `ui/settings/src/test/kotlin/studio/ui/settings/SettingsRowTest.kt`

Each phase owns `PxxWiring.kt`, which exists and is listed already. Today's titles keep the same apps, the same tools and their order. A phase can
also stand around the playing phone (`Around`) and around the library and the settings (`Outside`), add a line to the settings
(`LocalSettingsRows`), and name the first movement of its tool for the coach (`gestures`). There is one player for the whole phone
(`P54Wiring.rememberVideo`), null until Phase 54 has one.

Done when:
- [JVM] PluginWiringTest: a phase that adds an app is in the phone and in the catalog; a kind that is registered twice stops the start and is named
- [JVM] PluginWiringTest: the coach stands in a tool whose movement a phase names, and in no other
- [JVM] PhaseOrderTest: the first phase stands outermost and the phone is drawn once
- [JVM] SettingsRowTest: a line that a phase brings stands in the settings

## P65.03 [U] :script:model: Words of Book 3, one file per phase

Depends on: nothing

Files:
- `script/model/src/main/kotlin/studio/script/model/Words.kt`
- `script/model/src/main/kotlin/studio/script/model/words/P65Words.kt`
- `script/model/src/test/kotlin/studio/script/model/WordsTest.kt`
- `docs/book3/WORDS.md`

Every new word in Hinglish, Hindi and English, each phase with its own prefix, and nothing of it in a save or a structure hash.

Done when:
- [JVM] WordsTest: three forms for every key, the same placeholders in all three, Devanagari only in Hindi, no key twice

## P65.04 [U] :build-logic: The ledger check reads several books

Depends on: nothing

Files:
- `build-logic/convention/src/main/kotlin/LedgerCheckTask.kt`
- `build-logic/convention/src/test/kotlin/LedgerCheckTaskTest.kt`
- `tools/book3/pockets.py`
- `tools/book3/test_pockets.py`

One file per crew, one index made from the work orders, honest marks for what waits for a phone, an account, the story or a build.

Done when:
- [JVM] LedgerCheckTaskTest: a foreign phase, a double id, a done row on a blocked one and a mark without its kind of check are refused by name
- [BUILD] 625 rows of Book 1 pass unchanged

## P65.05 [U] :build-logic: The release check knows the fixtures by their folders

Depends on: nothing

Files:
- `build-logic/convention/src/main/kotlin/CheckReleaseContentsTask.kt`
- `build-logic/convention/src/main/kotlin/ReleaseInspection.kt`
- `build-logic/convention/src/test/kotlin/CheckReleaseContentsTaskTest.kt`

A new folder under `titles/_fixtures` is forbidden in a release from the moment it exists. A hash or a class that contains its name is not a leak.
Every asset of a title lies uncompressed in the APK (decision 31), so that a film or a recording plays from its place. It is named by its digest and
has no ending: the build's rule goes by the last digit, and the release check reads each entry.

Done when:
- [JVM] CheckReleaseContentsTaskTest: the leak of a new fixture folder is refused by name; an innocent `p52` is not
- [JVM] CheckReleaseContentsTaskTest: an APK with a compressed asset of a title is refused by the name of the asset
- [BUILD] a release APK of a title with one film and one recording passes checkReleaseContents

## P65.06 [U] :build-logic: A gate for what a merge changed

Depends on: P65.01

Files:
- `build-logic/convention/src/main/kotlin/GateScope.kt`
- `build-logic/convention/src/main/kotlin/StudioGatePlugin.kt`
- `build-logic/convention/src/test/kotlin/GateScopeTest.kt`
- `docs/gate.md`

`gateFast -Pstudio.gate.base=<commit>` runs the guards, and the tests of the modules a merge touched and of those that depend on them.

Done when:
- [JVM] GateScopeTest: a shared list file does not start the whole tree; a changed version catalog does; a nested module owns its files

## P65.07 [U] :build-logic: Build the pure modules without Google's repository

Depends on: nothing

Files:
- `settings.gradle.kts`
- `build-logic/convention/build.gradle.kts`
- `build-logic/pure/Variant.kt`
- `tools/book3/g.sh`

`STUDIO_PURE` leaves Android out and keeps the real build files, checks and tests of everything else.

Done when:
- [BUILD] in a clean checkout without Android's SDK the pure modules compile and their tests run; the numbers stand in the ledger

## P65.08 [U] :script:model: Orders, degrees and the three scenes as data

Depends on: nothing

Files:
- `script/model/src/main/kotlin/studio/script/model/story/Order.kt`
- `script/model/src/main/kotlin/studio/script/model/story/Field.kt`
- `script/model/src/test/kotlin/studio/script/model/story/FieldTest.kt`

An order is a list of moves and travels as an ordinary answer. A scene is a brief, which the player may know, and a truth, which he may not.
Degrees are clean, costly, lost, and a scene is as good as its worst part.

Contract:
```kotlin
enum class Degree { CLEAN, COSTLY, LOST } ; data class Order(val moves: List<Move>) { fun target(): Target.Sequence ; companion object { fun of(target: Target): Order? } }
data class FieldScene(val brief: FieldBrief, val truth: FieldTruth, val calls: List<RadioCall>)
```

Done when:
- [JVM] FieldTest: an order survives the way through an answer; an answer that is no order is refused whole; every kind of scene survives the pack

## P65.09 [U] :script:model: A raid plays out

Depends on: P65.08

Files:
- `script/model/src/main/kotlin/studio/script/model/story/FieldRun.kt`
- `script/model/src/main/kotlin/studio/script/model/story/RaidRun.kt`
- `script/model/src/test/kotlin/studio/script/model/story/RaidRunTest.kt`

Every unit walks to its door and stands there from its minute on. Every runner leaves at his minute, tries his doors one a minute, and stops at the
first door that is held in that minute. Units at one door add their strength. Stopped by enough: clean. Stopped by too few: costly, somebody is
hurt. Not stopped: lost if he matters, costly if he does not. A unit that comes after him sees the open door and says so. The run is a list
of steps in time, each with the minute, who moved where and what happened, and a name (`left.one`, `reached.gate`, `open.gate`, `gone.gate`,
`held.gate`, `hurt.one`), so that the picture, the voices and the text all read the same list. `open` is the door he went through, seen before
anybody says it; `gone` is the unit that finds it open. He tries his first door in the minute he leaves. A unit sent to a door out of its reach
leaves and never arrives. Of several units at one door the first in the order of the brief is the one that is hurt, and the one that speaks: each
step of a unit names it in `unit`, and `held` names the one that stands in his way. An order with an unknown unit or door, or with one unit at two doors, is no order. Pure, no random, no clock.
The rule stands beside the data in `:script:model` and not in `:engine`: P65.14 plays every scene in the compiler, which may not see the engine,
and there must not be a second rule that could differ.

Contract:
```kotlin
public fun FieldScene.play(order: Order): FieldRun? ; public data class FieldRun(val degree: Degree, val steps: List<Step>)
data class Step(val minute: Int, val event: Event, val who: String?, val at: String, val unit: String? = null) { val name: String }   // both inside FieldRun
```

Done when:
- [JVM] RaidRunTest: the degree equals a reference solver written another way for 100 seeded houses and for every order of a house with three doors and
  three units; a unit that arrives in the same minute holds the door, one that arrives a minute later sees it open; the same order gives the same steps

## P65.10 [U] :script:model: Following somebody

Depends on: P65.08

Files:
- `script/model/src/main/kotlin/studio/script/model/story/FollowRun.kt`
- `script/model/src/test/kotlin/studio/script/model/story/FollowRunTest.kt`

Corner after corner: the wrong way loses sight, and so does staying far in a crowd. Coming near in an empty street is noticed, by a name where the
title gives one. Out of sight as often as the scene allows: lost, and the walk ends there. Noticed as often as his patience: costly, he leads
nobody anywhere; the walk goes on, and it can still be lost. Else clean. After the first notice he looks back, so the player can still change his
distance; that is a step like any other. The steps are `seen.shop`, `noticed.seller` (or the corner without a name), `looked.shop`, `lost.shop`;
their minute is the number of the corner, from 0. The moves stand in the order of the corners, one each. An order may be shorter than the walk only
if the walk had ended; moves after its end change nothing. So the empty order is no order of a walk: its question needs a declared silence.

Done when:
- [JVM] FollowRunTest: all orders of three corners against a table worked out by hand; the names of who noticed come in their order; the walk ends at
  the corner where sight is lost; an order that stops too early is no order

## P65.11 [S] :script:model: Watching a place

Depends on: P65.08

Files:
- `script/model/src/main/kotlin/studio/script/model/story/WatchRun.kt`
- `script/model/src/test/kotlin/studio/script/model/story/WatchRunTest.kt`

The best picture on the roll counts, so an early picture costs one of the roll and not the scene. No picture inside a window, or an empty roll: lost.
More pictures than the roll holds are no order, and so is a picture of another clip or one that names no frame. Each picture is a step `kept.gate`,
named after the clip, with its frame as the minute.

Done when:
- [JVM] WatchRunTest: the first and the last frame of a window are inside, one before and one after are not; a costly and a clean picture give clean;
  an empty roll is lost; a fourth picture on a roll of three is refused

## P65.12 [U] :engine: An order finds its option

Depends on: P65.09, P65.10, P65.11, P52.01, P52.03

Files:
- `engine/src/main/kotlin/studio/engine/field/FieldAnswer.kt`
- `engine/src/test/kotlin/studio/engine/field/FieldAnswerTest.kt`
- `engine/src/test/kotlin/studio/engine/field/FieldSamples.kt`
- `script/model/src/main/kotlin/studio/script/model/story/FieldRun.kt`

For a question with a scene the option is the first whose declared order reaches the degree of the submitted one. A submission that is no
order for this scene is refused and nothing is written; it is no miss. Letting the time pass is the declared silence of the question, else the
empty order; a walk has no empty order, so without a declared silence its question just closes. The journal and the compact history of a finished
episode hold the order itself: a replay reaches the same world, and a later chapter can say where unit two was sent. A changed scene changes the
structure hash, because the table does. The hooks in files of S02 are one line each in `Apply`, `ResolveDialog` and `ToolKinds`, and one tag in
`ReplayCodes`.

Contract:
```kotlin
internal fun EpisodePack.fieldScene(interaction: Int): FieldScene?                 // null: this question has no scene
internal fun EpisodePack.fieldOption(interaction: Int, submitted: Target): Int?    // null: this is no order of the scene
```

Done when:
- [JVM] FieldAnswerTest: three options, all 64 plans of a raid, each lands on the option of its degree; the declared order of every option finds that
  option in all three scenes; a broken order changes neither the world nor the journal; replay gives the same world hash, also out of the history of
  a finished episode; an order that runs out of time

## P65.13 [U] :engine: What the screen may know

Depends on: P65.12

Files:
- `engine/src/main/kotlin/studio/engine/query/Field.kt`
- `engine/src/test/kotlin/studio/engine/query/FieldQueryTest.kt`
- `engine/src/main/kotlin/studio/engine/field/KeptOrder.kt`

One public object for the phase. Before the order: the brief, and in a walk the corners up to the one where he stands, never a later one, with
what has happened behind him. After the order: the steps up to the minute the player has seen, and the calls that belong to them. The degree has
no name in this api: it shows in what happens. A walk is a chain of small decisions, so the part already walked is fixed: `walk` only adds a corner
and refuses any other. A view holds nothing of the truth, not even in a private field, so `walk` and `run` ask the frame and not the view for the
scene. An order that was kept brings back the view he had, also after the app was closed. A call is said once in a run. In a step
of a unit, and where a unit holds a door, this unit says it; the sign of the call is only for the other steps.
`Intent.KeepOrder` keeps the order in the save, as `ordering` of save 3. A plan may change until it is `given`, a walk only grows, and after
that nothing changes. `run` answers for the given order alone: before, not even the one who writes the screen learns what a plan leads to.
Whether something is an order at all, `view` says.

Contract:
```kotlin
public object Field {
    public fun view(frame: SessionState, order: Order = what is kept, or none): View?
    public fun walk(frame: SessionState, view: View, move: Order.Move): View?
    public fun run(frame: SessionState, order: Order, minute: Int = the last): Run?   // null until Intent.KeepOrder(playback, order, given = true)
    data class View(val brief: FieldBrief, val order: Order, val run: Run)
    data class Run(val moments: PersistentList<Moment>, val over: Boolean) ; data class Moment(val step: FieldRun.Step, val calls: PersistentList<RadioCall>)
}
```

Done when:
- [JVM] FieldQueryTest: no string of the truth is reachable from a view before the order, tried over every field by reflection; a corner that is not
  reached hides its cue; a step back is refused; the run ends at the same step as the rule's, and comes minute by minute; a call is heard once
- [JVM] `engine/src/test/kotlin/studio/engine/field/KeptOrderTest.kt`: no run before the order is given, and then of this order only; the app closed after
  the order comes back to the same order and ends in the same world; a plan may change until it is given, a walk never goes back

## P65.14 [U] :script:compiler: A scene in one block

Depends on: P65.08, P65.12, P65.13, P51.01

Files:
- `script/compiler/src/main/kotlin/studio/script/compiler/bind/FieldSpec.kt`
- `script/compiler/src/main/kotlin/studio/script/compiler/check/FieldCheck.kt`
- `script/compiler/src/test/kotlin/studio/script/compiler/FieldBindingTest.kt`
- `script/compiler/src/test/kotlin/studio/script/compiler/FieldAssetsTest.kt`

`[[field]]` with the question it belongs to, the brief and the truth, and `order(gate: two, yard: one)` as the head of a target. Brief and truth of
a corner stand in one row, so a truth with another number of corners than the brief cannot be written. A `TableMaker` parts them into `FieldTable`.
The compiler plays the scene with the rule of P65.09 to P65.11 and refuses: two options with the same degree, a degree that some order reaches and no
option takes, an option whose order is broken, a corner whose cue is empty, a door nobody can reach, a call that belongs to no step, a roll of zero,
a `sight` or `patience` below 1, two sights on one frame, two doors or two ways that read the same, a runner without a door,
a right way that the corner does not offer, and a walk with a deadline and without a declared silence: it has no
empty order. (A question without a deadline never runs out, so it needs none.)
It also refuses a watch window that stands open for less than four seconds of its clip, and a sign that is only a sound, a colour or a movement and
is not in the line for the form in words: each window needs a sight whose frame ends as the window says, no line is empty, and no call is only a voice.
What he chooses from, a way, a door, a unit, has words too. And a list of options (`optionPolicy = "always"`, `optionDelayMs`)
would name every end before he decides: refused.
A clip, a plan, a still and a voice are files like any other: a missing one gets its placeholder, stands in the list of `studioc missing` with the line
that names it, and stops a release.
Every refusal is a `BIND_FIELD_INVALID` at its own line, for codes are part of the kernel's interface and each phase has one; the message says what
to write instead. It counts all orders of a raid up to 20,000 and says when it had to stop.

A scene lies in the pack of the episode whose question plays it, under the number of that question, and `at` finds only lines of the same episode.
So the table holds no word of an episode that is not open yet (Decision 40).

Done when:
- [JVM] FieldBindingTest: one good scene of each kind compiles, and only the pack of its episode holds it; each mistake is refused alone, at its own
  line, with its own advice; the message of the missing outcome names an order that reaches it; a window of exactly four seconds is long enough
- [JVM] FieldAssetsTest: a missing clip and a missing plan each get a placeholder, stand in the list of `studioc missing` and stop a release

## P65.15 [S] :script:compiler: The fixture title of the phase

Depends on: P65.14

Files:
- `titles/_fixtures/p65/title.toml`
- `titles/_fixtures/p65/seasons/s1/e1.story`
- `titles/_fixtures/p65/seasons/s1/e1.bind.toml`
- `sim/src/test/kotlin/studio/sim/FieldFixtureTest.kt`

One evening in a made-up market: a watch on a gate, a walk behind a man with an umbrella, a raid on a printing shed. Each outcome says a different
line and sets a different flag. The cues are fair: a reader who thinks finds the clean way without luck.
A robot misses on purpose where a wrong thing can be shown. A scene takes orders only, so `VmMoves` offers no miss there.

Done when:
- [SIM] FieldFixtureTest: the robots of `simTitles` reach nine outcomes on the fixture and none is stuck
- [JVM] FieldFixtureTest: nine named playthroughs end with nine different sets of flags

## P65.16 [S] :sim: The robot goes outside

Depends on: P65.14, P51.05

Files:
- `sim/src/main/kotlin/studio/sim/FieldMoves.kt`
- `sim/src/test/kotlin/studio/sim/FieldMovesTest.kt`
- `docs/bindings/field.md`

A source of moves: the declared orders first, then random ones that are real orders, half good and half foolish. The robot also lets the time pass.
`FieldMoves(rng).moves(pack, step)` has the form of `MoveSource`, which P51.05 has not built yet. Until then `VmMoves` asks it directly, and a title
without a scene plays as before, draw for draw.

Done when:
- [SIM] FieldMovesTest: 2,000 seeded orders for each scene, no crash, no stuck state, every outcome reached at least 50 times, replays equal

## P65.17 [U] :surfaces: The watch

Depends on: P65.13

Files:
- `surfaces/src/main/kotlin/studio/surfaces/field/FieldPlugin.kt`
- `surfaces/src/main/kotlin/studio/surfaces/field/WatchScene.kt`
- `surfaces/src/main/kotlin/studio/surfaces/field/Roll.kt`
- `surfaces/src/test/kotlin/studio/surfaces/field/WatchSceneTest.kt`

A dark frame, the gate in it, the clock of the story in the corner. Most of the time nothing happens, and that is the scene. One big round
button keeps the picture. The roll below shows the kept pictures and the empty places left; a kept picture can be looked at while the watch goes on.
A click and a short vibration in the same frame as the touch. Nothing blinks, nothing says "now". A full roll never ends the scene by itself:
it says so, refuses another picture, and laying the camera down becomes the one marked step; so it does when nothing new comes any more. He
lays it down, says yes, and the pictures are his answer. Without a clip the stills stand on one line of time, each of them for four seconds or
longer, and the clip's own number of frames makes a second. A look into a chat or the settings costs no picture and gives none back.
After a new start the watch goes on where the last kept picture was taken: nobody sees again, with places on the roll, what he has seen.

Done when:
- [JVM] WatchSceneTest: a touch keeps the frame on the screen and not the next one; a full roll refuses with a word and waits for his yes;
  laying down asks once; the end of the watch is said; "you have this one" is said of no other picture
- [SHOT] watch at 360 dp and tall, dark and light, font 1.0 and 1.5: running, one kept, roll full, over

## P65.18 [U] :surfaces: The walk

Depends on: P65.13

Files:
- `surfaces/src/main/kotlin/studio/surfaces/field/FollowScene.kt`
- `surfaces/src/main/kotlin/studio/surfaces/field/PlanView.kt`
- `surfaces/src/test/kotlin/studio/surfaces/field/FollowSceneTest.kt`

The plan of the streets, drawn from the title's own data. He is a dot when the player sees him and a fading ring where he was last seen. Under the
plan one line says what he does. The player taps a way, then close or far, and goes. Far, the picture is wide and he is small; close, it is
narrow and he is large: the distance is felt and never written as a number. After the first notice he looks back. A way has the same number on
the plan and in the list below, for its name on the plan would cover the man. How close he walks and the step itself stand under the page and
never scroll away.

Done when:
- [JVM] FollowSceneTest: a way and a distance make one move; a step cannot be taken back; the ring replaces the dot when sight is lost; close, far
  and go are in reach at 360 dp and font 1.5
- [SHOT] a crossing, sight lost, noticed; 360 dp and tall, dark and light, font 1.0 and 1.5

## P65.19 [U] :surfaces: The plan of a raid

Depends on: P65.13, P65.18

Files:
- `surfaces/src/main/kotlin/studio/surfaces/field/RaidScene.kt`
- `surfaces/src/main/kotlin/studio/surfaces/field/UnitCards.kt`
- `surfaces/src/test/kotlin/studio/surfaces/field/RaidSceneTest.kt`

The house from above with its doors. Below it the units as cards: call sign, how many, and how long to each door. Tap a unit, tap a door; or drag it.
A path shows the way and the minute of arrival. A unit may stay behind, two may share a door. Giving the order is a heavy choice for every
player in two ways: hold to send, or press and then "Send them" or "Not yet", the same road as the pen of P70.19. A sentence says in words who
goes where. After that nothing can be moved. To send nobody is an order too, for the compiler asks an end for it: it is always asked about,
also when the finger rests, because a plan that was not begun looks the same.

Done when:
- [JVM] RaidSceneTest: tap and drag give the same order; a door out of reach is not offered for that unit; the sentence names every unit;
  an order that sends nobody is asked about and counts; the last question is in reach at 360 dp and font 1.5
- [SHOT] empty plan, half planned, ready; 360 dp and tall, dark and light, font 1.0 and 1.5

## P65.20 [U] :surfaces: Playing it out

Depends on: P65.18, P65.19

Files:
- `surfaces/src/main/kotlin/studio/surfaces/field/RunStage.kt`
- `surfaces/src/main/kotlin/studio/surfaces/field/RunClock.kt`
- `surfaces/src/test/kotlin/studio/surfaces/field/RunStageTest.kt`

The markers move as decided, minute by minute. The player can only watch, or go on faster. A door that opens where nobody stands is seen before it is
said. The order is given before the first marker moves and is kept as given: whoever closes the app comes back to the same order, never to a new
plan. The answer reaches the story when the last step is shown. With reduced motion the markers stand and change place once a minute.
Whoever goes through two doors is told as one man and not as two, and a wound is told with its reason: too few stood there.

Done when:
- [JVM] RunStageTest: closing after minute two and coming back ends in the same world and shows the run again from the order; faster changes no step;
  exactly one answer is submitted
- [SHOT] minute one, the open door, the end; dark and light, reduced motion

## P65.21 [S] :surfaces: Voices over the plan

Depends on: P65.20

Files:
- `surfaces/src/main/kotlin/studio/surfaces/field/CallStrip.kt`
- `surfaces/src/test/kotlin/studio/surfaces/field/CallStripTest.kt`

A burst when its step happens: call sign, words, and the voice if the title has one, on the voice path of the sound engine. The caption is always
there, stays at least as long as it takes to read, and the last three stay readable. Two bursts of one minute come one after the other.

Done when:
- [JVM] CallStripTest: each step sets off its own calls once; without sound nothing is missing; a long line stays as long as its words need
- [SHOT] three captions at font 1.5

## P65.22 [U] :surfaces: Slow and in words

Depends on: P65.17, P65.18, P65.19, P65.20

Files:
- `surfaces/src/main/kotlin/studio/surfaces/field/WordsForm.kt`
- `surfaces/src/main/kotlin/studio/surfaces/field/FieldA11y.kt`
- `surfaces/src/test/kotlin/studio/surfaces/field/SameWorldsTest.kt`

Extended and Untimed open the slow form by themselves. The slow form has no clock: the watch goes on when he asks for the next moment. The form in words is a list: what is seen and when, each line can be
kept; the corners as sentences with buttons; the raid as "who goes where" with a choice for each unit; the run as lines with their minutes.
A screen reader gets this form by itself, everybody else finds it in one place that never hides. All forms build the same order.

Done when:
- [JVM] SameWorldsTest: for the nine outcomes the three forms give byte for byte the same journal and the same world hash
- [SHOT] the three scenes in words at font 1.5

## P65.23 [S] :app: The field kit is in the phone

Depends on: P65.15, P65.21, P65.22, P65.02, P65.03

Files:
- `app/src/main/kotlin/studio/app/book3/P65Wiring.kt`
- `script/model/src/main/kotlin/studio/script/model/words/P65Words.kt`
- `app/src/test/kotlin/studio/app/FieldKitTest.kt`

The tool `field` is registered, its words exist in three languages, the coach shows one gesture for each scene once.

Done when:
- [JVM] FieldKitTest: the fixture title plays from its first line to its last through the real screens, three times, to three endings
- [BUILD] the line of the phase in `config/unmounted-allow.txt` is gone

## P65.24 [U] :app: The player's walk

Depends on: P65.23

Files:
- `docs/book3/phase-65-walk.md`

Somebody who built none of it plays the three scenes from end to end and writes down, second by second, what he felt, what he understood and what he
misread. Every misreading is corrected or explained. Is it still a reading game? Would he do it twice in a season?

Done when:
- [DOC] phase-65-walk.md: nine runs, each with its order, its outcome and one honest sentence; every fault found has its commit
- [DEV] the three scenes on a cheap phone: no dropped frame while the markers move, the click in the frame of the touch

## P65.25 [U] :sim: Gate

Depends on: P65.24, P65.16

Files:
- `docs/book3/phase-65-report.md`
- `docs/book3/ledger/s11.csv`

One page: what is there, measured numbers, what is open.

Done when:
- [BUILD] the exit gate above, line by line, with its number
- [DOC] phase-65-report.md
