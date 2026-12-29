# Phase 74 · Bind and polish the last episodes: the machinery

**Goal.** On the evening the last episodes arrive, one command says what is still missing, in the order in which it stops a player, and shows the road to it.

**The second.** The writer runs it after dinner. It does not say "4 errors". It says: nobody can ever hear this scene, and here are the three answers that come
closest. He changes one line, runs it again, and the page is empty.

**After this phase**
- Every flag of the season is on one list: who sets it, who reads it, and whether the reading comes too late to matter. Today 52 of 206 are set and never read.
- Every passage, question and ending has a road to it that a robot has really played, or a proof that there is none.
- A short book of roads enters everything in the season once. Robots play it first, people with a phone play the same one.
- An arriving episode is checked in minutes and not in an evening, because what did not change is not checked again.

**Exit gate**
1. `titles/_fixtures/p74`, one seeded fault of each kind: each is found, with its road, and nothing else is said (`JVM`).
2. A road that the proof calls open is played by the robot to its place; a road that it calls closed is never found by a robot that tries every answer (`SIM`).
3. The road book of the practice title enters every passage and reaches every ending with zero stuck states (`SIM`).
4. The season page of a season of 19 episodes: 120 seconds or less from nothing, 15 or less when one episode changed (`JVM`).
5. The last episodes themselves: needs closed, bound, in budget, every thread closed, no flag unread (`STORY`).

**Reads.** `docs/book3/survey/engine-core.md`, `docs/book3/NEEDS.md` (counts only), the plan's Phase 74, `phase-72.md` P72.03 and P72.14, `phase-73.md` P73.03, `phase-75.md` P75.02 and P75.03.

**Stands on.** `FlagRegistry`, `SimulationRules`, `ClueLedger` (`:script:compiler`), `Campaign`, `PolicyMix`, `Scripted`, `CarryMatrix`, `Exhaustive`, `Coverage` (`:sim`). From S01: `SeasonCheck`,
`NeedsTable`. From S15: `Threads`, `EndingTable`, the walk over all roads. From S11: the season campaign, `EndingReach`.

**Gives.** `Roads` or its successor (P74.01), `FlagLedger` (P74.04), `RoadBook` (P74.07), `SeasonPage` (P74.17).

**What is not here, because somebody else has it.** One ending on every road and an ending nobody reaches: P73.03. What the story owes: P72.14. The last scene of an ending: P73.07. Ten
thousand seasons and which endings they reached: P75.02, P75.03. Placeholders: P75.04. Budgets: Phase 69. This phase calls them and prints what they say.

**Rules of this phase**
- "Nobody can" is only said when it is proved. A search that was cut off says so and never counts as passed.
- A found road is a promise until the engine has played it.
- A report with words of the script stays in `build/`. Only counts and ids may enter the repository or a hand page.
- The four pockets marked STORY wait for the owner's last episodes. Nobody guesses them, and no practice text stands in for them in a gate.

---

## P74.01 [U] :script:compiler: Which roads through a season exist

Depends on: nothing

Files:
- `script/compiler/src/main/kotlin/studio/script/compiler/road/Road.kt`
- `script/compiler/src/main/kotlin/studio/script/compiler/road/Roads.kt`
- `script/compiler/src/main/kotlin/studio/script/compiler/road/Walk.kt`
- `script/compiler/src/test/kotlin/studio/script/compiler/road/RoadsTest.kt`

A question about all roads at once: can somebody stand here with this true? Only what decides the answer is told apart, so a season stays small. The answer is a road, a proof that there is
none, or "not known". S15 built the same kind of walk for P72.03. The two are compared on the same seasons and one of them stays.

Done when:
- [JVM] RoadsTest: 1,500 random small seasons agree with playing every road; late answers, lapses, misses and episode borders; a cut-off search says Unknown
- [JVM] RoadsTest: this walk and the one of P72.03 agree, or the difference is written down with a season that shows it

## P74.02 [U] titles/_fixtures/p74: A season with one fault of each kind

Depends on: P74.01

