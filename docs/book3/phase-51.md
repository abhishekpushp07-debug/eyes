# Phase 51 · Authoring tools II: branch map, binding editor, fair-play checks

**Goal.** The writer never guesses and never waits. She drops a chapter and reads on one page what it asks for; she sees its roads; she plays
any road at a desk; she points at a photograph and the clue is bound. And fifteen crews add their data to the compiler without meeting.

**After this phase.** A writer opens an episode on a computer, sees its roads as a map, plays any road in a window, binds a moment by pointing
at it, and gets a list of what each episode asks of the platform.

**Exit gate.**
1. Every binding file in the tree opens in the editor and saves back byte for byte. (The plan says six bound episodes. Today E1, E5, both of
   `mini` and `demo-two` have one; the test takes every file there is, so the number grows by itself, and the report prints it.)
2. The branch map counts the same roads as the robot: on `mini` against the full search, on every other title against the campaign.
3. The needs table lists every kind the drafts of Episodes 1 to 12 hold, 5 prompt kinds and 6 screen kinds at least, measured on `big` and on the
   practice title. The final chapters themselves are `STORY`.
4. `big` (400 messages, 222 conditions, 14 changes of phone) goes through intake, map, simulator and checks in under 10 seconds together.

**Reads.** `docs/compiler.md`, `docs/bindings.md`, `docs/bindings/README.md`, survey `script-compiler`.
**Stands on.** `SeasonTree`, `Anchors`, `TomlSource`, `LoweredEpisode.sources`, `Coverage`, `Exhaustive`, `CarryMatrix.unread`, `DeadContent`,
`SimStudio.step`, `StepFrame`, `PinBinding.reachable`, `LooseDraft`. Book 2: P26.05, P27.07, P48.13 for the new answers.
**Gives, frozen when published.** `StoryTable` (with S02), `StoryLine`, `WriterOnly` in `studio.script.model.story`; `WriterTable`, `StoryData`, `Written`,
`SeasonCheck`, `SeasonInput`, `TableMaker`, `StoryNote` in `:script:compiler`; `MoveSource` in `:sim`; `Need`; `Road`; the fixture title `big`.

Part one, pockets 1 to 10, is the compiler half of the foundation: each is joined the moment it is green.

## P51.01 [U] :script:model :script:compiler: One type is the whole schema of a story table

Files:
- `script/model/src/main/kotlin/studio/script/model/story/StoryLine.kt`
- `script/compiler/src/main/kotlin/studio/script/compiler/bind/StoryReader.kt`
- `script/compiler/src/main/kotlin/studio/script/compiler/bind/StoryTables.kt`
- `script/compiler/src/test/kotlin/studio/script/compiler/StoryTablesTest.kt`

A crew writes one `@Serializable` type and one line in a list. The compiler reads the TOML against that very type; the engine reads the same
type back. No second description of the keys exists that could drift. Every fault is named at its own line with the nearest right word:
unknown and missing keys, wrong values, ids this title does not have, words that match no line of the script, two rows with one id.
Lines and answers are written in the script's own words and arrive as `(season, episode, op)` and as a `Target`. A field for the writer only never reaches a pack. The blocks of
Book 1 stay as they are, byte for byte.

Contract:
```kotlin
public class StoryTable<T : Any>(name: String, format: KSerializer<T>, picture: Boolean = false) { fun of(pack: EpisodePack): T?; fun of(title: TitlePack): T? }
public data class StoryLine(val season: SeasonId, val episode: Int, val pc: Int)
internal class WriterTable<T : Any>(table: StoryTable<T>, packed: Boolean = true)
public class StoryData { fun <T : Any> of(table: StoryTable<T>): Written<T>? }     // Written: value, at("wall[2].id"): SourceRef
```
Done when:
- [JVM] StoryTablesTest: a row with a line, an enum list, inner blocks and a map reaches the check with its source line and the pack with the right
  op; the writer's field is in the first and not in the second; five faults in one file are five problems on five right lines
