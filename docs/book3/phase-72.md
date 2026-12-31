# Phase 72 · The case: grounds, sealed answers, case file, recap, threads

**Goal.** A season is sixteen days of names, dates and promises. The player must be able to say one sentence to one person and lay under it
what holds it, to put a guess away and meet it again days later, and to come back after a week and know in ten seconds where he stands.

**After this phase**
- He makes a case the way people do: a sentence, and papers under it. The listener does not count. He says "and who saw him?", or "what has
  this bill to do with it?", one thing at a time, and the papers stay where they lie.
- He seals an answer. Nobody says whether it was right. Days later the envelope opens and his own words lie in it, with their day.
- The phone has a case file: people, days, exhibits, what is proved, what is still open. He never typed a word of it.
- When he was away, "Previously" shows his own road: one moment after a day, up to six after a month.
- If the title wishes it, one quiet question ends the day: whom do you suspect? Later somebody can say: you said so on day four.
- The writer gets a list: every promise the story made, where it was kept, and which one is still open on which road.

**Exit gate**
1. On the fixture title every subset of the papers in the player's hand is tried on every case: exactly the sets the writer allows are
   accepted, in any order, and "lay everything" never is.
2. Until the envelope opens, a player who was right and one who was wrong see the same phone: every public query is equal between the two.
3. After 2,000 robot seasons the case file lists every proved fact and no unproved one, against a second count taken from the journal alone.
4. Over the same seasons a recap after 30 virtual days names only what that player did.
5. The thread list of the fixture shows zero promises kept twice and names the one that is left open; three seeded faults, three found.
6. A title without `cases`, `threads` and `suspects` compiles to the same bytes as before, and every old save loads.
7. Every screen in dark and light, font 1.0 and 1.5, on 360 dp, with a screen reader, with reduced motion, without sound.

**Reads.** `CONTRACT.md` 2 to 6, `DECISIONS.md`, `docs/bindings.md` (Targets), `docs/engine.md`.

**Stands on.** `Execution.submit`, `Target.matches`, `Pending`, `InteractionRecord`, `History`, `ReplayCodes`, `Replayer.history`, `PinState.grantedSeq`
(engine); `TitleSession.routeAnswer`, `ArgumentLinks`, `SurfacePlugin`, `AppPlugin` (phone); from the foundation `EpisodePack.tables`, `TitlePack.tables`,
`ToolKinds`, `Target.SetOf`, `SessionStoryIndex` (S02), `TableSpec`, target heads, `MoveSource` (S01), `P72Wiring`, `:apps:casefile` (S11); from Book 2 the
contracts P35.02 (ledger of decisions), P35.03 (facts that outlive an episode), P35.11 (`Decision`, here `CaseFile.Answer`).

**Gives.** `Mark`, `Threads`, `CaseTable`, `SuspectTable` in `studio.script.model.story`; `Target.Grounds`; `CaseFile` with
`TitleSession.caseFile(frame)`; the surface kind `case`; the app kind `casefile`.

**Four decisions that carry the phase**
1. *A listener, not a scale.* A refusal is one sentence about one thing: the first ground that nothing holds, in the writer's order, or else the paper that
   does not belong. No number, no bar, no empty slots: how many papers it takes is part of the riddle.
2. *What is wrong has a voice.* The writer's own wrong options answer a case that lacks a ground (`lacks(2)`). They are ordinary options with ordinary
   replies, so they are in the chat, in the journal and in the robot's hands. Only where he wrote none does the phone's own line speak.
3. *Nothing is typed twice.* The case file is made on reading from what the player has seen, answered and been given. What has no words in the script has no row.
4. *A seal is silent.* A sealed answer is taken like any other, but no reply, no sound, no vibration, no count and no colour may tell. The compiler refuses a
   sealed question whose options differ in anything the player could notice before the envelope opens.

**Who.** A builds the compiler and the robot, B the engine, C the screens, the lead the types, the fixture and the join. Checker: B checks A, C checks B,
A checks C and the lead. The watcher of C's screens is B; of the lead's, C.

## P72.01 [U] :script:model: The shared types

Depends on: nothing. Builder: lead.

