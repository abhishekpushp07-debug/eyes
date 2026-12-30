# Phase 55 · The final story moves in: Episodes 1 to 3

**Goal.** On the evening a chapter is final, one command carries it from the writer's folder to a playable title, without a letter changed. What the
studio cannot read or has not built comes back to the writer as a short list of questions, never as a patch.

**After this phase.** The writer types `studioc story intake <folder> --into <id>`. The chapters lie in a title of their own, sealed; the title compiles;
every beat that waits for a later phase plays as plain text; and one page says what is asked of whom. The machinery is proved on made-up chapters.
The final story itself is `STORY`.

**Exit gate.**
1. Intake of the practice chapters into an empty folder gives files whose sums equal the source's, and a title that compiles, in one command.
2. Zero files outside `titles/<id>/` change. The gate that says so fails when one does.
3. 10,000 robot seasons through the title that came in, zero stuck states. The writer's checks of Phase 51 pass.
4. From folder to a compiled title with its page: under one minute on `big`, measured.
5. `STORY`: the same four for the final Episodes 1 to 3, every road through the real screens, a cold reader for each.

**Reads.** `docs/book3/plan.txt` Phase 055, `titles/README.md`, `docs/dsl.md`, `docs/book3/ground.md`.
**Stands on.** P51.07 `StoryNote`, P51.09 `big`, P51.12 `Need`, P51.13 intake report, P51.14 `BranchMap`, P51.16 `RoadSearch`, P51.22 and 23 checks; `LooseCheck`,
`ManifestReader`, `TitleFilesTest` (sums), `Placeholders`, `Coverage`.
**Gives.** `Seal`, `Skeleton`, `Question`, `WaitsFor`, `StoryGate`. S04 (56), S05 (60), S06 (66), S12 (74) and S11 (75) run the same command for their episodes.

A rule over everything: these commands print codes, lines and counts. No sentence of a chapter reaches a log, a report in the tree or a test's message.

## P55.01 [U] :script:cli: Taken in untouched

Files:
- `script/cli/src/main/kotlin/studio/script/cli/story/Seal.kt`
- `script/cli/src/test/kotlin/studio/script/cli/SealTest.kt`

Copies bytes, never text. Every chapter gets its sum in `SHA256SUMS`, in the form the practice title uses. The copy goes to a temporary folder beside the target
and is moved in one step, so a power cut leaves the old state or the new one. Read back and compared before the move.

Contract: `public object Seal { fun take(files: List<Path>, into: Path): Outcome<Sealed>; fun broken(season: Path): List<Problem> }`

Done when:
- [JVM] SealTest: files with CRLF, a byte order mark, no last newline and Devanagari arrive with equal bytes; a write that fails half way leaves the old folder
- [JVM] one flipped byte in a sealed chapter is named by file, never by content

## P55.02 [U] :script:cli: A new version of a chapter

Depends on: P55.01

Files:
- `script/cli/src/main/kotlin/studio/script/cli/story/NewVersion.kt`
- `script/cli/src/test/kotlin/studio/script/cli/NewVersionTest.kt`

A sealed chapter is replaced only by `--replace e2`. The page says how many lines changed, which bindings point at a line that is gone, and which saves are affected.
A binding whose line is gone is not repaired: the nearest line is offered as a question.

Done when:
- [JVM] a moved line keeps its binding, a changed line that is bound gives one question with both line numbers, an unchanged chapter changes nothing

## P55.03 [S] :script:cli: Which file is which episode

Files:
- `script/cli/src/main/kotlin/studio/script/cli/story/ChapterFiles.kt`
- `script/cli/src/test/kotlin/studio/script/cli/ChapterFilesTest.kt`

Chapters come as `Chapter 1.txt`, `e01.txt`, `01 - name.txt`. The order is read from the header of the script and not from the file name. Two files for one
episode, a gap, or a header that says another number are questions, and nothing is copied.

Done when:
- [JVM] five ways of naming; a double, a gap and a wrong header each give their question and an untouched target

## P55.04 [U] :script:cli: The title's skeleton

Files:
- `script/cli/src/main/kotlin/studio/script/cli/story/Skeleton.kt`
- `titles/_template/title.toml`
- `script/cli/src/test/kotlin/studio/script/cli/SkeletonTest.kt`

What a title needs beside its chapters, made from what the chapters say: `title.toml` with seasons, episodes, dates, phones and apps, `cast.toml` with every sender,
empty binding files. What cannot be known (a colour, an avatar, who "me" is when two are possible) stands as `# ?` with a question. Never overwrites a file
that is there: a second run adds what is new and touches nothing the writer typed.

Contract: `public object Skeleton { fun of(season: LooseSeason, id: TitleId): Map<String, String>; fun missing(title: TitleSource, season: LooseSeason): Map<String, String> }`

Done when:
- [JVM] skeleton of the practice chapters compiles with zero errors; a second run changes zero bytes; a new sender in a new chapter adds one row and no more

