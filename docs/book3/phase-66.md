# Phase 66 · The walk, and Episodes 7 to 9

The story of Episodes 7 to 9 is the writer's and is not here. This phase builds the machine that plays any episode of any title through the
real screens, as a hand and an eye would, and proves that nothing on the glass differs from what the engine decided. Pockets marked `STORY`
begin on the day the text arrives.

**Goal.** An episode that passes here can be finished by a person. Not "the engine accepts it", but: every answer it asks for can be found on
the screen, read, reached with a thumb, and it does what the story says.

**After this phase.** The writer, or the crew, types one line with a title and a number. A minute later there is a page: every road played, a
picture of each stop, how long it takes a player, what could not be found or pressed, and where screen and engine parted, if they did.

**Exit gate** (the plan's PROOF)
1. Every episode of the practice title and of each Book 3 fixture is walked on every road of its cover, and after each input the world on the
   screen has the hash of its engine-only twin.
2. Five seeded breaks are found and named in one sentence each: a hidden answer, a button without a name, a target under 48 dp, a line cut off
   at font 1.5, a tool without a hand.
3. A walk that is killed after any input goes on to the same end.
4. 10,000 robot seasons through the newest episode: zero stuck states, every passage entered.
5. STORY: the same four for the real Episodes 7 to 9, fair play with zero failures, and playing time inside the writer's range.

**The ideas that carry it**

1. *The hand is blind to the engine.* It may read the plan (which answer) and the glass (words, bounds, actions). It never calls the session.
   If an answer cannot be found by its visible name, that is the finding, and never a reason for a shortcut.
2. *One hand for each way to answer.* A tool brings its hand in one small file, and a tool without one turns the gate red with its name. So the
   walker never knows a tool, and a fifteenth crew adds nothing to it but a line.
3. *The first difference, not the last.* The walk compares after every input and stops there: input, both hashes, the row of the world where they
   part, the picture. A red walk is read in ten seconds.
4. *Roads by cover, not by count.* The robot finds the smallest set of roads that takes every option, tool, page and ending once. The slow
   real screens then play that handful, the fast engine plays the thousands.
5. *A stop is where the player looks.* At each stop the walk asks what a careful tester would: does everything that can be pressed have a name and
   room, is a line cut off, does something cover something else.

**Reads.** `survey/build-gate.md`, `survey/engine-core.md`, `CONTRACT.md` 6 and 8.

**Stands on.** Book 1: `Campaign`, `Policy`, `CanonicalWalk`, `Playtest` in `:sim`; `WorldHash`, `Replayer`; `ActivityFrames`, `SlicePlayer`, `SliceTwin`,
`SeasonPlans` in `:app` tests (made for one fixed season: its counts and routes stay as they are, its driver is lifted out). S02: `ToolKinds`,
`Target.parts`, save 3. S01: `Need`, `NeedState`, the intake of 55, `SeasonCheck`.

**Gives.** `WalkPlan`, `WalkRoads` (`:sim`); `Glass`, `Hand`, `Hands`, `Walk` (`:app` tests); `tools/book3/walk.sh`. Phases 69 and 74 use them as they are.

**Ring.** As in Phase 58. A plan and glass, B roads, needs and reports, C twin and interruptions, D hands and stops.

---

## P66.01 [U] :sim: What a road is

Files: `sim/src/main/kotlin/studio/sim/walk/WalkPlan.kt`, `sim/src/test/kotlin/studio/sim/walk/WalkPlanTest.kt`

One episode on one road, from any title, season, episode and carry: the start and a list of beats. A beat is the input and where the story stands after
it: the rows told and the hash of the world. Made by a `Policy`, never by hand, and the same for the same seed. The next episode starts from the carry of the last.

```kotlin
public data class Stand(val told: Int, val hash: String)
public data class Beat(val input: Input, val after: Stand)
public class WalkPlan(val title: TitlePack, val pack: EpisodePack, val road: Road, val before: Carry, val opening: Stand, val beats: List<Beat>, val after: Carry)
public sealed interface Road { data object Best; data object WrongFirst; data class Seeded(val seed: Long) }
```

- There is no road through a named ending or a named answer: a cover (P66.02) finds a seed for each, and a seed is shorter to write down and to play again.
- A wrong thing that no option names is no beat. The tool on the screen counts it, and the engine never hears of it.
- One answer can be handed in as its number, as the thing itself or from the list. The inputs differ then and the stands do not, so a walk compares stands.

Done when:
- [SIM] every episode of the practice title gives equal plans twice; a plan replayed through `Replayer` ends in its last hash

## P66.02 [U] :sim: The smallest set of roads

Files: `sim/src/main/kotlin/studio/sim/walk/WalkRoads.kt`, `sim/src/test/kotlin/studio/sim/walk/WalkRoadsTest.kt`

From robot runs: choose roads one after the other, each time the one that takes most of what is still untaken: options, tools, pages, endings, passages.
Report what no run ever took, by row, never by its text.

```kotlin
public object WalkRoads { fun of(title: TitlePack, pack: EpisodePack, before: Carry = Carry(), runs: Int = 400): Cover }
public class Cover(val roads: List<Road>, val untaken: List<Place>)
public sealed interface Place { data class Passage(val op: Int); data class Answer(val op: Int, val option: Int); data class Ending(val row: Int) }
```

- The players are the best, the one who is wrong first, and `runs` random ones. What they leave is then looked for on purpose: `Road.Toward(goal, seed)`
  answers what sets the flags around the place, fetches the pins its answer needs, and does all else right (even seed) or by dice (odd seed), twenty
  ways for each place. When a player gets stuck there is no cover, but a sentence with his road.
- A tool and a page are taken with the instruction that asks for them. An ending counts here when it can be decided on this evening alone; with an epilogue
  its scenes are passages of that episode. What hangs on an earlier evening is P66.19's.
- `untaken` is what the chosen roads leave out: usually what nobody could reach, and with twelve roads perhaps what found no room. What follows
  a missing instruction is missing for the same reason and is not named again.

Done when:
- [SIM] the cover of each fixture takes every option that any of 400 runs took; an option nobody can reach is named; at most twelve roads an episode;
  a place behind eight right answers and one word not said is found with 40 random players

## P66.03 [U] :app: The glass

Files: `app/src/test/kotlin/studio/app/walk/Glass.kt`, `app/src/test/kotlin/studio/app/walk/RobolectricGlass.kt`, `app/src/test/kotlin/studio/app/walk/GlassTest.kt`

All a hand may do: read what is shown, press a thing, press one of its named actions, scroll, type, drag, go back, wait a moment, take a picture. Lifted
out of `SlicePlayer`, whose own tests stay green and unchanged. Written so that a real phone can stand behind it later (P66.22).

```kotlin
internal interface Glass { val shown: List<Seen>; fun press(it: Seen); fun act(it: Seen, name: String); fun scroll(it: Seen, by: Float); fun type(it: Seen, text: String); fun drag(from: Seen, to: Seen); fun back(); fun wait(ms: Long); fun picture(name: String) }
internal data class Seen(val id: Int, val words: List<String>, val role: String?, val bounds: Rect, val actions: List<String>, val enabled: Boolean)
```

Done when:
- [JVM] the old season walk passes through it unchanged; what is behind a sheet, disabled or off the screen is never in `shown` as pressable

## P66.04 [U] :app: A hand for each way to answer

Files: `app/src/test/kotlin/studio/app/walk/Hand.kt`, `app/src/test/kotlin/studio/app/walk/Hands.kt`, `app/src/test/kotlin/studio/app/walk/HandsTest.kt`

A hand says which question it can answer and does it on the glass. `Hands.all` is the only list, one line each. The test holds it against `ToolKinds`,
`Presentation` and `Input`: what has no hand is named with the crew that owns it.

```kotlin
internal interface Hand { val answers: String; fun play(glass: Glass, asked: InteractionView, input: Input) }
```

Done when:
- [JVM] a made-up tool without a hand fails with its name; two hands for one tool fail

## P66.05 [U] :app: Hands of the plain phone

Files: `app/src/test/kotlin/studio/app/walk/hands/OptionHand.kt`, `app/src/test/kotlin/studio/app/walk/hands/SendHand.kt`, `app/src/test/kotlin/studio/app/walk/hands/PageHand.kt`, `app/src/test/kotlin/studio/app/walk/WalkTest.kt`

Send, reply, choose on a card, fill a page, act, claim or leave a pin, by what is written on the screen. Two options that read the same are a finding.
- [JVM] the practice title's first episode walked with these four and nothing else, as far as its first tool

## P66.06 [U] :app: Hands of the first tools

Files: `app/src/test/kotlin/studio/app/walk/hands/CompareHand.kt`, `app/src/test/kotlin/studio/app/walk/hands/SearchHand.kt`, `app/src/test/kotlin/studio/app/walk/hands/ClockHand.kt`, `app/src/test/kotlin/studio/app/walk/SpokenRoadTest.kt`

From `SliceTools` and `SliceChat`, without their season's names and counts.
- [JVM] each opens, answers right, answers wrong once, and answers by the spoken road (named actions only)

## P66.07 [S] :app: Hands of Book 3

Files: `app/src/test/kotlin/studio/app/walk/hands/UnlockHand.kt`, `app/src/test/kotlin/studio/app/walk/hands/CrossHand.kt`, `app/src/test/kotlin/studio/app/walk/SeizedPhoneWalkTest.kt`, `docs/book3/hands.md`

Ours first: `UnlockHand` (pad and pattern), `PictureLineHand`. Then a round over every crew's tools: what is missing is written on the hand page.
- [JVM] every kind in `ToolKinds` has its hand, or the gate says whose is missing

## P66.08 [U] :app: The walk

Files: `app/src/test/kotlin/studio/app/walk/Walk.kt`, `app/src/test/kotlin/studio/app/walk/Way.kt`, `app/src/test/kotlin/studio/app/walk/WalkStage.kt`, `app/src/test/kotlin/studio/app/walk/PartingTest.kt`

Beat by beat: wait until the story waits, open what must be opened (lock, notice, launcher, another phone), let the hand play, compare the hash. At the first
difference stop and say what a person needs: the beat, both sides, the row where they part, the picture.
- [JVM] a road equal to its twin on the practice title; a seeded wrong wire (a button that sends option 2 for 1) is named at its beat

## P66.09 [U] :app: The same journal, the same save

Files: `app/src/test/kotlin/studio/app/walk/WalkSave.kt`, `app/src/test/kotlin/studio/app/walk/WalkSaveTest.kt`

At the end the journal on the disc holds exactly the inputs of the plan, and the save, opened anew, is the twin's last world with its looks, pins and phone.
- [JVM] both, with a phone in turn, an examination and a map in one episode

## P66.10 [U] :app: What a stop shows

Files: `app/src/test/kotlin/studio/app/walk/StopFinding.kt`, `app/src/test/kotlin/studio/app/walk/StopFindingTest.kt`

At each stop, over the audits of Book 1: a thing to press without a name, under 48 dp or under another; words cut off; the same name twice; colour alone as the
sign; text of a language nobody chose. Each finding once, with its picture and its row, never with the text of a story.
- [JVM] five seeded faults, five sentences; the practice title without a finding or with a list that is written down

## P66.11 [U] :app: Interrupted

Files: `app/src/test/kotlin/studio/app/walk/Interrupted.kt`, `app/src/test/kotlin/studio/app/walk/InterruptedTest.kt`

After any input: the process dies, the phone turns, a call comes, Back is pressed at the wrong moment, the app sleeps for a night. The walk goes on to the same end.
- [JVM] each kind at every tenth input of a road, and at every input of one short episode

## P66.12 [S] :app: The other ways to hold a phone

Files: `app/src/test/kotlin/studio/app/walk/WalkSettings.kt`, `app/src/test/kotlin/studio/app/walk/WalkSettingsTest.kt`

Font 1.5, reduced motion, sound off, night, the three paces, each of the three languages, and by named actions only, as a screen reader works.
- [JVM] every road of a fixture in each; the plan's hashes never change with a setting

## P66.13 [U] :app: A player who looks around

Files: `app/src/test/kotlin/studio/app/walk/Curious.kt`, `app/src/test/kotlin/studio/app/walk/CuriousTest.kt`

Between two inputs: open other apps, old chats, pictures, the notebook, search. None of it changes the story, and all of it is still there afterwards. Looks on an
examined phone cost their minutes and stay the only thing that differs.
- [JVM] seeded looking on every road ends in the same journal of answers

## P66.14 [S] :app: The page

Files: `app/src/test/kotlin/studio/app/walk/WalkPage.kt`, `app/src/test/kotlin/studio/app/walk/WalkPageTest.kt`, `tools/book3/walk-page.html`

One local page for a walk: roads, stops as small pictures in order, findings first, playing time, and what is only a placeholder. It opens without a network.
- [JVM] numbers on the page equal the run; a title's text is in its pictures only, and the page lies outside the repository's tracked files

## P66.15 [U] :sim: How long it takes

Files: `sim/src/main/kotlin/studio/sim/walk/PlayingTime.kt`, `sim/src/test/kotlin/studio/sim/walk/PlayingTimeTest.kt`

The director's time, the reading time of what is not read aloud, and a thinking time for each kind of question, for a quick, a usual and a slow reader. The writer's range
stands beside it.

```kotlin
public enum class Reader { QUICK, USUAL, SLOW }
public class PlayingTime { fun of(reader: Reader): Minutes; fun report(range: IntRange? = null): String
  companion { fun of(plan: WalkPlan, session: TitleSession, advance: (Long) -> Unit): PlayingTime } }
public data class Minutes(val told: Double, val read: Double, val thought: Double) { val all: Double }
```

- A real session plays the plan on a clock that only `advance` moves. He reads while the story is told, so reading counts only where it keeps the story
  waiting. A sound is heard, not read. A question with a clock never takes longer than its clock.
- The seconds of thinking (table `THINKING` in `Watch.kt`) and the words a minute are guesses. Nobody measured them; the first watched players correct them there.
- No title says yet how long an episode should be. The range is a parameter until a key for it exists.
- [SIM] the practice titles: within a tenth of a robot that really waits before each answer; an episode outside its range is named

## P66.16 [S] :app: What a walk weighs

Files: `app/src/test/kotlin/studio/app/walk/WalkCost.kt`, `app/src/test/kotlin/studio/app/walk/WalkCostTest.kt`

Work on the drawing thread for each input, late frames, reading the disc where nobody may, memory after the tenth road.
- [JVM] no disc on the drawing thread; memory after ten roads within a tenth of after two

## P66.17 [U] tools: One line

Files: `tools/book3/walk.sh`, `docs/book3/walk.md`

`walk.sh <title> [episode] [--roads best|cover|seed=7] [--film]`: compile, robot, cover, walk, page. It says what it did not run. Exit 0 only when nothing is open.
- [BUILD] a fixture in under two minutes on this computer; one seeded break gives exit 1 and one sentence

## P66.18 [U] :script:compiler: Every beat has a home

Files: `script/compiler/src/main/kotlin/studio/script/compiler/report/Settled.kt`, `script/compiler/src/test/kotlin/studio/script/compiler/report/SettledTest.kt`

Over S01's needs: each beat is bound, or left as plain text with a reason that somebody wrote. A picture, voice or film that is a placeholder is counted and named by row.
- [JVM] a beat without a home stops the gate; a reason with no name under it is not a reason

## P66.19 [U] :sim: Three days later

Files: `sim/src/main/kotlin/studio/sim/walk/CarriedOn.kt`, `sim/src/test/kotlin/studio/sim/walk/CarriedOnTest.kt`, `app/src/test/kotlin/studio/app/walk/CarriedOnWalkTest.kt`

An episode begins from every carry that the ones before can really leave: who knows what, open deeds, pins, the case file. The recap says no thing that this player never did.

```kotlin
public object CarriedOn { fun beginnings(title: TitlePack, before: List<EpisodePack>, runs: Int = 400): List<Beginning>
  fun farthest(beginnings: List<Beginning>): Pair<Beginning, Beginning> }
public class Beginning { val before: Carry; val way: List<Road> /* one for each evening before */ }
```

- Two beginnings are the same when their flags, pins and meters are. A long season has tens of thousands, so more than 2,000 are refused with a sentence;
  fewer `runs` help.
- The recap does not exist yet, so nothing tests it here.
- [SIM] all distinct carries of the fixture season walked in the engine; the two farthest apart through the screens

## P66.20 [STORY] Episode 7: needs closed, bound, staged, every road walked

Files: `app/src/test/kotlin/studio/app/walk/EpisodeSevenWalkTest.kt`

- [SIM] every road that the cover names ends at its ending, on the glass as in the engine
- [STORY] the writer's title has Evening 7, bound and staged; until then `EpisodeSevenWalkTest` sleeps and says so
## P66.21 [STORY] Episode 8: the same

Files: `app/src/test/kotlin/studio/app/walk/EpisodeEightWalkTest.kt`

- [SIM] the same
- [STORY] the writer's title has Evening 8, bound and staged; until then `EpisodeEightWalkTest` sleeps and says so
## P66.22 [STORY] Episode 9: the same, and the three on a real phone behind the same `Glass` (`DEV`)

Files: `app/src/test/kotlin/studio/app/walk/EpisodeNineWalkTest.kt`

- [SIM] the same
- [DEV] one road of each on a phone
- [STORY] the writer's title has Evening 9, bound and staged; until then `EpisodeNineWalkTest` sleeps and says so
## P66.23 [STORY] 10,000 seasons through Episode 9, fair play, cold readers, thirty testers

Files: `sim/src/test/kotlin/studio/sim/walk/ThreeEveningsTest.kt`

- [SIM] 10,000 seeds end; nobody who read everything needed an answer that was not shown
- [STORY] the season is written to its ninth evening; until then `ThreeEveningsTest` skips that case. Cold readers and thirty testers are people and come after it

## P66.24 [U] The walk of the walk

Somebody who built none of it takes a fixture episode, breaks it in five ways that are not in this file, and sees whether the machine finds them and says so clearly.
- [DOC] five breaks, what was said, what was missed; each miss is repaired or written down

## P66.25 [S] The gate and the report

Files: `docs/book3/phase-66-report.md`

Done when:
- [DOC] measured numbers, what waits for the story, what waits for a phone
