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

**Stands on.** `:sim` `Campaign`, `EndingRules`, `Stuck` and the task `finalCampaign`; `tools/slice_check.py`; `tools/device` (Book 1). The three reports of
decision 35: missing files (S04), weights and plain forms (S13), endings (S15). `EndingTable` (S15, P72.01). `GroupCounts` (S05, P57.01). `pockets.json`
and the ledgers (P65.04).

**Gives.** `docs/book3/season.toml`, `docs/book3/screens.toml`, the task `:sim:seasonCampaign`, `tools/book3/season_gate.py`, `docs/book3/handoff.md`. Book 4 begins
with them.

**One idea carries the phase.** A gate is a list of claims, and each claim points at the file that proves it. The gate opens no app and runs no
test. It reads what others wrote: a date, a build, a number. So a claim without a file is waiting, a file from another build is stale, and
nobody can talk the gate into green.

---

## P75.01 [S] titles: A season that fits in a hand

Depends on: P65.05, P72.01

Files:
- `titles/_fixtures/p75/title.toml`
- `titles/_fixtures/p75/seasons/s1/e1.story`
- `titles/_fixtures/p75/seasons/s1/e2.story`
- `sim/src/test/kotlin/studio/sim/SeasonFixtureTest.kt`

Two invented episodes with an epilogue. Two questions, one in each episode, lead to three endings; one ending needs an answer from Episode 1.
One placeholder of each kind: picture, voice, clip, place. One clip whose plain form is a still.

Done when:
- [SIM] SeasonFixtureTest: every option of both episodes can be chosen
- [JVM] SeasonFixtureTest: the three endings are read from the table under the ids the folder promises

## P75.02 [U] tools: Three owners, one form

Depends on: P65.04

Files:
- `tools/book3/season_reports.py`
- `tools/book3/test_season_reports.py`

This phase reads and does not walk again (decision 35). Three reports lie in `build/reports/season/`, each written by its owner: `missing.json` (S04,
`studioc missing --json`), `media.json` (S13, weights and plain forms), `endings.json` (S15, which ending has a road). One form for all three:

```json
{"report": "missing", "title": "p75", "hash": "<SHA-256 of build/titles/p75/index.json>", "engine": "<season_reports.py --engine>", "seen": 214,
 "faults": [{"kind": "clip", "id": "cart", "episode": 2, "what": "no_plain_form"}],
 "numbers": {"episode_bytes_1": 5242880}}
```

`seen` says how much was looked at, so that a report that saw nothing cannot look like a clean one. No field holds a sentence of the story.
`report` is the name of the claim, so that a file copied or saved under another name proves nothing. S04, S13 and S15 wrote their reports before the
field was there: theirs may be silent until they add the line, and never say another name.
Since decision 75 a report also names the engine it was made with, and `seen` is held against what there is to see: `missing` and `media` have looked
at every file of `index.json`, `endings` at every ending, a phone has played every episode.

Done when:
- [TOOL] test_season_reports: a file that is absent, one of another hash or engine and one with `seen` 0 are waiting, each with its reason; a fault is failed; only
  a report of this build that saw something and found nothing is passed
- [TOOL] test_season_reports: a text with a space, a field that nobody knows and a file that is no JSON fail with the name of the report

## P75.03 [U] :sim: Ten thousand seasons

Depends on: P75.01

Files:
- `sim/src/test/kotlin/studio/sim/SeasonCampaignTest.kt`
- `sim/build.gradle.kts`
- `build-logic/convention/src/main/kotlin/StudioCoveragePlugin.kt`
- `build-logic/convention/src/test/kotlin/StudioCoveragePluginTest.kt`

`:sim:seasonCampaign -Pstudio.title=<folder> -Pstudio.seasons=10000` plays whole seasons and writes `build/reports/season/campaign.json` in the form of P75.02: the numbers
`seasons` and `stuck`, `ending:<id>` for every ending of the `EndingTable` with how often it came, and each failure as a fault with its seed as id. S15 says which ending has a road; this says that robots walk it. A
finished season with no ending or with two is a failure. Beside `finalCampaign`, outside `gateFast` and outside coverage, as that one is.

