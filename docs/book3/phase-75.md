# Phase 75: Content-complete gate: the whole season to every ending

**Goal.** Twenty-four phases have each proved a part. This one proves the whole: a stranger can play the entire season, on a modest phone,
to any ending, with everything this book built switched on. The story is not here yet, so this file builds the machinery and proves it on a
small title of its own. The four pockets that need the finished season say `[STORY]` and wait.

**After this phase.** One command says where the season stands, in three words only: passed, failed, waiting. It never says passed for a
thing that did not run. It knows every ending and how it was reached, what each episode weighs, every placeholder that is still in, how the
season plays without 3D and without video, and what Book 3 really built against what it planned.

**The second.** Somebody who has never seen the game puts the phone down after the last line, and says nothing for a moment.

**Exit gate**

- On `titles/_fixtures/p75`: 10,000 robot seasons, zero stuck, each of its three endings reached, all in one Gradle task
- Each part is broken on purpose once and the gate names it: a lost ending, a clip that is too heavy, a placeholder in a finished episode,
  a scene without a plain form, a phone run that never happened
- A missing report counts as waiting, never as passed. A gate with one waiting line does not say passed
- The report holds ids, counts and dates. No line of a story, no name of a person, no recording
- The season itself: `[STORY]`, `[DEV]` and `[LIVE]` lines stay open until they really happened

**Reads.** docs/laws.md 3, 6, 9, 11; docs/budgets.md; docs/book3/survey/build-gate.md, section "75".

**Stands on.** `:sim` `Campaign`, `EndingRules`, `Stuck` and the task `finalCampaign`; `SizeBudget`; `studioc doctor`; `tools/slice_check.py`; `tools/device`
(Book 1). `EndingTable` (S15, P72.01). `EpisodeMedia` and `mediaGate` (S13, P69.01, P69.03). `GroupCounts` (S05, P57.01). `pockets.json` and the
ledgers (P65.04).

**Gives.** `docs/book3/season.toml`, the task `:sim:seasonCampaign`, `studioc debt`, `tools/book3/season_gate.py`, `docs/book3/handoff.md`. Book 4 begins
with them.

**One idea carries the phase.** A gate is a list of claims, and each claim points at the file that proves it. The gate opens no app and runs no
test. It reads what others wrote: a date, a build, a number. So a claim without a file is waiting, a file from another build is stale, and
nobody can talk the gate into green.

---

## P75.01 [S] titles: A season that fits in a hand

Depends on: P65.05, P72.01

Files:
- `titles/_fixtures/p75/title.toml`
- `titles/_fixtures/p75/script/e01.txt`
- `titles/_fixtures/p75/script/e02.txt`
- `titles/_fixtures/p75/bind/season.toml`

Two invented episodes with an epilogue. Two questions, one in each episode, lead to three endings; one ending needs an answer from Episode 1.
One placeholder of each kind: picture, voice, clip, place. One clip whose plain form is a still.

Done when:
- [SIM] compiles; every option of both episodes can be chosen
- [JVM] the three endings are read from the table under the ids the folder promises

## P75.02 [U] :sim: Every ending is reached

Depends on: P75.01

Files:
- `sim/src/main/kotlin/studio/sim/EndingReach.kt`
- `sim/src/test/kotlin/studio/sim/EndingReachTest.kt`

Folds the ends of a campaign over the `EndingTable`. Each finished season must hold exactly one ending. An ending that no run reached is
named together with the flag of its shortest row that was seen least, because that is where a writer looks first.

Contract:
```kotlin
internal data class EndingReach(val ending: EndingId, val runs: Int, val rarest: FlagId?)
internal data class SeasonEnds(val reached: List<EndingReach>, val none: Int, val several: Int)
```

Done when:
- [JVM] EndingReachTest: three endings counted; an ending behind a flag nobody sets is named with that flag; a season with none and one with
  two endings are counted apart
- [JVM] the same seeds give the same report, whatever the number of threads

## P75.03 [U] :sim: Ten thousand seasons

Depends on: P75.02

Files:
- `sim/src/test/kotlin/studio/sim/SeasonCampaignTest.kt`
- `sim/build.gradle.kts`
- `build-logic/convention/src/main/kotlin/StudioCoveragePlugin.kt`
- `build-logic/convention/src/test/kotlin/StudioCoveragePluginTest.kt`