Files:
- `script/model/src/main/kotlin/studio/script/model/story/{Threads,CaseTable,EndingTable,Credits}.kt`
- `engine/src/main/kotlin/studio/engine/query/{CaseFile,RoadMap}.kt`
- `script/model/src/test/kotlin/studio/script/model/story/StoryTablesTest.kt`
- `script/model/src/test/kotlin/studio/script/model/story/EndingTableTest.kt`

No table of ours stands in the title pack (decision 40): every episode carries its own part, and nothing in it is a word of a later one. The case file joins the parts.
Frozen for S05, S11 and S12. A `Mark` is a moment the player's own road has passed: an op that was revealed to him, or flags that his answers made
true. Threads, seals and endings open by marks and by nothing else. The engine types hold words that already stood on his screen, never a flag, a meter,
a result or an option he did not choose.

Done when:
- [JVM] EndingTableTest, StoryTablesTest: one road, one ending; a table with a hole or an overlap names no ending; every table returns from its own JSON; an absent field
  takes no room

## P72.02 [U] :script:model :engine: A target that stands on several grounds

Depends on: P72.01, S02's `SetOf`. Builder: lead.

Files:
- `script/model/src/main/kotlin/studio/script/model/ir/Grounds.kt`
- `engine/src/main/kotlin/studio/engine/vm/GroundsMatch.kt`
- `engine/src/test/kotlin/studio/engine/vm/GroundsTest.kt`

A declaration, never a submission. A ground is held by any one of its papers. The player submits a `SetOf`. `Grounds(legs)` accepts it when every ground is
held and every paper holds some ground: two papers for one ground are welcome, a paper for none is not. `Grounds(legs, lacking = n)` accepts when ground
`n` is the first, in the writer's order, that nothing holds; a paper that does not belong is not mentioned while a ground is missing. `Grounds(emptyList())` takes whatever he lays: a sealed
case needs it. One paper may hold two grounds. A single paper may arrive bare instead of in a set of one. It may stand inside `Against`, when he also chooses the sentence.

Contract:
```kotlin
data class Grounds(val legs: List<SetOf>, val lacking: Int? = null) : Target
```

Done when:
- [JVM] GroundsTest: all 64 subsets of six papers against three grounds give exactly the sets a second, slower rule gives; order never matters; a message matches by
  its fragment inside a set; a declaration submitted as an answer is refused; the bytes of the practice packs do not change

## P72.03 [U] :script:compiler: The writer's grounds, bound

Depends on: P72.02, S01's target heads. Builder: A.

Files:
- `script/compiler/src/main/kotlin/studio/script/compiler/bind/GroundsBinding.kt`
- `script/compiler/src/main/kotlin/studio/script/compiler/check/CaseRules.kt`
- `script/compiler/src/test/kotlin/studio/script/compiler/bind/GroundsBindingTest.kt`

`grounds(pin(P03) | pin(P07), file(receipt))` in the targets of an option: commas part the grounds, `|` the papers that can hold one. `lacks(2)` on another option of the
same question means the right option's second ground. `grounds(*)` takes anything and is only allowed when sealed. Faults with file and line: more than eight papers in one case;
`lacks` beyond the last ground, or twice; a right option that is met by the same papers as another; a ground whose papers the player cannot hold on some road before the question
(from the pins, files and messages that stand unconditionally before it or behind a condition the question shares). The fault names the ground by its papers and the road by its condition.

Done when:
- [JVM] GroundsBindingTest: a good case, one with a chosen sentence, one sealed; seven bad ones, each with its one problem at its line; a script without a binding still plays as a list

## P72.04 [U] :engine: What may be laid, and laying it

Depends on: P72.02, S02's `ToolKinds`. Builder: B.

Files:
- `engine/src/main/kotlin/studio/engine/query/CaseBoard.kt`
- `engine/src/test/kotlin/studio/engine/query/CaseBoardTest.kt`

`Cases.board(frame)` gives the open question of kind `case`: the listener's name as the phone shows it, the sentences he may choose from, the papers he holds (exhibits first, in their
numbers) and the most that fit on the table, which is always eight. It never says how many it takes, not even through a size, a hint or a spoken label. `Cases.lay(owner, frame, sentence, papers, refused)` checks that every paper has been
revealed to him, that none lies twice, then submits. The list for the screen reader offers the labels of the options after three refusals, each one a real submission of papers he holds.