- [JVM] picture rows leave the structure hash as it was; every existing title compiles to the same bytes
- [JVM] BindingsReferenceTest: a table without its page in `docs/bindings/`, or with a key the page forgets, fails

## P51.02 [S] :script:compiler build-logic: `book/*.toml` and the new kinds of asset are accepted once

Files:
- `script/compiler/src/main/kotlin/studio/script/compiler/read/TitleWalker.kt`
- `script/compiler/src/main/kotlin/studio/script/compiler/emit/AssetManifest.kt`
- `script/compiler/src/main/kotlin/studio/script/compiler/emit/AssetLimits.kt`
- `script/compiler/src/test/kotlin/studio/script/compiler/BookRoadsTest.kt`

`titles/<id>/book/<name>.toml` holds what belongs to the whole title. Assets of kind `clip`, `place` (at most 3 MB) and `bench` go the road of the
others: named, sized, hashed, listed. The object limit stays. A broken or too large file is refused by name.

Done when:
- [JVM] a title with one book file and one file of each kind compiles and lists them; a hidden, linked or misspelt one is not taken
- [JVM] a place of 3 MB and one byte is refused; existing titles compile to the same bytes
- [BUILD] a changed book file makes `compileTitles` run again

## P51.03 [S] :script:compiler: One list of season checks

Files:
- `script/compiler/src/main/kotlin/studio/script/compiler/check/SeasonCheck.kt`
- `script/compiler/src/main/kotlin/studio/script/compiler/CheckedSeason.kt`
- `script/compiler/src/test/kotlin/studio/script/compiler/SeasonRulesTest.kt`

`SeasonInput` gives a check the title, the resolved season, the lowered episodes, their story rows with source lines and the title's books. One
place per phase in the list, so that two crews never touch the same line. A check that breaks is a fault with its name, not a crash.

Contract: `internal fun interface SeasonCheck { fun check(input: SeasonInput): List<Problem> }`

Done when:
- [JVM] a check's problem arrives in the compile result with its line; a check that throws arrives as a problem that names it
- [DOC] two branches that add under 52 and 53 merge without a conflict (tried by hand, noted in the ledger)

## P51.04 [S] :script:compiler: Room in Lowering and TargetBinding, without changing a byte

Files:
- `script/compiler/src/main/kotlin/studio/script/compiler/lower/Lowering.kt`
- `script/compiler/src/main/kotlin/studio/script/compiler/bind/TargetHeads.kt`
- `script/compiler/src/test/kotlin/studio/script/compiler/TargetBindingTest.kt`

Pure splits. A new answer form is one entry in the list of heads and one small function.

Done when:
- [JVM] every test of `:script:compiler` passes as before
- [BUILD] the packs of every title have the same hashes before and after

## P51.05 [U] :sim: A robot that new tools can teach

Files:
- `sim/src/main/kotlin/studio/sim/MoveSource.kt`
- `sim/src/main/kotlin/studio/sim/MoveSources.kt`
- `sim/src/main/kotlin/studio/sim/VmMoves.kt`
- `sim/src/test/kotlin/studio/sim/MoveSourcesTest.kt`

`MoveSource` offers the moves of a new tool. With an empty list the robot plays every title exactly as before, draw for draw. A move that the engine
refuses is a finding of the robot and never swallowed.

Contract: `internal fun interface MoveSource { fun moves(pack: EpisodePack, step: Step): List<Move<Input>> }`

Done when:
- [SIM] all simulation goldens unchanged; a source with one good and one refused move: the first is played, the second is reported

## P51.06 [U] :script:compiler: Heads for the new answers

Depends on: P52.02

Files:
- `script/compiler/src/main/kotlin/studio/script/compiler/bind/ReadingHeads.kt`
- `script/compiler/src/main/kotlin/studio/script/compiler/bind/TimeHeads.kt`
- `docs/bindings/targets.md`
- `script/compiler/src/test/kotlin/studio/script/compiler/TargetHeadsTest.kt`

