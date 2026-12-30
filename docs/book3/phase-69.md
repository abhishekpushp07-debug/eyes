# Phase 69 · Clips and places in their episodes, and the second look

The story of Episodes 10 to 12 is the writer's and is not here. This phase builds every command, gate and report that will run on the day
they arrive, and proves them on a fixture. Pockets marked `STORY` start then.

**Goal.** Three episodes with their clips and their first place go from folder to phone in one evening. An early beat that was a typed log
or a still, and is better as a clip or a place, is bound again without changing one thing that happened.

**After this phase.** The writer opens one page and sees every beat that has or could have a moving picture or a room, what it weighs, what
the weakest phone shows instead, and a yes or no to give. He says yes, runs one command, and the old saves still load.

**Exit gate** (the plan's PROOF)
1. `media-gate` passes on the fixture and refuses it with one sentence for each of nine breaks.
2. A second look that changes the story is refused; one that changes only the picture leaves every ending, every save and every choice equal.
3. 10,000 robot seasons over the fixture: zero stuck states, every passage entered.
4. STORY: the same three for the real Episodes 10 to 12.

**Stands on.** Phase 68; `ClipRef`, `WallSpec` (S04); `Need`, `NeedKind`, `NeedState`, the intake of 55 (S01); the twin harness of 66 (S06);
`Campaign`, `Exhaustive`, `SeasonRules` in `:sim`; `AssetManifest`, `SizeReport`.

**Gives.** `EpisodeMedia` (what an episode carries), `mediaGate`, `SecondLook`, `sameStory(old, new)`.

## Decisions

- **The weakest phone is the measure.** A beat with a clip or a place is finished only when its plainest form alone can answer it. The gate asks that first and the
  megabytes second.
- **A second look may change what is seen, never what happened.** Questions, their number and order, options, prices, flags, grants and times stay.
  An option gains an answer in the new picture and keeps the earlier one, because a save in the middle of an episode holds the touched thing
  itself: without the earlier answer a right touch would replay as a miss, silently. `sameStory` and `savesApart` decide, not a reader.
- **Nothing is bound again without the writer's yes**, one line for each beat, kept with date in the title's folder. A tool may only propose.
- **Proposals are counts and places in the text, never quotes** outside the title's own private folder.

---

## P69.01 [U] :script:compiler: What an episode carries

Files:
- `script/compiler/src/main/kotlin/studio/script/compiler/report/EpisodeMedia.kt`
- `script/compiler/src/test/kotlin/studio/script/compiler/EpisodeMediaTest.kt`
- `script/compiler/src/test/kotlin/studio/script/compiler/MediaSample.kt` (the sample of all tests here)

One row for every film, camera wall, place and model: its id, the files only the better form needs, the pictures and names a phone without it has, the questions that stand on it.

Contract:
```kotlin
internal data class MediaRow(val item: String, val kind: MediaKind, val rich: Set<String>, val plain: PlainForm, val questions: List<Int>)
internal fun EpisodePack.mediaRows(): List<MediaRow>
```
- [JVM] each kind gives its row; a film of a wall is part of the wall and counted once; an episode without media gives none

## P69.02 [S] :script:compiler: Limits as numbers a person can read

Files:
- `script/compiler/src/main/kotlin/studio/script/compiler/assets/MediaLimits.kt`, `docs/budgets.md` (one table)
- `script/compiler/src/test/kotlin/studio/script/compiler/MediaGateTest.kt`

One object, one place, one film, the films of an episode in both sizes, everything else of an episode. The numbers are those of P36.16 and P48.08 of Book 2, in decimal megabytes (decision 74).
The size of a delivery unit stays with P43.03.
- [JVM] the table in the document equals the code

## P69.03 [U] :script:compiler: The media gate

Depends on: P69.02

Files:
- `script/compiler/src/main/kotlin/studio/script/compiler/report/MediaGate.kt`, `MediaWeights.kt`
- `script/compiler/src/test/kotlin/studio/script/compiler/MediaGateTest.kt`

Refuses with the thing, the number, the limit and the cheapest way out: an object, a place, the films in either size, everything else one episode installs (12,000,000 bytes); an entry of a table that the phone would leave out without a word;
no plain pictures, a plain picture that is not in the folder, a plainest form that cannot answer, a poster that gives its moment away, a file that nobody shows, a placeholder or a large film in a release (no road brings one to a phone yet).
`MediaLimit` in `assets/MediaLimits.kt` is the one table of sizes (decision 30). The average of a season, 8,000,000 bytes without films, stands there too; the season's gate holds it.
- [JVM] every break gives its one sentence; the good sample passes
- [JVM] `media.json` in the form of P75.02 (G42): ids and codes, never a sentence; the limits stand in it as numbers

## P69.04 [U] :sim: The plainest form can answer

Files:
- `sim/src/test/kotlin/studio/sim/PlainestFormTest.kt`

The rule is `MediaRow.unanswerable` of P69.03. Here the robot proves it: it plays the fixture of Phase 68 with the targets of the plain pictures alone.
- [SIM] every road ends as with the better form and nobody needs the written list; without one region the list is the only way left, and the gate has named it

## P69.05 [S] :script:compiler: The needs are settled

Files:
- `script/compiler/src/main/kotlin/studio/script/compiler/report/NeedsClosed.kt`
- `script/compiler/src/test/kotlin/studio/script/compiler/NeedsClosedTest.kt`

Every need of a range of episodes is bound, or left as plain text with a reason written in the bind file. An open one, or a reason of under three words, holds the range back.
- [JVM] bound, plain with reason, plain without, open: two pass and two are named

## P69.06 [U] :script:compiler: The second look proposes

Files:
- `script/compiler/src/main/kotlin/studio/script/compiler/report/SecondLook.kt`
- `script/compiler/src/test/kotlin/studio/script/compiler/SecondLookTest.kt`

Finds beats that were written before clips and places existed: a typed camera log, a still whose question is about where somebody stood or how far something is, three or more stills of one room, a spoken description of a film. Each with the
reason, the likely form, and what it would weigh. Ordered by how many questions stand on it.
- [JVM] five planted beats are found, five plain ones are not; the output holds no story text, only item names and counts

## P69.07 [S] :script:compiler: The writer's yes

Files:
- `script/compiler/src/main/kotlin/studio/script/compiler/bind/SecondYes.kt`
- `script/compiler/src/test/kotlin/studio/script/compiler/SecondYesTest.kt`

`book/second-look.toml`: item, answer (yes, no, later), date, one line why, and the earlier answers of the beat, written by the tool from the sealed
pack so that nobody types them. A beat that is bound a second time without a yes is refused. A no is never proposed again.
- [JVM] yes binds, no answer refuses, no is silent

## P69.08 [U] :sim: The same story, seen better

Files:
- `sim/src/main/kotlin/studio/sim/SameStory.kt`
- `sim/src/test/kotlin/studio/sim/SameStoryTest.kt`

Contract:
```kotlin
internal data class Difference(val item: String, val what: String)
internal fun sameStory(old: EpisodePack, new: EpisodePack): List<Difference>
```
Compares items, questions, options, prices, flags, grants and times; ignores direction and pictures; checks that every option keeps its earlier answer and takes nobody else's. Then plays both hand in hand and compares the worlds, and replays old saves in the new episode step by step.
- [SIM] a new picture gives no difference; a moved minute, a lost option, a swapped answer, a dearer miss each give exactly one

## P69.09 [U] :engine: Old saves after a second look

Files:
- `engine/src/test/kotlin/studio/engine/SecondLookSaveTest.kt`

A save from the middle of the old episode opens in the new one: the same place in the story, the same pins, kept readings and answers. A bookmark on a picture that is gone becomes its plain card.
- [JVM] saves at 20 points of the fixture load and end in the same world as before

## P69.10 [S] titles/_fixtures/p69: One room, one clip, before and after

Files:
- `titles/_fixtures/p69/**`
- `sim/src/test/kotlin/studio/sim/CartStoryTest.kt`

Two episodes: the first as it was once written (a typed log, a still), and its second look (a clip strip, the store room of p68). The second episode has both from the start.
- [SIM] both versions end on every road

## P69.11 [S] :sim: Seasons through episode N

Depends on: P60.02

Files:
- `sim/src/main/kotlin/studio/sim/ThroughEpisode.kt`, `SimStudio.through`
- `sim/src/test/kotlin/studio/sim/ThroughEpisodeTest.kt`

The campaign of Book 1 already stops after a given episode. What was missing is the verdict: seasons that got stuck, lines never entered, options never given, each as a place in the script. A passage shut on purpose is listed (`s1.e4:120`);
one that is entered after all is named too, so the list cannot rot. For Phase 60 as well.

Contract: `public fun SimStudio.through(request: SimRequest, closed: Set<String> = emptySet()): List<String>?`
- [SIM] mini is finished; a hidden passage, a stuck season, an option nobody gives and a stale entry are each named; 10,000 seasons over p69 with P69.10

## P69.12 [U] :app: Media beats through the real screens

Files:
- `app/src/test/kotlin/studio/app/MediaTwinTest.kt`

Every road of the fixture through the real screens in each tier equals its engine-only twin. Uses the harness of Phase 66; until then a small one of our own behind the same interface.
- [JVM] three tiers, every road, equal hashes

## P69.13 [S] :sim: Fair play with rooms and films

Depends on: P69.03, P69.11

Files:
- `script/compiler/src/main/kotlin/studio/script/compiler/report/MediaNeed.kt`, `sim/src/main/kotlin/studio/sim/FairMedia.kt`
- `sim/src/test/kotlin/studio/sim/FairMediaTest.kt`
- `script/compiler/src/test/kotlin/studio/script/compiler/MediaGateTest.kt`

What an answer needs was in hand before the question closed, on every road, and it can be told apart in words. The compiler knows what a question
needs (a pin, or the message that shows it) and refuses two things under one label and a film that says nothing in words. The robot
looks whether every road leads past the message. Both speak through the gate of P69.03 and `SimStudio.through`.

A right moment needs a line of the film's text that begins inside it (`MediaMoments.kt`), because who cannot see goes from line to line.

In a story with several phones a film is in hand only on the phone whose chat shows it. What is pinned is in hand on each of them.
- [SIM] a road round the message, a thing nobody shows and an earlier episode; [JVM] two labels alike, a film without words, a moment without its line

## P69.14 [S] :sim: Carried on over twelve episodes

Files:
- `sim/src/test/kotlin/studio/sim/TwelveEpisodesTest.kt`

A made-up season of twelve small episodes: who knows what, the case file and the recap still hold at the end, and stay inside their time and size.
- [SIM] load, recap and ledger at Episode 12 under the budgets of their phases

## P69.15 [U] tools: One evening

Files:
- `tools/book3/episodes-in.sh`, `docs/book3/one-evening.md`

One command for a range of episodes: take in (55), needs settled, bound, media gate, same story, seasons, twin, one page at the end. It stops at the first thing a person must decide and says who.
- [BUILD] the fixture goes through in one run; with one break it stops there and says so

## P69.16 [S] :script:compiler: The page for the writer

Files:
- `script/compiler/src/main/kotlin/studio/script/compiler/report/MediaPage.kt`, `MediaReport.kt`, one call in `Emitter`
- `script/compiler/src/test/kotlin/studio/script/compiler/MediaReportTest.kt`

One local page for a phone: what must be mended on top, then per episode its shares, its films, walls, places and models with the plain form beside the rich one, and the proposals with line and first words.
It quotes, so it stays under `build/` and never travels. The command `studioc media <title>` (S01's `:script:cli`) writes `MediaReport.page` to the reports folder, prints `faults`, fails when there are any, and with `--ask` appends
`MediaReport.questions` to `book/second-look.toml`. The compiler reads that file for every pack (P69.07).

Contract:
```kotlin
public class MediaReport { public val faults: List<String>; public val page: String; public val questions: String
    public companion object { public fun of(source: TitleSource, release: Boolean = false): Outcome<MediaReport> } }
```
- [JVM] every row and every open proposal is on the page and quoted text cannot break it; a question is written down once; a no leaves the page; mini goes through the whole compiler

## P69.17 [STORY] The needs of Episodes 10 to 12, closed
- [STORY] no need of the three episodes is open: each is bound or left as plain text with the writer's reason (P69.05)

## P69.18 [STORY] Their clips and camera walls, through Phase 48 and 54
- [STORY] every clip and wall of the three episodes passes the media gate, and the writer has seen each of them in both sizes

## P69.19 [STORY] The first place of the season, chosen by the writer, through `place.sh`
- [STORY] the writer has walked through the room and says that it is the room of the chapter; the room passes `place.sh` and the gate

## P69.20 [STORY] Binding files, scenes, calls and recordings
- [STORY] the three episodes compile without an error, and every line of the chapters stands in its episode as it was written

## P69.21 [STORY] Every road through the real screens
- [STORY] every road of the three episodes was played through the real screens to its end (Phase 66)

## P69.22 [STORY] The second look at Episodes 1 to 9, with the writer's yes each time
- [STORY] each proposal has the writer's yes or no in `book/second-look.toml`; a robot walks old and new alike (P69.08)

## P69.23 [STORY] 10,000 seasons through Episode 12, fair play, cold readers
- [STORY] 10,000 seasons through Episode 12 end, none is stuck, fair play names nothing, and the cold readers have answered

## P69.24 [U] The walk on the fixture

Somebody who did not build it runs the evening from the folder to the screen and writes down each moment in which he had to guess.
- [DOC] the notes and what was mended; [DEV] the same on a phone

## P69.25 [S] The gate and the report
- [BUILD] everything this phase touched, once; [DOC] `phase-69-report.md`