Done when:
- [SIM] SeasonCampaignTest: 10,000 seasons of the fixture: 0 stuck, 3 of 3 endings, the time in the ledger row
- [JVM] SeasonCampaignTest: a stuck season is written down with a seed that replays it; the same seeds give the same report with one thread and with four
- [JVM] StudioCoveragePluginTest names the new task

## P75.04 [S] tools: The debt list, dated

Depends on: P75.02

Files:
- `tools/book3/season_debt.py`
- `tools/book3/test_season_debt.py`

What `missing.json` names is a debt. `season_debt.py --out <folder>` writes `debt.csv` and keeps for every line the day on which it was first seen. A line that is
gone moves to the end with the day it was paid. The counts for each kind go to `debt.json`, the only part that may enter the repository.

Done when:
- [TOOL] test_season_debt: a second run on a later day keeps the first day; a paid debt gets its day once; a debt that comes back keeps its history
- [TOOL] test_season_debt: `debt.json` holds counts and no id; without a report of this build nothing is paid

## P75.05 [U] docs: What each new screen may take

Depends on: P65.04

Files:
- `docs/book3/screens.toml`
- `tools/book3/screens.py`
- `tools/book3/test_screens.py`

The limits come now and not at the end (decision 35), so that a crew sees its number while it builds. One line for each new screen of Phases 51 to 74
on a phone with 4 GB: owner, memory (PSS), decoders open at the same time, frame time, battery for ten minutes. A screen that shows only text and
lists has no line of its own: it falls under the chat of `docs/budgets.md`, which is named and not copied.

Done when:
- [TOOL] test_screens: every tool kind and every app that a `PxxWiring.kt` brings has a line or stands in the list of plain screens; one that has neither
  is named with its crew
- [TOOL] test_screens: a limit above "3D viewer open" of budgets.md, or one that budgets.md no longer has, is an error
- [DOC] each number has its reason beside it in one sentence

## P75.06 [U] :app: Decoders are counted

Depends on: P75.05, P65.02

Files:
- `app/src/test/kotlin/studio/app/book3/DecoderLimitTest.kt`

A weak phone has few video decoders, and one that is not given back stops the next film. The test opens every screen with a film, a layered recording
or a room through its real wiring, with counted players, one after the other and one over the other: a film over a chat, a call over a film.

Done when:
- [JVM] DecoderLimitTest: never more open than `screens.toml` allows; after each screen is left, and after the app goes to the background, none is open
- [JVM] a player that is not closed on purpose is named with its screen

## P75.07 [S] docs: The limits of a season

Depends on: P75.05

Files:
- `docs/book3/season.toml`
- `tools/book3/season_limits.py`
- `tools/book3/test_season_limits.py`

One file with every number of the gate: seasons to run, bytes for each episode and for the season, start-up, heat. A number that Book 1, Book 2 or
`screens.toml` already owns is not copied: the file names its place, and the reader follows it. The weights themselves are read from S13's `media.json`.

Done when:
- [TOOL] test_season_limits: the reader finds each number at its place; a line that budgets.md no longer has is an error, not a zero
- [TOOL] test_season_limits: an episode that is one byte over its limit fails with its number; one without a weight is waiting
- [DOC] each number that is new here has its reason beside it in one sentence

## P75.08 [S] tools/device: One screen, ten minutes

Depends on: P75.05

Files:
- `tools/device/screen_health.py`
- `tools/device/test_screen_health.py`

Holds one screen open for ten minutes on a phone with 4 GB and reads the phone's own reports: memory, frames, open decoders, battery. A crew can run it for its
own screen long before the season is whole.

Done when:
- [TOOL] test_screen_health: recorded reports of three Android versions are read; a missing field is "not measured"; charging voids the battery line
- [DEV] each line of `screens.toml` once on the weakest phone