Files:
- `titles/_fixtures/p74/title.toml`
- `titles/_fixtures/p74/script/e01.txt`
- `titles/_fixtures/p74/script/e02.txt`
- `sim/src/test/kotlin/studio/sim/P74SeasonTest.kt`

Two invented episodes with dull names. A flag nobody reads, a flag read before anybody can have set it, a branch that is always taken, a passage nobody enters, a question whose paper lies on
another road, a thread that stays open in one ending, a person in two places across the border of the episodes. Beside each fault stands its sound twin, which must not be reported.

Done when:
- [SIM] P74SeasonTest: the season compiles and every road ends; the list of seeded faults is read from the folder and not written into the test

## P74.03 [U] :sim: Play the road that was found

Depends on: P74.01, P74.02

Files:
- `sim/src/main/kotlin/studio/sim/GuidedRun.kt`
- `sim/src/test/kotlin/studio/sim/GuidedRunTest.kt`

A road's answers become a policy for `VmBot`. Where the road names nothing, the robot takes the first right answer. It says where the road broke: at which question, and what the player did not hold.

Done when:
- [SIM] GuidedRunTest: every open passage of the fixture is entered by its road; every passage called closed is missing from `Exhaustive`; a road without its paper breaks at the named question

## P74.04 [U] :script:compiler: The flags of a season

Depends on: P74.01

Files:
- `script/compiler/src/main/kotlin/studio/script/compiler/report/FlagLedger.kt`
- `script/compiler/src/test/kotlin/studio/script/compiler/report/FlagLedgerTest.kt`

One row a flag: set where, read where, and one verdict: read, never read, read only before anybody can have set it, read and never set. A table counts as a reader when it decides something
(an ending, a kept thread, a case); a report does not. It speaks of the whole season, so that an episode bound alone is not blamed for what comes later: `STORY_FLAG_UNREAD` is a warning
until the season is marked complete and an error after that.

Done when:
- [JVM] FlagLedgerTest: each verdict once; a flag read only by the ending table counts as read; one read in its own episode before the question that sets it is "too late"; warning and error

## P74.05 [U] :script:compiler: A branch that never branches

Depends on: P74.04

Files:
- `script/compiler/src/main/kotlin/studio/script/compiler/check/ConstantGuards.kt`
- `script/compiler/src/test/kotlin/studio/script/compiler/check/ConstantGuardsTest.kt`

A guard that is true on every road, or on none. The writer meant a difference and the player never sees one.

Done when:
- [JVM] ConstantGuardsTest: always, never and sometimes; a guard that an earlier episode has already decided; two flags that exclude each other

## P74.06 [U] :script:compiler: The passage nobody enters

Depends on: P74.05

Files:
- `script/compiler/src/main/kotlin/studio/script/compiler/check/Unentered.kt`
- `script/compiler/src/test/kotlin/studio/script/compiler/check/UnenteredTest.kt`

Every passage of every episode gets a road or `STORY_PASSAGE_UNENTERED`. The finding names the guard that closes it and the road that comes closest: the one on which the fewest of its terms are wrong.

Done when:
- [JVM] UnenteredTest: the seeded passage and no other; its nearest road; a passage behind a passage that is closed is told once, at the outer one

## P74.07 [U] :sim: A short book of roads

Depends on: P74.03, P74.06

Files:
- `sim/src/main/kotlin/studio/sim/RoadBook.kt`
- `sim/src/test/kotlin/studio/sim/RoadBookTest.kt`

As few whole seasons as possible that together enter every passage, take every option and reach every ending. The rarest place is served first, then what the same road can take along. The same
season gives the same book, so that a tester's "road 7" stays road 7 until the script changes.

Done when:
- [SIM] RoadBookTest: the fixture is covered; no road can be left out; the order does not depend on threads; at most three times as many roads as the most crowded place needs

## P74.08 [S] :sim: The book is played

Depends on: P74.07

Files:
- `sim/src/test/kotlin/studio/sim/RoadBookRunTest.kt`