What the writer types for `Phrase`, `SetOf`, `Nothing`, `Details`, `Control`, `Moment`, `Stretch`, `RegionAt`, `Contact`, `Span`, `Detail`, `Clauses`, `Post` and
`Comment`. Short words he would guess, one example each, and a message that shows the right form when he misses.

Done when:
- [JVM] each head parses its example, refuses a near miss at the right line, and its target matches itself

## P51.07 [U] :script:compiler :script:cli: The writer's notes, typed, once

Files:
- `script/compiler/src/main/kotlin/studio/script/compiler/sem/StoryNote.kt`
- `script/compiler/src/main/kotlin/studio/script/compiler/sem/StoryNotes.kt`
- `script/cli/src/main/kotlin/studio/script/cli/LooseDraft.kt`
- `script/compiler/src/test/kotlin/studio/script/compiler/StoryNotesTest.kt`

`PHONE AWAY SAME SEEN HOW LOCKED REAL TIME DRAFT FUSE IF NO ANSWER MEDIA HINT TICKS THEN` become values with a line. The loose check and the compiler use the one
parser. An ordinary remark stays an ordinary remark; `PHNE:` gets "did you mean PHONE". Note text never reaches a pack.

Done when:
- [JVM] every form in the loose fixtures parses to its values; each malformed form gives one problem at its line; codes and counts of the loose check
  are what they were
- [JVM] a remark for humans gives nothing, a near miss gives a warning with the nearest word

## P51.08 [S] :script:compiler: Speech stands in quotes, and a film has a clock

Files:
- `script/compiler/src/main/kotlin/studio/script/compiler/sem/SayMode.kt`
- `script/compiler/src/main/kotlin/studio/script/compiler/resolve/MediaTags.kt`
- `script/compiler/src/test/kotlin/studio/script/compiler/QuotedSpeechTest.kt`
- `script/compiler/src/test/kotlin/studio/script/compiler/MediaTagsTest.kt`

An answer wholly in double quotes is said; any other is done. `[video, 1.24]` is a film of 84 seconds; `[video, 1.75]` is refused.

Done when:
- [JVM] both rules, on both sides; the packs of existing titles are the same bytes

## P51.09 [S] titles: One made-up episode as large as the largest chapter

Files:
- `tools/book3/make_big.py`
- `titles/_fixtures/big/title.toml`
- `script/compiler/src/test/kotlin/studio/script/compiler/BigFixtureTest.kt`

About 400 messages, 222 conditional blocks, 14 changes of phone, papers, calls, every kind of question, one end. The same bytes every time.

Done when:
- [SIM] compiles strictly, 400 robot runs without a stuck state; compile time written down

## P51.10 [U] :script:compiler: Books of the title, derived tables, and the pictures they name

Depends on: P51.01, P51.02, P51.03, P52.01

Files:
- `script/model/src/main/kotlin/studio/script/model/story/Shows.kt`
- `script/compiler/src/main/kotlin/studio/script/compiler/bind/StoryAssets.kt`
- `script/compiler/src/main/kotlin/studio/script/compiler/emit/Placeholders.kt`
- `script/compiler/src/test/kotlin/studio/script/compiler/StoryAssetsTest.kt`

`book/<name>.toml` is read through its `StoryTable`; lines are written `e2 message(...)`. What a phase derives from the script and its rows (who has read
what, who was told) is made here, after every episode has its ops and before the checks, and goes into `EpisodePack.tables` and `TitlePack.tables`. An
`AssetId` in any story table counts as used: missing art gets its placeholder in debug and is refused in release, as everywhere.

Contract: `internal fun interface TableMaker { fun make(input: SeasonInput, into: MadeTables) }`, `MadeTables.put(episode, table, value)`