## P55.05 [S] :script:cli: People and phones from the chapters

Depends on: P55.04, P51.07

Files:
- `script/cli/src/main/kotlin/studio/script/cli/story/People.kt`
- `script/cli/src/test/kotlin/studio/script/cli/PeopleTest.kt`

Two spellings of one sender, a sender who never spoke before, a phone the notes name and nobody owns. `PHONE` lines give `[[phone]]` and its turns.

Done when:
- [JVM] on `big`: 14 turns, the right owner for each; a near miss of a name is a question with both spellings' line numbers

## P55.06 [U] :script:model :script:cli: A question for the writer

Files:
- `script/cli/src/main/kotlin/studio/script/cli/story/Question.kt`
- `docs/questions.md`
- `script/cli/src/test/kotlin/studio/script/cli/QuestionTest.kt`

One type for everything the studio asks: where, what it could not read, two or three answers she can choose, and what happens if she never answers. Sorted by
what stops the evening. A question answered in `book/answers.toml` is not asked again; one whose line changed is.

Contract: `public data class Question(val id: String, val ref: SourceRef, val code: ProblemCode, val choices: List<String>, val otherwise: String, val stops: Boolean)`

Done when:
- [JVM] each code intake can raise has its question in plain words; an answer silences exactly one; no question holds a word of the chapter

## P55.07 [U] :script:compiler: What waits for a later phase plays as plain text

Depends on: P51.12

Files:
- `script/compiler/src/main/kotlin/studio/script/compiler/check/WaitsFor.kt`
- `docs/bindings/needs.md`
- `script/compiler/src/test/kotlin/studio/script/compiler/WaitsForTest.kt`
- `sim/src/test/kotlin/studio/sim/PlainFormTest.kt`

`book/needs.toml` says how each need is met: by a binding, by a phase that comes later, or by plain text for good. An unmet one plays as text and never stops a road.
In a release each is a finding with its phase's number.

Done when:
- [SIM] `big` with every new prompt unmet: zero stuck states; [JVM] a need met twice, or a binding for one marked "later", is named at its line

## P55.08 [S] :script:cli: Intake says who has to do what

Depends on: P51.13, P55.06, P55.07

Files:
- `script/cli/src/main/kotlin/studio/script/cli/IntakeReport.kt`
- `script/cli/src/test/kotlin/studio/script/cli/IntakePageTest.kt`

The page has three lists: the writer's questions, the pictures and sounds to make, and the phases it waits for. The first line says whether it can be played tonight.

Done when:
- [JVM] golden page for `big` in text and JSON; a planted secret sentence appears in neither

## P55.09 [U] :script:cli: One command from folder to title

Depends on: P55.01 to P55.08

Files:
- `script/cli/src/main/kotlin/studio/script/cli/story/MoveIn.kt`
- `script/cli/src/test/kotlin/studio/script/cli/MoveInTest.kt`

`studioc story intake <folder> --into <id>`: read, ask, seal, skeleton, compile, map, page. A fault anywhere leaves the tree as it was. `--dry-run` writes nothing.

Done when:
- [JVM] practice chapters into an empty title: sums equal, zero errors; every step made to fail once, the tree byte for byte as before
- [JVM] `big` in under 60 seconds, the time printed

## P55.10 [S] :script:cli: Playable on the owner's phone tonight

Files:
- `script/cli/src/main/kotlin/studio/script/cli/story/PlayTonight.kt`
- `script/cli/src/test/kotlin/studio/script/cli/PlayTonightTest.kt`

`--play` packs the title in its plain form and prints the one line that installs it. It uses the writer's road that already exists and adds none.

Done when:
- [JVM] the pack opens in the runtime of the writer's road; [DEV] on a phone

## P55.11 [U] build-logic: Nothing outside the title moved

Files:
- `tools/book3/story-gate.sh`
- `tools/book3/test_story_gate.py`

Compares a branch with its base. A story that moves in may change `titles/<id>/` only. Anything else is a finding that must stand in the phase's report, with its
reason. The practice title is held by its sums.

Done when:
- [BUILD] a planted change in :engine, in another title and in a sealed chapter each fail with the path; a clean branch passes

## P55.12 [S] :script:compiler: No word of a story in the studio

Depends on: P55.11

Files:
- `tools/book3/story-words.py`
- `tools/book3/test_story_words.py`

The names of people, places and pins of every title are looked for in the code. Ordinary words are allowed once, with a reason, in `config/genericity/allow.txt`.

Done when:
- [BUILD] a planted name of the new title in a module fails; a title added at run time is covered without a change

## P55.13 [U] :script:compiler: The clue ledger from the chapters

Depends on: P51.22

Files:
- `script/compiler/src/main/kotlin/studio/script/compiler/report/ClueLedger.kt`
- `script/compiler/src/test/kotlin/studio/script/compiler/ClueLedgerTest.kt`

What each pin claims, where it is found, what it is needed for, with gaps as questions. The writer's truth column stays out of every pack.