The road book goes through `SessionBot`, with the real session, its saves and a cold start at each episode.

Done when:
- [SIM] RoadBookRunTest: the practice title: every passage entered, zero stuck, the number of roads and the time in the ledger row

## P74.09 [S] :sim: Robots that begin where nobody goes

Depends on: P74.07, P75.03

Files:
- `sim/src/main/kotlin/studio/sim/RoadMix.kt`
- `sim/src/test/kotlin/studio/sim/RoadMixTest.kt`

A `PolicyMix` for the season campaign: the first runs follow the road book and turn off it at a seeded question, the rest play as before. S11's task takes it by one argument.

Done when:
- [SIM] RoadMixTest: an ending that 2,000 random seasons of the fixture miss is reached; a stuck run still replays from its seed

## P74.10 [U] :script:compiler: Nobody is asked for what he cannot have

Depends on: P74.06

Files:
- `script/compiler/src/main/kotlin/studio/script/compiler/check/FairSeason.kt`
- `script/compiler/src/test/kotlin/studio/script/compiler/check/FairSeasonTest.kt`

`ClueLedger` asks within an episode. This asks across the season: on every road to a question, each thing its right answer needs has been shown, and a paper of an earlier episode can still be opened.

Done when:
- [JVM] FairSeasonTest: the seeded question with its road; a second right answer that needs nothing makes it fair; a paper withdrawn between the episodes is missing

## P74.11 [U] :script:compiler: What stays open when it ends

Depends on: P72.14, P73.03

Files:
- `script/compiler/src/main/kotlin/studio/script/compiler/report/OpenAtTheEnd.kt`
- `script/compiler/src/test/kotlin/studio/script/compiler/report/OpenAtTheEndTest.kt`

Endings across, threads down: closed, open, or not begun, each open one with a road. An ending may leave a thread open on purpose, when the writer says so beside the ending.

Done when:
- [JVM] OpenAtTheEndTest: open in one ending of three; left open on purpose is not reported; closed twice is

## P74.12 [S] :script:compiler: Nobody is in two places in a whole season

Depends on: P67.18

Files:
- `script/compiler/src/main/kotlin/studio/script/compiler/check/SeasonPlaces.kt`
- `script/compiler/src/test/kotlin/studio/script/compiler/check/SeasonPlacesTest.kt`

P67.18 looks at one book of facts. Here the facts of all episodes stand together, and a pair counts only when one road can hold both.

Done when:
- [JVM] SeasonPlacesTest: the pair across the border; the same pair on two roads that never meet is quiet

## P74.13 [S] :script:compiler: How each ending is reached

Depends on: P74.03, P73.03

Files:
- `script/compiler/src/main/kotlin/studio/script/compiler/report/EndingSheet.kt`
- `script/compiler/src/test/kotlin/studio/script/compiler/report/EndingSheetTest.kt`

For every ending the shortest road, answer by answer, for the person with the phone (P75.13). It stays in `build/`: it is the biggest spoiler there is.

Done when:
- [JVM] EndingSheetTest: byte for byte; an ending without a road says so; nothing is written outside `build/`

## P74.14 [S] :script:compiler: The list a writer can work off

Depends on: P74.04, P74.05

Files:
- `script/compiler/src/main/kotlin/studio/script/compiler/report/FlagSheet.kt`
- `script/compiler/src/test/kotlin/studio/script/compiler/report/FlagSheetTest.kt`

Unread flags by episode, each with the option that sets it and the places after it where it could still be read. Two flags that are always set together are named as one.

Done when:
- [JVM] FlagSheetTest: byte for byte; the counts file holds no id and no word

## P74.15 [U] :sim: What the first episode set is there in the last

Depends on: P74.03

Files:
- `sim/src/test/kotlin/studio/sim/LongCarryTest.kt`

Nineteen tiny episodes made in the test. A flag, a clue, a kept message, an open question and a handed-in paper of the first are read in the last, through saves, a cold start before each
episode, and an update of the title in the middle.