Done when:
- [JVM] a book with a line of episode 2 arrives in the title pack with the right op; a fault in it has its line
- [JVM] a maker's table is in the pack and in the structure hash; without tables the packs are the same bytes
- [JVM] an asset named only in a story table is listed, has a placeholder in debug and fails a release without it

## P51.11 [U] build :kernel :script:model :engine: Ground truth, and a door kept open

Files:
- `docs/book3/ground.md`
- `tools/book3/second/run.sh`

What Books 1 and 2 really built, counted from the ledger. Every library, Kotlin and Android against its current version, with what a move would bring and
cost; what is worth it moves here, once. The three modules that would travel to another system are compiled for one (Kotlin/JS, sources
only, with a thin stand-in for the few Java types they use), so that a new JVM-only import is seen the same night.

Done when:
- [DOC] `ground.md`: phase by phase done and open; a row for each library
- [BUILD] the second compile passes; a deliberate `java.nio.file` import in `:engine` fails it
- [BUILD] all pure tests on the moved versions

## P51.12 [U] :script:compiler: What an episode asks for

Files:
- `script/compiler/src/main/kotlin/studio/script/compiler/report/Need.kt`
- `script/compiler/src/main/kotlin/studio/script/compiler/report/NeedsTable.kt`
- `script/compiler/src/main/resources/abilities.tsv`
- `script/compiler/src/test/kotlin/studio/script/compiler/NeedsTableTest.kt`

Every prompt, tool, event, picture, sound, film, phone, paper, note and table of an episode becomes a need with its line. A list in the resources says for each
kind whether it is there, which phase brings it, or that nobody knows it. A beat that waits plays as plain text and says which phase it waits for.

Contract:
```kotlin
public enum class NeedKind { PROMPT, SCREEN, EVENT, PICTURE, SOUND, FILM, PHONE, PAPER, NOTE, TABLE }
public sealed interface NeedState { Ready; Planned(phase: Int); New }
public data class Need(val kind: NeedKind, val name: String, val episode: Int, val ref: SourceRef, val state: NeedState)
```
Done when:
- [JVM] `big` and the practice title: every kind found, counts equal to a count made by hand on `mini`; a made-up `? RADAR ·` is New, at its line

## P51.13 [U] :script:cli: One command takes the chapters and answers on one page

Files:
- `script/cli/src/main/kotlin/studio/script/cli/BookCommands.kt`
- `script/cli/src/main/kotlin/studio/script/cli/IntakeReport.kt`
- `script/cli/src/test/kotlin/studio/script/cli/IntakeTest.kt`

`studioc story intake <folder>`: the loose check, the owner's own rules, the needs, the questions. The page starts with what to do, not with numbers: "3 lines I
cannot read. 2 things nobody has built. The rest plays." Codes, lines and counts only; no sentence of a private draft is ever printed.

Done when:
- [JVM] on the loose fixtures: page and JSON; a planted unread line, an unknown kind and a wrong phone name all appear, no word of the text does
- [JVM] a path with `builders` is refused as before

## P51.14 [U] :script:compiler: Every road of an episode

Files:
- `script/compiler/src/main/kotlin/studio/script/compiler/report/BranchMap.kt`
- `script/compiler/src/main/kotlin/studio/script/compiler/report/RoadStates.kt`
- `script/compiler/src/test/kotlin/studio/script/compiler/BranchMapTest.kt`
- `sim/src/test/kotlin/studio/sim/BranchRoadsTest.kt`

A road is one side of one conditional jump, the key the robot already records. The map knows for each: its condition as written, its lines, whether any earlier
answer can open it, the flags it reads and sets. Beside it: flags that are set and never read, passages no road reaches, and where the ends are.

Contract: `public data class Road(val at: StoryLine, val taken: Boolean, val ref: SourceRef, val condition: FlagExpr, val open: Boolean)`

Done when:
- [SIM] `mini`: the open roads are exactly those of the full search. Every other title: no road played by the campaign is missing or called closed
- [JVM] a flag set and never read across the season, and a passage behind a flag nobody sets, are found at their lines