`:sim:seasonCampaign -Pstudio.title=<folder> -Pstudio.seasons=10000` plays whole seasons and writes `build/reports/season/campaign.json`: seasons, stuck,
failures with their seeds, endings. Beside `finalCampaign`, outside `gateFast` and outside coverage, as that one is.

Done when:
- [SIM] 10,000 seasons of the fixture: 0 stuck, 3 of 3 endings, the time in the ledger row
- [JVM] a stuck season is written down with a seed that replays it; the coverage test names the new task

## P75.04 [U] :script:cli: What is still a placeholder

Depends on: P75.01

Files:
- `script/cli/src/main/kotlin/studio/script/cli/DebtCommand.kt`
- `script/cli/src/test/kotlin/studio/script/cli/DebtCommandTest.kt`

`studioc debt <compiled title>` lists every asset that is a placeholder: kind, id, episode, how often it is used. An asset used in two episodes
is one debt, listed under the first. The words of the asset's brief are not printed: they may be story.

Contract:
```kotlin
internal data class Debt(val kind: String, val asset: AssetId, val episode: Int, val uses: Int)
internal fun debts(title: Path): Outcome<List<Debt>>
```

Done when:
- [JVM] DebtCommandTest: the fixture owes four, one of each kind; a finished copy owes none; a damaged pack is a named fault, never an empty list
- [JVM] the text of a brief is not in the output

## P75.05 [S] :script:cli: The debt list, dated

Depends on: P75.04

Files:
- `script/cli/src/main/kotlin/studio/script/cli/DebtSheet.kt`
- `script/cli/src/test/kotlin/studio/script/cli/DebtSheetTest.kt`
- `script/cli/src/main/kotlin/studio/script/cli/DebtCommand.kt`

`--out <folder>` writes `debt.csv` and keeps for every line the day on which it was first seen. A line that is gone moves to the end with the day it
was paid. The counts for each kind go to `debt.json`, the only part the gate reads, and the only part that may enter the repository.

Done when:
- [JVM] DebtSheetTest: a second run on a later day keeps the first day; a paid debt gets its day once; a debt that comes back keeps its history
- [JVM] `debt.json` holds counts and no id

## P75.06 [S] :build-logic: What an episode weighs

Depends on: P65.05

Files:
- `build-logic/convention/src/main/kotlin/studio/build/EpisodeWeight.kt`
- `build-logic/convention/src/test/kotlin/EpisodeWeightTest.kt`

Adds the bytes of each episode from the title's `index.json`: script, pictures, sound, clips, places, each in the normal and in the small size. A
file that two episodes use counts for the first one that needs it. The sum of the parts equals the staged folder to the byte.

Done when:
- [JVM] EpisodeWeightTest: a shared file is counted once; the sum equals the folder; a file missing from the index is an error with its path

## P75.07 [S] docs: The limits of a season

Depends on: P75.06

Files:
- `docs/book3/season.toml`
- `tools/book3/season_limits.py`
- `tools/book3/test_season_limits.py`

One file with every number of the gate: seasons to run, bytes for each episode and for the season, start-up, memory, heat, battery for each tier.
A number that Book 1 or 2 already owns is not copied: the file names its place in `docs/budgets.md`, and the reader follows it.

Done when:
- [JVM] the reader finds each number at its place; a line that budgets.md no longer has is an error, not a zero
- [DOC] each number that is new here has its reason beside it in one sentence

## P75.08 [U] :script:compiler: No scene without its plain form

Depends on: P75.01, P69.01

Files:
- `script/compiler/src/main/kotlin/studio/script/compiler/report/PlainSeason.kt`
- `script/compiler/src/test/kotlin/studio/script/compiler/PlainSeasonTest.kt`

Walks `EpisodeMedia` of the whole season as a phone would that has neither 3D nor a video decoder. Every clip, place, bench and model must lead to a
still, a text or a list, and that form must exist, be no placeholder, and fit the small size.

Done when:
- [JVM] PlainSeasonTest: the fixture passes; without its still the clip is named with episode and item; a plain form that is itself a clip fails
- [JVM] an episode without media passes and says 0 of 0, not "all"