Contract:
```kotlin
object Cases { fun board(frame: SessionState): Board?; fun lay(owner: TitleSession, frame: SessionState, sentence: ClaimId?, papers: List<Target>, refused: (Weak) -> Unit): Boolean }
```

Done when:
- [JVM] CaseBoardTest: an unrevealed message, a pin that was not granted, a duplicate and a stale frame are refused without a trace in the journal; two boards that need two and four papers are equal in everything
  the screen can see; the list submits only what he holds

## P72.05 [U] :engine: One thing at a time

Depends on: P72.04. Builder: B.

Files:
- `engine/src/main/kotlin/studio/engine/query/WeakPoint.kt`
- `engine/src/test/kotlin/studio/engine/query/WeakPointTest.kt`

When no option answers, `Weak` says which one thing the listener takes up: `Missing` (a ground is empty; which one is not said, only that something is) or `Foreign(paper)`, the first laid paper that holds nothing. Missing comes
before foreign. A refusal is a miss as in every tool: it costs what the title says, it is in the journal, and the draft of the table survives a restart. After the same table was refused once, laying it again
says the same and costs nothing. Whoever takes away the foreign paper and lays the rest again has the case.

Done when:
- [JVM] WeakPointTest: over all subsets of six papers the named paper is always one that holds nothing; `Missing` carries no index and no count in any field or text; the same table twice costs once

## P72.06 [U] titles, :sim: A small title for this phase, and a robot that argues

Depends on: P72.03, S01's `MoveSource`. Builder: lead (title), A (robot).

Files:
- `titles/_fixtures/p72/**`
- `sim/src/main/kotlin/studio/sim/CaseMoves.kt`
- `sim/src/test/kotlin/studio/sim/CaseMovesTest.kt`

Four short episodes on four days, eleven pins, three cases (two grounds; three with alternatives; one sealed with a chosen sentence), one sealed guess that opens two days later, four promises of which one stays open on one road,
two people who leave a group, and an ending that depends on two flags. Dull names. It grows with this phase and holds nothing another phase needs. The robot lays right sets, sets that lack each ground, sets with a stranger, and all it holds.

Done when:
- [JVM] CaseMovesTest: from one board the robot's moves hold at least one of each kind and every move is legal
- [SIM] 2,000 seasons of the title: zero stuck states, zero faults, every option of every case entered

## P72.07 [U] :surfaces: The case on the table

Depends on: P72.04. Builder: C.

Files:
- `surfaces/src/main/kotlin/studio/surfaces/grounds/{CasePlugin,CaseTableState}.kt`
- `surfaces/src/main/kotlin/studio/surfaces/grounds/CaseTable.kt`
- `surfaces/src/test/kotlin/studio/surfaces/grounds/CaseTableStateTest.kt`

At the top the listener's face and the sentence in quotes, as it will be said. Under it the papers, laid like cards with a small overlap, newest on top, each with its name and its picture. The last card is empty and says what to do: tap, choose, or
go and fetch it: every message, row and file of the phone offers "lay it under" while a case waits, and the table comes back with the paper on it. A tap on a card opens it, a second control takes it away. One button says the sentence. While he thinks nothing
moves. When it holds, the papers close together under the sentence in 180 ms, the clip sounds once and the phone goes back to the conversation, where the reply is already being typed.

Done when:
- [JVM] CaseTableStateTest: a paper fetched from another app lands on the table it was fetched for and not on a later one; the table survives a restart of the process; two quick taps say the sentence once
- [SHOT] nothing laid, three laid, eight laid, two sentences to choose from

## P72.08 [U] :surfaces: The listener answers

Depends on: P72.05, P72.07. Builder: C.

Files:
- `surfaces/src/main/kotlin/studio/surfaces/grounds/Refusal.kt`
- `surfaces/src/test/kotlin/studio/surfaces/grounds/RefusalShotsTest.kt`
- `script/model/src/main/kotlin/studio/script/model/story/CaseWords.kt`