## P51.15 [U] :script:compiler: The map as a page

Files:
- `script/compiler/src/main/kotlin/studio/script/compiler/report/BranchPage.kt`
- `script/compiler/src/main/resources/studio/branches.html`
- `script/cli/src/main/kotlin/studio/script/cli/BranchesCommand.kt`
- `script/compiler/src/test/kotlin/studio/script/compiler/BranchPageTest.kt`

`studioc branches <title>` writes one HTML file that opens anywhere, without network. The episode runs downwards like the story; a condition is a fork with the words
that open it; closed roads and unread flags are marked; a click on a flag lights every place that sets or reads it. 222 forks stay readable.

Done when:
- [JVM] the page of `mini` and `big` holds every road once, is self-contained and valid; private or release text rules hold
- [SHOT] pictures of `mini` and `big`, looked at by the watcher

## P51.16 [U] :sim: The desk's engine: back, to a line, with a flag

Files:
- `sim/src/main/kotlin/studio/sim/DeskRun.kt`
- `sim/src/main/kotlin/studio/sim/RoadSearch.kt`
- `sim/src/test/kotlin/studio/sim/DeskRunTest.kt`
- `sim/src/test/kotlin/studio/sim/RoadSearchTest.kt`

A run is its journal. Back takes away the last input. "To this line" searches the shortest road there from where the player stands, or says no road leads there. A
forced flag starts the episode as if an earlier one had set it, and the run says so on its face for as long as it lasts.

Contract: `public class DeskRun { fun back(); fun play(move: Int); fun to(ref: SourceRef): Boolean; fun force(flag: FlagId, on: Boolean); val frame: DeskFrame }`

Done when:
- [SIM] `mini`: every line that any road plays is reached by `to`, and replaying that journal ends on it; back after n moves is the state after n-1
- [SIM] `big`: `to` the last line in under two seconds

## P51.17 [U] :desk: The desk window

Files:
- `desk/src/main/kotlin/studio/desk/DeskWindow.kt`
- `desk/src/main/kotlin/studio/desk/TalkPane.kt`
- `desk/src/main/kotlin/studio/desk/Main.kt`
- `desk/src/test/kotlin/studio/desk/DeskWindowTest.kt`

Script on the left with the line that plays now, the talk in the middle as it will look on the phone, the answers below it, flags and pins on the right. Keys: up
and down through what was played, a click on a line goes there, a click on a flag forces it. Swing from the JDK, no new library.

Done when:
- [JVM] the panes painted without a screen: `mini` at three points, right line marked, right answers offered
- [SHOT] three pictures, light and dark, looked at by the watcher

## P51.18 [U] :desk :app: Go on playing on the phone

Files:
- `desk/src/main/kotlin/studio/desk/PhoneFile.kt`
- `app/src/debug/kotlin/studio/app/DeskJournal.kt`
- `desk/src/test/kotlin/studio/desk/PhoneFileTest.kt`
- `app/src/test/kotlin/studio/app/DeskJournalTest.kt`

The run is written as a save of the engine's own format and pushed over `adb`; a debug build picks it up, checks pack and hash and continues exactly there. A
release build does not contain the door.

Done when:
- [JVM] a journal from the desk, through the file, resumes to the same world hash; a file for another pack is refused with words
- [BUILD] the release contents check finds no trace of the receiver
- [DEV] desk to phone and one more answer there

## P51.19 [U] :script:compiler: A pen that changes only what you meant

Files:
- `script/compiler/src/main/kotlin/studio/script/compiler/bind/BindingWriter.kt`
- `script/compiler/src/test/kotlin/studio/script/compiler/BindingWriterTest.kt`

Writes one cell, one row or one inner block into a binding file as a person would have typed it, at the line where it belongs. Every other byte stays: comments,
order, spaces, line ends. It never writes the file anew from data.

Contract: `internal object BindingWriter { fun put(text: String, edit: BindingEdit): Outcome<String> }`