## P75.09 [U] :app: The season without 3D and video

Depends on: P75.08

Files:
- `app/src/debug/kotlin/studio/app/book3/PlainMode.kt`
- `app/src/test/kotlin/studio/app/book3/PlainModeTest.kt`

One switch in a debug build, set from the command line of a test, that says to the media layer: no 3D, no decoder, small sizes. It goes through
the same door as a weak phone does, so nothing is tested that a player could not meet. A release build does not contain it.

Done when:
- [JVM] with the switch on, the 3D host and the video engine are never opened, counted by their fakes
- [BUILD] the release check does not find the class

## P75.10 [U] :app: Both forms reach the same world

Depends on: P75.09

Files:
- `app/src/test/kotlin/studio/app/book3/SeasonWalkTest.kt`

Plays the fixture through the real screens, once in full and once in plain mode, with the same answers, to each of its three endings.

Done when:
- [JVM] six walks; for each ending both journals are equal byte for byte
- [SHOT] the last screen of each ending, 360 dp, dark and light, full and plain

## P75.11 [S] tools/device: One season on one phone

Depends on: P75.07

Files:
- `tools/device/season-run.sh`
- `tools/device/season_run.py`
- `tools/device/test_season_run.py`

From a clean install through every episode, in live mode or in one sitting. A robot answers; it can stop and go on another day. After each
episode it writes one line: build, tier, episode, seconds, ending. A crash or a stop without an answer closes the run as failed and keeps going
with nothing.

Done when:
- [JVM] test_season_run: recorded device output gives the right lines; a crash in the middle is failed; a cable pulled out is waiting, not passed
- [DEV] the fixture on one phone, both modes

## P75.12 [S] tools/device: Heat, battery, memory, start-up

Depends on: P75.11

Files:
- `tools/device/season_health.py`
- `tools/device/test_season_health.py`
- `tools/device/season-run.sh`

Reads the phone's own reports at the start and the end of every episode. Battery only counts without the cable. The highest value of the season is
held against the limit of its tier, and the episode in which it stood is named.

Done when:
- [JVM] test_season_health: reports recorded on three Android versions are read; a missing field is "not measured"; charging voids the battery line
- [DEV] one long episode on the weakest phone

## P75.13 [S] tools: An ending reached by hand

Depends on: P75.02

Files:
- `docs/book3/endings.csv`
- `tools/book3/endings.py`
- `tools/book3/test_endings.py`

A person reaches each ending once and files what felt wrong. The sheet in the repository holds ending id, build, day, tier and a number for the
note. The note itself stays with the owner: it may contain story, and it is a person's own words.

Done when:
- [JVM] test_endings: every ending of the table has a line or is waiting; an unknown id fails; a line with free text fails
- [DOC] how to fill it in, on one page, for somebody who is no programmer

## P75.14 [S] :panel: Twenty of thirty

Depends on: P57.01

Files:
- `panel/src/main/kotlin/studio/panel/SeasonReach.kt`
- `panel/src/test/kotlin/studio/panel/SeasonReachTest.kt`

How many of the panel reached an ending, how many are still playing, how many stopped, and after which episode. Built on `GroupCounts`: a group under
five gives no number, so nobody can be pointed at.

Done when:
- [JVM] SeasonReachTest: 20 of 30 passes, 19 fails, 12 of 14 with 16 missing is waiting; an episode where fewer than five stopped gives no number
- [JVM] who is still playing never counts as stopped

## P75.15 [S] :panel: What they said, counted and not quoted

Depends on: P75.14

Files:
- `panel/src/main/kotlin/studio/panel/SaidOfEnding.kt`
- `panel/src/test/kotlin/studio/panel/SaidOfEndingTest.kt`

Every answer about an ending is filed for Phase 98 in the owner's own folder, under the ending and never under the person. The gate only learns how
many were filed for each ending.

Done when:
- [JVM] SaidOfEndingTest: the file holds no name, no number of a player and no time finer than a day; the count for the gate holds no words
- [JVM] a path inside the repository is refused

## P75.16 [U] tools: The gate

Depends on: P75.03, P75.05, P75.06, P75.07, P75.08, P75.12, P75.13, P75.15

Files:
- `tools/book3/season_gate.py`
- `tools/book3/test_season_gate.py`