Done when:
- [JVM] on the practice chapters the found places equal the hand-made ledger; a planted pin without a source is a question; the truth column is in no pack

## P55.14 [S] titles: Two families of made-up chapters

Files:
- `tools/book3/make_chapters.py`
- `script/cli/src/test/kotlin/studio/script/cli/HostileChaptersTest.kt`

A clean set and a hostile set for this phase: renamed files, a letter from another alphabet that looks the same, tabs, a chapter that ends in the middle, an unknown kind.
Made by a script, sums printed.

Done when:
- [JVM] each hostile file gives its one question and stops nothing else

## P55.15 [U] :sim: Every road of a title that came in

Depends on: P51.14, P51.16

Files:
- `sim/src/main/kotlin/studio/sim/TitleRoads.kt`
- `sim/src/test/kotlin/studio/sim/TitleRoadsTest.kt`

Takes any title. Up to 200,000 states it searches fully, above that 10,000 seasons, and says which of the two it did. It prints roads nobody walked by line number.

Done when:
- [SIM] `mini`, the practice title and `big`: zero stuck states; the same seeds give the same report

## P55.16 [U] :app: A twin that plays any title through the screens

Files:
- `app/src/test/kotlin/studio/app/SeasonTwin.kt`
- `app/src/test/kotlin/studio/app/SeasonTwinTest.kt`

Today's twin knows the practice story by heart. This one reads the pack: it finds each question on the screen by its semantics, answers it as the engine-only run did, and
compares the two worlds after every answer.

Done when:
- [JVM] the practice title and `mini` without a line of code about either; a planted difference is found at its op

## P55.17 [S] :sim: What the player could not know

Depends on: P51.22, P55.15

Files:
- `sim/src/main/kotlin/studio/sim/ProofInHand.kt`
- `sim/src/test/kotlin/studio/sim/ProofInHandTest.kt`

For each question: which proof he can hold on every road that reaches it. A question some road reaches without its proof is a finding.

Done when:
- [SIM] a planted question before its proof is found with one example road

## P55.18 [S] :script:compiler: The needs of a season, side by side

Files:
- `script/compiler/src/main/kotlin/studio/script/compiler/report/SeasonNeeds.kt`
- `script/compiler/src/test/kotlin/studio/script/compiler/SeasonNeedsTest.kt`

One table over all chapters in: what each asks for, which phase gives it, and the first chapter that waits for it. This is the list the later crews plan with.

Done when:
- [JVM] golden table on `big` and the practice chapters; counts equal the needs of the single chapters

## P55.19 [S] :script:cli: The cold reader's sheet

Files:
- `script/cli/src/main/kotlin/studio/script/cli/story/ColdReader.kt`
- `script/cli/src/test/kotlin/studio/script/cli/ColdReaderTest.kt`

One page a chapter for somebody who does not know the story: what he believes at five points, with room to write. Points are line numbers and times, not hints.

Done when:
- [JVM] five points a chapter, none after the answer is shown; the sheet names no pin that is not yet found
- [JVM] the sheet has a place for the clock at the start and at the end, the one real number for the playing time (G04)

## P55.20 [S] docs: The writer's evening, on one page

Files:
- `docs/writers-evening.md`
- `script/cli/src/test/kotlin/studio/script/cli/WritersEveningPageTest.kt`

`docs/writers-evening.md`: from "the chapter is final" to "it plays on my phone", each command with what she sees.

Done when:
- [DOC] every command on the page is run by a test, and its output has the lines the page promises

## P55.21 [STORY] Episodes 1 to 3 taken in

The final chapters, sealed in a title of their own. Every line the compiler could not read is a question that has its answer.

Done when:
- [STORY] sums equal the writer's; zero open questions that stop

## P55.22 [STORY] Bound and staged

Cast, phones, watchers, cameras, papers, pictures, sounds, calls of the three episodes. The opening film stays a marked placeholder until Phase 56.

Done when:
- [STORY] coverage of prompts and voice 100 %; every placeholder in the list

## P55.23 [STORY] Through the interface

Done when:
- [STORY] every road through the real screens equals its engine-only twin; 10,000 seasons, zero stuck; a cold reader's sheet for each episode

## P55.24 [U] all: The evening, walked

Files:
- `script/cli/src/test/kotlin/studio/script/cli/EveningWalkTest.kt`
- `docs/book3/phase-55-walk.md`

Somebody who did not build it takes `big` cut into chapters from a folder to a page and a pack, with only `docs/writers-evening.md` in hand. Every place where he had to
guess is mended.

Done when:
- [JVM] the walk as a test; [DOC] his list, each line closed

## P55.25 [S] all: The gate and the report

Files:
- `tools/book3/gate55.sh`
- `docs/book3/phase-55-report.md`

Done when:
- [BUILD] gates 1 to 4 in one command; [DOC] `phase-55-report.md` with the numbers and what waits for the story