Done when:
- [SIM] LongCarryTest: all five arrive on every road; the save after nineteen episodes in kB and the time to load it are in the ledger row

## P74.16 [U] :script:compiler: An episode arrives

Depends on: P74.04

Files:
- `script/compiler/src/main/kotlin/studio/script/compiler/report/Arrival.kt`
- `script/compiler/src/test/kotlin/studio/script/compiler/report/ArrivalTest.kt`

What a new episode still needs, in the order in which it stops a player: it does not compile; a question has no answer bound; a need is only planned; a place, clip or paper has no plain form; a
finished picture is missing. Each line says who can do it: writer, binder, picture, voice.

Done when:
- [JVM] ArrivalTest: an episode with one of each comes out in this order; a complete one gives an empty list; a damaged file is the first line and hides nothing else

## P74.17 [U] :script:compiler: One page for a season

Depends on: P74.06, P74.10, P74.11, P74.16

Files:
- `script/compiler/src/main/kotlin/studio/script/compiler/report/SeasonPage.kt`
- `script/compiler/src/test/kotlin/studio/script/compiler/report/SeasonPageTest.kt`

All checks of the season on one page: proved, failed, or not known, each with a date and the hash of what it looked at. The command `studioc season` is one entry in S01's `:script:cli`.

Done when:
- [JVM] SeasonPageTest: the fixture's faults and no other; a check that was cut off or did not run is "not known" and the page is not green; a hash from yesterday is stale

## P74.18 [U] :script:compiler: Fast enough for one evening

Depends on: P74.17

Files:
- `script/compiler/src/main/kotlin/studio/script/compiler/report/SeasonCache.kt`
- `script/compiler/src/test/kotlin/studio/script/compiler/report/SeasonCacheTest.kt`

A finding is kept with the hash of every episode it looked at. A changed episode asks again only what stood on it.

Done when:
- [JVM] SeasonCacheTest: 19 made-up episodes: 120 s or less from nothing, 15 s or less after one change; cached and fresh page are equal after 50 random changes

## P74.19 [S] :sim: The practice season, all of it

Depends on: P74.08, P74.17

Files:
- `sim/src/test/kotlin/studio/sim/PracticeSeasonTest.kt`

The whole machine on the title that is there today. What it finds in the practice story is counted, reported and not repaired: the text is the writer's.

Done when:
- [SIM] PracticeSeasonTest: the page is made; every open road is played; the counts stand in the report
- [DOC] a finding that is wrong is a fault of this phase and is repaired here, with a test

## P74.20 [STORY] titles: Nothing in the season is only planned

Depends on: P74.16

Done when:
- [STORY] the needs table of the last episodes is closed; `STORY_NEED_PLANNED` and `STORY_NEED_OPEN` are zero

## P74.21 [STORY] titles: The last sittings and statements

Depends on: P74.20

Done when:
- [STORY] every hearing, interrogation and composed text of the last episodes is bound with the kits of Phases 70 and 71 and played on every road

## P74.22 [STORY] titles: The last clips, places and papers

Depends on: P74.20

Done when:
- [STORY] each through its pipeline and inside its budget of Phase 69, each with its plain form

## P74.23 [STORY] titles: Into the endings

Depends on: P74.21, P74.22

Done when:
- [STORY] the road book of the season through the real screens; each ending reached from its roads, each epilogue in place
- [STORY] no flag set and never read, no thread open that the writer did not leave open, no unfair question

## P74.24 [U] The writer's evening

Depends on: P74.02, P74.17, P74.18

Somebody who built none of it is given the fixture with one episode taken out, puts it back, and works the page down to nothing. What he did not understand is written down.

Done when:
- [DOC] the evening step by step with its times; every remark is answered in the report

## P74.25 [S] Gate and report

Depends on: P74.19, P74.24

Files:
- `docs/book3/phase-74-report.md`
- `docs/decisions/ADR-3074-roads.md`

Done when:
- [DOC] one page: what is there, measured numbers, what waits for the story; ADR-3074: a proof over roads and not a sample, one walk for the book, words stay in `build/`