Reads `season.toml` and the reports, and says for each claim: passed, failed, waiting. A report names the build it belongs to; one from another
build is stale and counts as waiting. Exit code 0 only when every claim passed, 1 when one failed, 2 when one waits.

Done when:
- [JVM] test_season_gate: each of the five faults of the exit gate is named; one missing report gives 2; a failed and a waiting claim together give 1
- [JVM] deleting any single report never turns the result better

## P75.17 [S] tools: The report a person reads

Depends on: P75.16

Files:
- `tools/book3/season_report.py`
- `tools/book3/test_season_report.py`

One page: the three words, the endings with their runs, the heaviest episode, the debts by kind, what waits and for whom. Waiting comes first,
because that is what somebody can act on.

Done when:
- [JVM] test_season_report: the page of the fixture; no line above 140 characters; nothing in it that is not an id, a count, a date or our own words

## P75.18 [S] :build-logic: One command

Depends on: P75.16, P75.17

Files:
- `build-logic/src/main/kotlin/studio/build/SeasonGate.kt`
- `build-logic/src/test/kotlin/studio/build/SeasonGateTest.kt`
- `build.gradle.kts`

`./gradlew seasonGate -Pstudio.title=<folder>` runs what a computer can run, then the gate, then the page. It is not part of `gate`: a story that is
not finished must not stop somebody's work.

Done when:
- [BUILD] on the fixture: exit as the gate says, with the page printed
- [JVM] `gate` does not depend on it

## P75.19 [S] .github: The same, by hand, in the hosted build

Depends on: P75.18

Files:
- `.github/workflows/book3-season.yml`

Starts only when a person starts it. No secret, no signing key, no upload except the page and the counts.

Done when:
- [DOC] the file has `workflow_dispatch` and no other trigger; its permissions are read-only

## P75.20 [U] tools: What was planned and what was built

Depends on: P65.04

Files:
- `tools/book3/handoff.py`
- `tools/book3/test_handoff.py`

Reads the index and all fifteen ledgers and writes, for each phase: how many pockets are done, waiting for a phone, for people, for the story,
or not begun; what each waiting one needs; which pockets were built differently from their order, taken from the ledger's notes.

Done when:
- [JVM] test_handoff: 625 pockets add up; a pocket without a row is "not begun"; a `done` whose check did not run is named as a fault
- [DOC] the page is made by the tool alone, so it can be made again tomorrow

## P75.21 [S] docs: The handoff to Book 4

Depends on: P75.20

Files:
- `docs/book3/handoff.md`
- `docs/book3/tomorrow.md`

The page of P75.20, and one written by hand: what a crew of Book 4 must know on its first morning. What bends, what does not, what we would do
differently, where the owner has to decide.

Done when:
- [DOC] each open decision has a name, two choices and what we would take
- [DOC] somebody who was not here finds the build, the gate and the join from this page alone

## P75.22 [STORY] :sim: The real season, ten thousand times

Depends on: P75.03, P74.25

Needs the finished season. Not begun before its text is bound.

Done when:
- [STORY] 10,000 robot seasons from Episode 1 to an ending: 0 stuck, every ending reached
- [STORY] every ending reached once by hand, one line each in `docs/book3/endings.csv`

## P75.23 [STORY] tools/device: Three phones, and once without the pictures

Depends on: P75.12, P75.22

Done when:
- [DEV] the whole season on three phones of three tiers, from a clean install, in live mode and in one sitting: 0 crashes, 0 stuck
- [DEV] once more in plain mode on the weakest one
- [DEV] start-up, memory, heat, battery and the bytes of each episode inside their limits

## P75.24 [LIVE] people: Three strangers and the panel

Depends on: P75.23

Done when:
- [LIVE] three people who have never seen the game finish the season on three different phones
- [LIVE] of a panel of thirty at least twenty reach an ending; what each said of it is filed by the owner

## P75.25 [U] The gate

Depends on: P75.10, P75.18, P75.19, P75.21, P75.24

Files:
- `docs/book3/reports/phase-75.md`

Done when:
- [JVM] every machine check of this file, run once more in one tree
- [DOC] each of the five faults, put in on purpose, with the line the gate printed for it
- [STORY] `seasonGate` on the real season says passed