The refusal is the listener's line in his own bubble at the foot of the table, not a red field. `Foreign`: the paper slides out by a finger's width and stays, with the line beside it. `Missing`: the empty card comes forward. Everything else lies still, nothing is cleared. The screen
reader says the line, then the name of the paper. After the third refusal the writer's options stand as a list under the papers for every player, not only for the screen reader, without a word about the failed tries; choosing one lays its papers and the story goes on. With reduced motion the paper simply lies apart. Words come from the writer's option, else from the lexicon (`case.*`, three languages).

Done when:
- [JVM] CaseWordsTest: every key in three languages, none holds a digit or a word for a number
- [JVM] after the third refusal, and not before it, the options stand under the papers; choosing one goes on
- [SHOT] a foreign paper, a missing ground, the writer's own line, the options after the third refusal, font 1.5 in Hindi

## P72.09 [U] :script:compiler: Sealed questions

Depends on: P72.03, S02's tables and silent pills. Builder: A.

Files:
- `script/compiler/src/main/kotlin/studio/script/compiler/bind/SealBinding.kt`
- `script/compiler/src/main/kotlin/studio/script/compiler/check/SealRules.kt`
- `script/compiler/src/test/kotlin/studio/script/compiler/bind/SealBindingTest.kt`

In `book/case.toml`: `[[seal]]` with `id`, `at = "e1 · <question>"`, `opens = "e3 · <anchor>"` (one or several). The lowering puts a silent pill `seal.closed` behind the question and `seal.opened` before the anchor. It becomes `CaseTable.Seal`.
Refused: two options that differ before the opening in reply, pills, pins, meters, sound or in a flag that is read before the opening; an opening that lies before its question on some road; a road on which it never opens (a warning, with the road).
The question may be a list, a proof, or a whole case.

Done when:
- [JVM] SealBindingTest: a sealed choice and a sealed case; six faults with their lines; without the file the pack has the same bytes

Decided 31 December, after S07 broke it: a sealed question has no `deadline` and no `onTimeout`, for what the clock says is not his answer and the envelope would never be there. The record of a hearing counts as a reader: a line is struck or a paper put in after one option and not after another. A hearing whose last line stands in a branch closes behind
that branch too. What has too many roads to be proved is a warning and is never called fair.

## P72.10 [U] :engine: Nothing tells

Depends on: P72.09. Builder: B.

Files:
- `engine/src/main/kotlin/studio/engine/query/Envelopes.kt`
- `engine/src/test/kotlin/studio/engine/query/SealSilenceTest.kt`

`Envelope` for the case file and the conversation: closed with its day; opened with the label he chose and, for a case, the numbers of its exhibits. While it is closed no public query may tell right from wrong: misses, counters, hints, tried rows, haptics cues, statistics, the coach.
A sealed question takes one answer and never offers a retry.

Done when:
- [JVM] SealSilenceTest: two sessions, one right and one wrong, are walked step by step to the opening; every public property of `SessionState`, `Selectors` and `CaseFile` is equal but for his own words in his own answer; one step after the opening they differ

## P72.11 [U] :surfaces :apps:chat: The envelope

Depends on: P72.10. Builder: C.

Files:
- `surfaces/src/main/kotlin/studio/surfaces/grounds/Envelope.kt`
- `apps/chat/src/main/kotlin/studio/apps/chat/timeline/EnvelopeRow.kt`
- `surfaces/src/test/kotlin/studio/surfaces/grounds/EnvelopeShotsTest.kt`

Sealing: his sentence folds once, the flap goes down, the day is stamped on it. 600 ms, skippable by a tap, and the same three stills with reduced motion. Opening: a closed envelope stands in the conversation at the writer's place with its day on it, and the story waits for his finger. He opens it.
Only his words lie in it. No tick, no cross: the scene around it says whether he was right.

Done when:
- [SHOT] closing at 0, 200, 400 and 600 ms; closed in the conversation; opened; font 1.5; reduced motion
- [JVM] the story does not go on before he has opened it, and a screen reader opens it with one action

## P72.12 [U] :engine: The season as a book of chapters

Depends on: S02's `SessionStoryIndex`, `HistoryItem.op`. Builder: B.

Files:
- `engine/src/main/kotlin/studio/engine/casefile/Chapters.kt`
- `engine/src/main/kotlin/studio/engine/casefile/CaseFold.kt`
- `engine/src/test/kotlin/studio/engine/casefile/ChaptersTest.kt`