Done when:
- [JVM] every binding file of every title: opened, each row put back as it is, equal byte for byte; a changed cell changes that cell only
- [JVM] 2,000 random edits, seeded: the result parses and differs from the old data exactly by the edit

## P51.20 [U] :script:compiler: What pointing means

Files:
- `script/compiler/src/main/kotlin/studio/script/compiler/bind/PointedAt.kt`
- `script/compiler/src/test/kotlin/studio/script/compiler/PointedAtTest.kt`

A rectangle or an outline on a photograph, a word in a paper, a span in a film, a line in the script become the cells a person would type: rounded, within the picture,
with room around the finger, not over a neighbour, with the shortest words that find the line.

Done when:
- [JVM] each kind, written with the pen, compiles and binds the thing pointed at; the shortest words are unique in every title
- [JVM] a region too small for a finger on a 360 dp phone, or over another, is refused with the reason
- [JVM] a region remembers the digest of its picture: the same name with another cut gives one finding at its line (G01)

## P51.21 [U] :desk: The binding editor

Files:
- `desk/src/main/kotlin/studio/desk/EditorWindow.kt`
- `desk/src/main/kotlin/studio/desk/PicturePane.kt`
- `desk/src/main/kotlin/studio/desk/PaperPane.kt`
- `desk/src/test/kotlin/studio/desk/EditorWindowTest.kt`

What still has no binding stands in a list. Choose one, point, see at once whether it compiles, undo. The clue is bound without a word of TOML being read.

Done when:
- [JVM] a scripted hand binds a photograph, a word and a moment in a copy of `mini`; the file compiles and the robot finds the clue by them
- [SHOT] pictures of each pane, looked at by the watcher

## P51.22 [U] :script:compiler: Fair play

Files:
- `script/compiler/src/main/kotlin/studio/script/compiler/check/FairPlay.kt`
- `script/compiler/src/test/kotlin/studio/script/compiler/FairPlayTest.kt`

On every road that reaches a question, the thing that answers it was on the phone before: the message delivered, the paper given, the pin granted, the picture
sent. A pin offered as proof exists by then. The report names the question, the road and what is missing, in one sentence.

Done when:
- [SIM] every existing title passes, or its findings are true ones, listed; agreement with a check of the same thing by the robot on `mini`
- [JVM] a planted answer that comes one line too late on one road of four is found, and only there
- [JVM] what only the opening film says does not count as known: a planted question of that kind is found (G03)

## P51.23 [U] :script:compiler: Continuity

Files:
- `script/compiler/src/main/kotlin/studio/script/compiler/check/Continuity.kt`
- `script/compiler/src/test/kotlin/studio/script/compiler/ContinuityTest.kt`

Across episodes: a name spelled two ways, a day of the week that is not that date, a time told about an event that the event's own line contradicts, a person who
writes from a phone he does not hold. Warnings, never errors: people in stories lie. A line can be marked as meant.

Done when:
- [JVM] each kind planted and found once; no finding on the practice title that a reader would call wrong, counted and listed
- [JVM] a finding about a name, a day or a time names both lines (G02)

## P51.24 [U] all: The writer's evening

Files:
- `desk/src/test/kotlin/studio/desk/WritersEveningTest.kt`
- `docs/book3/phase-51-walk.md`

Somebody who built none of it takes `big`: intake, needs, map, plays to a line, forces a flag, binds a photograph, a word and a moment, sees the checks, and writes down
every second in which he had to think. What hurts is repaired here.

Done when:
- [DOC] the walk with times and the list of what was changed after it
- [STORY] the same with a chapter of the final story and its writer

## P51.25 [S] all: The gate and the report

Files:
- `tools/book3/gate51.sh`
- `docs/book3/phase-51-report.md`

Done when:
- [BUILD] the pure gate on this branch, before and after compared; the four lines of the exit gate with their numbers in `phase-51-report.md`