## P75.09 [U] :app: The season without 3D and video

Depends on: P75.06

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
- [TOOL] test_season_run: recorded device output gives the right lines; a crash in the middle is failed; a cable pulled out is waiting, not passed
- [DEV] the fixture on one phone, both modes

## P75.12 [S] tools/device: Heat, battery, memory, start-up

Depends on: P75.11

Files:
- `tools/device/season_health.py`
- `tools/device/test_season_health.py`
- `tools/device/season-run.sh`

Takes `screen_health.py` at the start and the end of every episode. Battery only counts without the cable. The highest value of the season is held
against the limit of its tier, and the episode in which it stood is named.

Done when:
- [TOOL] test_season_health: reports recorded on three Android versions are read; a missing field is "not measured"; charging voids the battery line
- [DEV] one long episode on the weakest phone

## P75.13 [S] tools: An ending reached by hand

Depends on: P75.03

Files:
- `docs/book3/endings.csv`
- `docs/book3/endings.md`
- `tools/book3/endings.py`
- `tools/book3/test_endings.py`

A person reaches each ending once and files what felt wrong. The sheet in the repository holds ending id, build, day, kind of phone and a number for the
note. Which endings there are says `campaign.json` (P75.03). The note itself stays with the owner: it may contain story, and it is a person's own words.

Done when:
- [TOOL] test_endings: every ending of the table has a line or is waiting; an unknown id fails; a line with free text fails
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

Depends on: P75.02, P75.03, P75.04, P75.07, P75.12, P75.13, P75.15

Files:
- `tools/book3/season_gate.py`
- `tools/book3/test_season_gate.py`

Reads `season.toml` and the reports, and says for each claim: passed, failed, waiting. A report names the build it belongs to; one from another
build is stale and counts as waiting. Exit code 0 only when every claim passed, 1 when one failed, 2 when one waits.
All of them speak of the debug compile, because robots and phones play that one. One claim holds the packs for the players in `build/releaseTitles` against
it, file by file: they have to tell the same.

Done when:
- [TOOL] test_season_gate: each of the five faults of the exit gate is named; one missing report gives 2; a failed and a waiting claim together give 1
- [TOOL] test_season_gate: deleting any single report never makes the gate pass

## P75.17 [S] tools: The report a person reads

Depends on: P75.16

Files:
- `tools/book3/season_report.py`
- `tools/book3/test_season_report.py`

One page: the three words, the endings with their runs, the heaviest episode, the debts by kind, what waits and for whom. Waiting comes first,
because that is what somebody can act on.

Done when:
- [TOOL] test_season_report: the page of the fixture; no line above 140 characters; nothing in it that is not an id, a count, a date or our own words

## P75.18 [S] :build-logic: One command

Depends on: P75.16, P75.17

Files:
- `build-logic/convention/src/main/kotlin/studio/build/SeasonGate.kt`
- `build-logic/convention/src/test/kotlin/SeasonGateTest.kt`
- `build.gradle.kts`

`./gradlew seasonGate -Pstudio.title=<folder>` runs what a computer can run, then the gate, then the page. It is not part of `gate`: a story that is
not finished must not stop somebody's work.

Done when:
- [BUILD] on the fixture: exit as the gate says, with the page printed
- [JVM] SeasonGateTest: `gate` does not depend on it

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
or not begun; what each waiting one needs; which pockets were built differently from their order: a note in the ledger that says `Differs: ...`.

Done when:
- [TOOL] test_handoff: 625 pockets add up; a pocket without a row is "not begun"; a `done` whose row is silent about one of its checks is a fault
- [TOOL] test_handoff: `--check --end` fails for a pocket that is neither done nor waiting and has no written reason; `--check` alone says nothing of it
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
- [BUILD] every machine check of this file, run once more in one tree
- [DOC] each of the five faults, put in on purpose, with the line the gate printed for it
- [STORY] `seasonGate` on the real season says passed