One chapter for each finished episode, replayed once and kept as long as the session, and one for the live episode cut at what is revealed. A chapter holds what the fold needs: rows with op, minute and place, pins with the row that brought them, answers with their prompt and chosen label, papers laid.
Days count from the first day of the story, exhibits in the order he received them over the season; both never change afterwards. A pack that is missing or that no longer fits leaves its chapter out and the rest stands.

Done when:
- [JVM] ChaptersTest: the live chapter of an episode, taken at its end, equals the chapter replayed the next day; numbers stay when a later episode grants more; a missing pack leaves a hole and no fault; six chapters cost under 200 ms on this computer

## P72.13 [U] :engine: People, days, exhibits, proved

Depends on: P72.12, P72.10. Builder: B.

Files:
- `engine/src/main/kotlin/studio/engine/casefile/CaseFiles.kt`
- `engine/src/test/kotlin/studio/engine/casefile/CaseFilesTest.kt`

`TitleSession.caseFile(frame)`: people he has met, under the name his phone shows today (a masked number stays masked); days with at most six moments each: found, proved, decided, sealed, opened; exhibits; what is proved: every question of kind proof, case or cross-examination that ended with a right answer, and every right paper that he laid down in a hearing (`exhibit`, `chain`), with the numbers
of the exhibits it stands on. A half-right or exhausted proof is not in it, and neither is a hint that it exists. A sealed answer is an envelope and nothing else.

Contract:
```kotlin
suspend fun TitleSession.caseFile(frame: SessionState): CaseFile
```

Done when:
- [JVM] CaseFilesTest: cut at every reveal of the fixture the file holds nothing from behind the cut (each word is searched in the rows revealed so far); an exhausted proof leaves no trace; an unknown number never shows its private name

## P72.14 [U] :script:compiler: What the story owes

Depends on: S01's tables. Builder: A.

Files:
- `script/compiler/src/main/kotlin/studio/script/compiler/bind/ThreadsReader.kt`
- `script/compiler/src/main/kotlin/studio/script/compiler/report/OpenThreads.kt`
- `script/compiler/src/test/kotlin/studio/script/compiler/bind/ThreadsReaderTest.kt`

`book/threads.toml`: `[[thread]]` with `id`, `made = "e1 · <anchor>"`, `kept = ["e4 · <anchor>", "flag KEY"]` and `words`, which must stand word for word in the script; without `words` the thread is the writer's alone and never enters a pack. The words stand in the pack of the episode that makes the promise, the mark that keeps it in the pack of the episode that keeps it. The report for the writer, one line a thread: made where, kept where, open on which roads, kept twice on
which road, kept before it was made, never made. It goes to `build/reports/threads/<title>.md` and is never packed.

Done when:
- [JVM] ThreadsReaderTest: a good file; the pack of the first episode holds no word of a later one; words that are not in the script; an anchor that is nowhere; kept twice on one road and not on another; the report byte for byte

## P72.15 [U] :engine :sim: Still open, and the proof of the whole file

Depends on: P72.13, P72.14. Builder: B (query), A (campaign).

Files:
- `engine/src/main/kotlin/studio/engine/casefile/OpenThings.kt`
- `sim/src/test/kotlin/studio/sim/CaseFileCampaignTest.kt`

Open: every promise made on his road and not kept, in the writer's words, oldest first; then optional questions he left lying that can still be answered. The campaign plays 2,000 seasons and compares the case file at each night with a second count that reads only journals and packs.

Done when:
- [SIM] CaseFileCampaignTest: at every night of 2,000 seasons proved facts equal the second count, none missing and none too many; no promise is kept twice; one line of the fold broken on purpose turns it red

## P72.16 [U] :apps:casefile: Tonight

Depends on: P72.13, S11's module. Builder: C.

Files:
- `apps/casefile/src/main/kotlin/studio/apps/casefile/{CaseFilePlugin,CaseFileState,Tonight}.kt`
- `apps/casefile/src/test/kotlin/studio/apps/casefile/CaseFileStateTest.kt`
- `apps/casefile/src/test/kotlin/studio/apps/casefile/TonightShotsTest.kt`
- `app/src/main/kotlin/studio/app/book3/P72Wiring.kt`

One page and not five tabs. On top what is open, at most three lines in the writer's words. Then today, then the days before, each a folded sheet with its number, its date and one line; the finger unfolds it. The strip of faces at the edge filters: a tap on a face leaves only the days with that person. Proved things carry a clip, sealed
ones their envelope, nothing carries a number of how many are missing. A title that lists no `casefile` app has none.

Done when:
- [JVM] CaseFileStateTest: unfolding, filtering and coming back keep the place; a new reveal adds a row without moving what he reads
- [SHOT] first evening, tenth evening, one face chosen, nothing open

## P72.17 [U] :apps:casefile: One exhibit, one fact, one person

Depends on: P72.16. Builder: C.

Files:
- `apps/casefile/src/main/kotlin/studio/apps/casefile/{ExhibitPage,FactPage}.kt`
- `apps/casefile/src/main/kotlin/studio/apps/casefile/CaseLinks.kt`
- `apps/casefile/src/test/kotlin/studio/apps/casefile/CasePagesTest.kt`

An exhibit: its number, its words, the day, from whom, what it has proved so far, and "where it came from", which opens the message or paper itself at its row. A fact: the question, his answer, the papers under it. A search over the whole file. 200 exhibits scroll inside the budget.

Done when:
- [JVM] CasePagesTest: from every exhibit of the fixture the link lands on the row that brought it; search finds a word in an exhibit, an answer and a promise; [SHOT] exhibit, fact, search; [DEV] 200 exhibits under the frame budget

## P72.18 [U] :engine: Previously, from his own road

Depends on: P72.13. Builder: B.

Files:
- `engine/src/main/kotlin/studio/engine/casefile/Previously.kt`
- `engine/src/test/kotlin/studio/engine/casefile/PreviouslyTest.kt`

How many moments: none under six hours, one after a day, three after a week, six after a month; the title may lower it. Which: the last thing he decided, then what is still open, then the newest proved fact, then the first meeting of somebody who is in tonight's rows, always at most one a day of the story, told in the order of the story. Each moment is a picture of what he saw: the question and
his answer as they stood there, with the photograph, clip or place of that row when it has one. A sealed answer appears closed. It never tells what he has not reached tonight.

Contract:
```kotlin
data class Scene(val day: Int, val answer: CaseFile.Answer?, val moment: CaseFile.Moment, val media: AssetId?)
fun CaseFile.previously(awayMs: Long): PersistentList<Scene>
```

Done when:
- [JVM] PreviouslyTest: 23 hours, a day, a week, a month; a season with one decision gives one moment and not one said six ways; [SIM] over 2,000 seasons after 30 virtual days every scene is found in that player's journal

## P72.19 [U] :ui:phone: Previously, on the lock

Depends on: P72.18. Builder: C.

Files:
- `ui/phone/src/main/kotlin/studio/ui/phone/lock/Previously.kt`
- `ui/phone/src/main/kotlin/studio/ui/phone/lock/PreviouslyState.kt`
- `ui/phone/src/test/kotlin/studio/ui/phone/lock/PreviouslyShotsTest.kt`

When he comes back the phone lies there with its lock and one quiet line, "Previously". A tap or a swipe turns the moments like cards, his bubble as his bubble, the picture behind it; the last card is the lock itself with what is new. He can leave at any card by unlocking, and it does not come again tonight. Nothing plays by itself, no voice reads it out unless the screen reader is on.

Done when:
- [JVM] unlocking at any card resumes exactly where he was; it stands once for one return; [SHOT] one, three and six moments, with and without a picture, font 1.5, reduced motion

## P72.20 [U] :script:compiler: Whom do you suspect tonight?

Depends on: S01's tables. Builder: A.

Files:
- `script/model/src/main/kotlin/studio/script/model/story/SuspectTable.kt`
- `script/compiler/src/main/kotlin/studio/script/compiler/bind/SuspectsReader.kt`
- `script/compiler/src/test/kotlin/studio/script/compiler/bind/SuspectsReaderTest.kt`

`book/suspects.toml` turns it on; without the file nothing changes and no byte moves. `ask` is the writer's question, `[[suspect]]` names a contact, from which mark he may be named, until which, and an optional flag. A person stands in the packs from the episode on in which he may first be named. Before the last lock of every episode but the finale the compiler places an ordinary question: the people who may be named on this road tonight, and "nobody yet".
It gives no reply and changes nothing but the flag. Under two names it is not asked.

Done when:
- [JVM] SuspectsReaderTest: nobody is offered before the player has met him, on any road; without the file the bytes are equal; five faults with their lines

## P72.21 [U] :engine :surfaces: You said so on day four

Depends on: P72.20, P72.13. Builder: B (query), C (screen).

Files:
- `engine/src/main/kotlin/studio/engine/casefile/Suspicions.kt`
- `surfaces/src/main/kotlin/studio/surfaces/grounds/Nightly.kt`
- `surfaces/src/test/kotlin/studio/surfaces/grounds/NightlyShotsTest.kt`

The screen darkens for the night, the faces stand in one row, the question under them, "nobody yet" as large as they are. One tap, no second question, no thanks. The case file shows the nights as small faces beside their days. When the story opens its answer (`[[seal]]` may name `night`), he reads "you said so on day four" or, if he never did, nothing at all. The answer stays on the phone.

Done when:
- [JVM] the line stands only for the right name and gives the first day he said it; [SHOT] two, five and nine faces, a face without a picture, dark and light

## P72.22 [U] :engine: Who has left, and what a season weighs

Depends on: P72.12, S02's `World.start`. Builder: B.

Files:
- `engine/src/main/kotlin/studio/engine/world/SeasonFacts.kt`
- `engine/src/test/kotlin/studio/engine/SeasonFactsTest.kt`
- `engine/src/test/kotlin/studio/engine/SeasonWeightTest.kt`

The contract of P35.03, word for word: who is in each group, the last presence line, the name a number was given, which conversations exist. Derived at the end of an episode from what was revealed, never authored, never saved twice: the next episode starts from the facts of the last. Today every group forgets at night who left it. A season of 16 episodes with 300 flags, 200 pins and 500 answers stays under 6 KB for each finished
episode and under 48 KB for the save.

Done when:
- [JVM] SeasonFactsTest: who left on one road is gone the next morning on that road only; facts from replay equal the live ones on 200 seasons; [JVM] SeasonWeightTest: the sizes, printed; the test names the part that grew

## P72.23 [S] :sim: Whom the audience suspects

Depends on: P72.20 (the question), S05's `GroupCounts`. Builder: lead.

Files:
- `sim/src/main/kotlin/studio/sim/Beliefs.kt`
- `sim/src/test/kotlin/studio/sim/BeliefsTest.kt`

One line an evening on the writer's page of the title (`build/reports/sim/<title>/index.md`): how many answered the question of the night, and how many of
them named whom. It stands on S05's `GroupCounts`, so
there is no number over fewer than five players. There are no parts and no line that says "too few", so nothing can be found by subtraction. It runs today on
robots. On real players it runs as soon as S05's panel file keeps the number of the option he took that night, only with his yes; until then the question stays
on his phone.

Done when:
- [JVM] BeliefsTest: four answers show nothing, five show one line; an evening that too few answered is not named; whoever was never asked is not counted; a
  hundred robots give one line an evening and no line holds anything but the episode, the names and the counts

## P72.24 [U] The player's walk

Depends on: all before. Walker: A, who built no screen.

Files:
- `app/src/test/kotlin/studio/app/book3/P72WalkTest.kt`
- `docs/book3/phase-72-walk.md`

The fixture from the first lock to the last through the real screens, three times: a careful player, one who lays everything on every table, one with a screen reader who never drags. Then 30 virtual days away. What he felt and what he misread, one line each, before any fault is repaired.

Done when:
- [JVM] P72WalkTest: the three walks end in the worlds of their engine-only twins, hash for hash; the case file of one journal has the same people, days, exhibits and
  open threads in every language of the phone
- [DOC] the walk, with every finding closed or named as open

## P72.25 [S] The gate

Depends on: all before. Builder: lead.

Files:
- `docs/book3/phase-72-report.md`

Done when:
- [SIM] the exit gate, point by point, with its numbers, points 3 and 4 from `sim/src/test/kotlin/studio/sim/CaseFileCampaignTest.kt`
- [DOC] one page: what is there, what was measured, what is open and why
