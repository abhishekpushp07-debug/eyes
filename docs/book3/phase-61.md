# Phase 61 · Ledgers: who knows, who touched, who watched

**Goal.** Somebody says a sentence back to the player, and he goes cold: he gave those words to one person only. The story keeps count of who was
told, who had the thing and who was looking, and the player can use that count without ever being shown a table. The compiler uses the same count
to stop a script in which somebody acts on what he could not have known.

**After this phase**
- The player gives two people two wordings. When one comes back, he lays the sentence over his own messages until the words lie on each other, and names the leak.
- He sends something false on a way that is read, and sees who acts on it.
- The bag that holds a thing carries a label with signatures. Two lines do not meet. That is where it was put.
- A guard's book, a key register, a list of cameras: he marks the hour nobody signed for, and that is his answer.
- The writer writes one line for a fact and gets an error with file and line when somebody acts on it too early.

**Exit gate**
1. The fixture holds one leak, one planted thing and one unwatched hour. A solver that sees only what the ledgers show the player answers all three; with the
   ledgers taken away at least two answers stay possible for each.
2. The compiler catches three seeded "he could not have known" errors with their lines, and finds nothing on `mini`, on the fixtures and on the practice title.
3. A bait has two worlds: on the watched way somebody acts on it, on the other way nobody does, and each equals its engine-only twin.
4. 10,000 robot seasons of the fixture end with zero stuck states.
5. Every screen in dark and light, font 1.0 and 1.5, 360 dp, screen reader, reduced motion, no sound.

**Reads.** `CONTRACT.md` 2 to 6, `docs/book3/phase-53.md`, `docs/bindings.md`.

**Stands on.** `Readable`, `Reach`, `WatchTable`, `object Watch` (Phase 53); `[[log]]`, `FileContent.Log`, `Target.Time`, `Target.Message`, `Target.Line` (Book 1);
`EpisodePack.tables`, `SessionStoryIndex`, `ToolKinds`, `ContactTarget` (S02), `SeasonCheck`, `book/*.toml` (S01), `P61Wiring` (S11).

**Gives.** `Told`, `Label`, `Held`, `Unheld`, `LedgerTable` in `studio.script.model.story`; `object Ledgers` in `studio.engine.query`: `known(frame, who)`, `versions(frame, fact)`,
`label(frame, files, pin)`; `sharedWords(here, there)` in the model.

**Three decisions that carry the phase**
1. *One message, many rows.* The writer ties a fact to a message once. Who learned it follows from who could read that message: members, late scrollers, and the
   watcher behind the open account. So the leak may be the friend or the way she was written to, and the player has to think of both.
2. *Never a ledger on the screen.* Knowledge shows as the player's own messages, custody as the label on a bag, watching as a guard's book. Each is a thing the
   player reads anyway. The word "ledger", a count, a percentage or a coloured gap never appears.
3. *The paper and the truth cannot drift apart.* The rows on the paper are bound to the rows of the ledger, and the compiler compares them. A gap the player can see is a
   gap that is there.

**Who.** A the compiler, B the engine and the robot, C the screens and the fixture; the ring as in Phase 53.

## P61.01 [U] :script:model: Who was told, who had it, who looked

Depends on: P53.01

Files:
- `script/model/src/main/kotlin/studio/script/model/story/Ledger.kt`
- `script/model/src/test/kotlin/studio/script/model/story/LedgerTest.kt`

`Told` (one person came to know one fact, by which words, at which op, under which condition, on which thread, by which watch), `Held` (who had a thing or an eye on it, from when to when),
`gaps(thing)`, and the table of one episode under the name `ledger`. Two rows with the same `wording` mark carried the same words.

Done when:
- [JVM] LedgerTest: gaps between rows in any order, overlapping rows, an open end; the wire format stands word for word

## P61.02 [U] :script:model: What a pack may know

Depends on: P61.01

Files:
- `script/model/src/main/kotlin/studio/script/model/story/Ledger.kt`
- `script/model/src/test/kotlin/studio/script/model/story/LedgerTest.kt`

The table of an episode carries who was told (`Told`) and which paper hangs on which thing (`Label(pin, file)`), and nothing else. What a fact is about, whether it is true, who acts on it, who really had a thing and in which hour nobody was at the gate stay in the
writer's file and in the compiler's checks (`Held` is a type for those checks). Nobody who opens a pack reads that a message was a lie or which hour was empty.

Done when:
- [JVM] LedgerTest: the keys of a full table are exactly those that were weighed; an empty table; the way through a pack and back

## P61.03 [S] :script:compiler: The writer's file of facts and papers

Depends on: P61.02, P53.02

Files:
- `script/compiler/src/main/kotlin/studio/script/compiler/bind/LedgerReader.kt`
- `script/compiler/src/main/kotlin/studio/script/compiler/bind/BookWords.kt`
- `script/compiler/src/test/kotlin/studio/script/compiler/bind/LedgerReaderTest.kt`

Reads `book/ledger.toml`. One block tells a whole fact: `[[fact]]` with `id`, `is` (the writer's words), `false = true`, `told = [anchors]` and `acts = [anchors]`. A line that names nobody (narration) needs `[[told]]` with `to` or `[[acts]]` with `who`. **The paper is the ledger**: `[[paper]]` with
`file` (a log of the directory), `thing` or `place`, `who = "text"` or `"cell(n)"` or a fixed `by`, and either `until = "cell(n)"` or `covers = 60`; so no hour is typed twice and the paper cannot drift from the truth. `forged = [3]` names lines that lie; `[[held]]` and `[[watched]]` say what no paper shows.
Anchors as in `book/watch.toml`. Every fault names file and line.

Done when:
- [JVM] LedgerReaderTest: one good file with every kind; twelve bad ones, each with one problem at its line

## P61.04 [U] :script:compiler: One message, many rows

Depends on: P61.03, P53.05

Files:
- `script/compiler/src/main/kotlin/studio/script/compiler/check/LedgerLines.kt`
- `script/compiler/src/main/kotlin/studio/script/compiler/lower/LedgerLowering.kt`
- `script/compiler/src/test/kotlin/studio/script/compiler/lower/LedgerLoweringTest.kt`

A fact tied to a message makes one `Told` for everybody who could read it, in the world in which he could: members then, watchers with an open window (`watch` names the rule), late readers with `past` at the op at which their window
opens. The conditions of the branch, of the answer and of the window are joined; two that exclude each other make no row. The mark of a wording is a short hash of the folded words, so equal words are one version. An episode carries the
rows of the episodes before it as `BEFORE_EPISODE` and never one of a later episode. A later episode sees flags, not when they were set: a row whose condition can still change after its line, or whose answer leaves no flag of its own,
would say something untrue there and is left out.

Done when:
- [JVM] LedgerLoweringTest: four roads for one message; an excluded pair; carried rows; a season without the file keeps every pack byte for byte

## P61.05 [U] titles: The fixture: two wordings, one label, one empty hour

Depends on: P61.03

Files:
- `titles/_fixtures/p61/**`
- `script/compiler/src/test/kotlin/studio/script/compiler/BookFixturesTest.kt`

Three short episodes with one feeling each: *I told only you* (the leak: two friends, two times for one meeting, and a stranger who comes at one of them), *it was not there yesterday* (the planted thing: a glove in a bag whose label has two
lines that do not meet), *nobody was at the gate* (the unwatched hour: a night book with one round missing). Which friend got which wording is the player's choice, so the right answer differs from game to game. A wrong name costs something the
story shows.

Done when:
- [SIM] compiles with zero findings; 400 seasons, zero stuck; both leaks and both baits reached

## P61.06 [U] :script:compiler: He could not have known

Depends on: P61.04

Files:
- `script/compiler/src/main/kotlin/studio/script/compiler/check/KnowledgeCheck.kt`
- `script/compiler/src/test/kotlin/studio/script/compiler/check/KnowledgeCheckTest.kt`

For every `[[acts]]` and every quotation with a fact: is there, in every world in which that line is played, an earlier row that tells him? If not, `STORY_COULD_NOT_KNOW` at the line, with the shortest set of answers that leads there and the
nearest row that comes too late ("he is told at e2.story:41"). Learned face to face counts when he was present. A fact he set himself is known to him. The quotations are held by `WatcherQuoteCheck` (P53.06), which finds them without a row; this check reads the `[[acts]]`.

Done when:
- [JVM] KnowledgeCheckTest: told too late, told in the other branch, told on a way he does not read: three seeded errors with exact lines, and the repaired twin of each is clean

## P61.07 [U] :script:compiler: The label tells the truth

Depends on: P61.03

Files:
- `script/compiler/src/main/kotlin/studio/script/compiler/check/PaperLines.kt`
- `script/compiler/src/main/kotlin/studio/script/compiler/check/CustodyCheck.kt`
- `script/compiler/src/test/kotlin/studio/script/compiler/check/CustodyCheckTest.kt`

Turns the lines of a paper into `Held` rows: the day comes from the file, an hour that goes backwards is the next day, a name must be somebody in the cast. A forged line makes no row. A question answered by a stretch of time over such a paper must meet exactly one gap of the ledger, and the paper must show it to somebody who reads it: the two
lines at its ends are neighbours. A forged line names in `against` the lines of the script that give it away, and the player has seen one of them in every world in which the question is asked. Two people who hold one thing at one time are `STORY_HELD_TWICE`.

Done when:
- [JVM] CustodyCheckTest: a night that passes midnight, two gaps for one question, a gap no line shows, a forged line without its counterpart, a thing held twice

## P61.08 [U] :script:compiler: A leak that can be found

Depends on: P61.04

Files:
- `script/compiler/src/main/kotlin/studio/script/compiler/bind/PersonTarget.kt` and its line in `TargetHeads`
- `script/compiler/src/main/kotlin/studio/script/compiler/check/FairLeak.kt`
- `script/compiler/src/test/kotlin/studio/script/compiler/check/FairLeakTest.kt`

A row `[[leak]]` in `book/ledger.toml` names a question with tool `leak`, the lines that came back (`came`, one for each world) and a fact. In every world that reaches it one of the lines has been said, the player has sent at least two versions of that fact, the sentence that came back shares a run of words with
exactly one of them which no other version has, that version went to one place only, and it reached the person who said it by a road the ledger knows, a scene in `[[told]]` included. `STORY_LEAK_UNFAIR` otherwise, with the world. The options are the player's messages or people.

Done when:
- [JVM] FairLeakTest: one version only, both versions fit, neither fits, a road that does not exist, and a fair one in both worlds

## P61.09 [U] :engine: Who knows what, at this second of the game

Depends on: P61.02, P53.09

Files:
- `engine/src/main/kotlin/studio/engine/query/Ledgers.kt`
- `engine/src/main/kotlin/studio/engine/query/LedgerRows.kt`
- `engine/src/test/kotlin/studio/engine/query/LedgersTest.kt`

A row counts when its op is revealed, its answer was given and its flags hold; what nobody wrote stands in the book as `[[told]]`. `known(frame, who)` is what other crews and tools may ask; it is never drawn as it is. A row by a watch (`watch != null`) is marked, so
that a screen cannot show the player a reader he has not found out.

Contract:
```kotlin
public object Ledgers { public fun known(frame: SessionState, who: ContactId): PersistentList<Knows> }
```

Done when:
- [JVM] LedgersTest: before, at and after the op; the answer not given; a restore; an unrevealed row changes nothing; 20,000 items without a longer call

## P61.10 [U] :engine: My own sentences, laid beside each other

Depends on: P61.09

Files:
- `engine/src/main/kotlin/studio/engine/query/Ledger.kt`
- `script/model/src/main/kotlin/studio/script/model/story/SharedWords.kt`
- `script/model/src/test/kotlin/studio/script/model/story/SharedWordsTest.kt`

`versions(frame, fact)`: the player's own revealed messages that carried the fact, each with its thread, minute and words, and `sharedWords(came, version)` in the model, because the check of P61.08 asks the same: the runs of words both have, as ranges in both texts, longest first, single everyday words left out. Folding as in
the search (case, Devanagari marks, punctuation, digits written as words are not joined). Nothing says which version fits best.

Done when:
- [JVM] SharedWordsTest, LedgersTest: Hinglish, Hindi, English, emoji, equal texts, no common word; ranges always cut at whole words; 1,000 random pairs keep both directions equal

## P61.11 [U] :engine: The paper that hangs on it

Depends on: P61.02, P61.09

Files:
- `engine/src/main/kotlin/studio/engine/query/Ledgers.kt`
- `engine/src/test/kotlin/studio/engine/query/LedgerLabelTest.kt`

`label(frame, files, pin)`: the file that is the label of a kept thing, once the player holds the thing and can open the paper, else null. The rows of a label are the rows of that file as they are written, forged ones included. The engine has no second reading of a
register and no idea of a gap: it shows what is written, the player sees what is not.

Done when:
- [JVM] LedgerLabelTest: no thing, no paper yet, both; a paper of another season

## P61.12 [S] :script:compiler: The writer's file stays on his desk

Depends on: P61.03, P61.04

Files:
- `script/compiler/src/main/kotlin/studio/script/compiler/check/LedgerSecrets.kt`
- `script/compiler/src/test/kotlin/studio/script/compiler/check/LedgerSecretsTest.kt`

What a fact is (`is` in `book/ledger.toml`) must not be found in a release, except where the script itself says it: one line in `SpoilerScan`, which reads every pack and passes over anything shorter than 24 letters. The test takes the packs of the fixture apart and looks for the words and for the keys that only the studio needs: `forged`, `covers`, `against`, `acts`, `held`, `false`.

Done when:
- [JVM] LedgerSecretsTest: the fixture's packs hold none; a pack into which the words of a fact were put on purpose is refused

## P61.13 [U] :engine: The leak as an answer

Depends on: P61.10, P61.08, S02's `ToolKinds`

Files:
- `engine/src/main/kotlin/studio/engine/query/LeakAnswer.kt`
- `engine/src/test/kotlin/studio/engine/query/LeakAnswerTest.kt`
- `sim/src/test/kotlin/studio/sim/LeakMovesTest.kt`

Tool `leak`: takes one of the player's own versions (`Target.Message`) or a person (`Target.Contact`), roams, so the player may leave the question, read the chats again and come back. Laying the strip over a message is free and is not journaled; only the name he gives counts. The robot knows
every version and every person as a move. The five places of a new tool are covered by one test.

Done when:
- [JVM] LeakAnswerTest: good, foreign, unrevealed target; [SIM] LeakMovesTest: each version named once

## P61.14 [U] :engine: An empty hour as an answer

Depends on: P61.11

Files:
- `engine/src/main/kotlin/studio/engine/query/GapAnswer.kt`
- `engine/src/test/kotlin/studio/engine/query/GapAnswerTest.kt`
- `sim/src/test/kotlin/studio/sim/GapMovesTest.kt`

Two lines of a paper that stand under each other are an answer: the stretch between them (`Target.Time` over a label or a register). A pair that is no answer is a miss on the spot and never reaches the journal; the robot takes every pair the question knows, not only the right one, and its deliberate miss stands for the rest. A paper that crosses midnight keeps the later hour later.

Done when:
- [JVM] GapAnswerTest: neighbours, across midnight, a pair that is not neighbouring is refused; [SIM] GapMovesTest: every pair of both papers leads to its own answer or to a miss, in every world

## P61.15 [U] :sim: Solvable, and only from the ledger

Depends on: P61.05, P61.13, P61.14

Files:
- `sim/src/test/kotlin/studio/sim/LedgerSolverTest.kt`

A solver gets nothing but what `versions` returns, the rows of the two papers as they are written, the messages with their minutes, and the sentence that came back. It answers the leak, the planted thing and the empty hour in every world. Then the papers and versions are taken away and the solver counts how many answers are still possible: at least two each. Then both
baits against their twins, and 10,000 seasons, in parts that each take about a minute.

Done when:
- [SIM] LedgerSolverTest: 3 of 3 in all worlds; at least 2 left without; twins equal; zero stuck

## P61.16 [U] :surfaces: The strip and my own sentences

Depends on: P61.10, P61.13

Files:
- `surfaces/src/main/kotlin/studio/surfaces/leak/` (LeakPlugin, LeakState, LeakSheet, StripBoard, StripTravel)
- `surfaces/src/test/kotlin/studio/surfaces/leak/LeakStateTest.kt`
- `surfaces/src/test/kotlin/studio/surfaces/leak/LeakSheetTest.kt`

On top the sentence that came back, as a strip, with who said it. Under it the player's own messages about the same thing, drawn as his bubbles are drawn, each with name and minute. He pulls the strip over one, or taps it: the strip lies on it, and the words both have come to full ink while the others go pale.
He can try as often as he likes. One button under the message on which the strip lies: "These are my words." Nothing says that a fit is right or how good it is. Reduced motion: the strip is there at once. Screen reader: the message, then "in both:" and the words.

Done when:
- [JVM] LeakStateTest: lay, lift, name, leave and come back, restore; [SHOT] two and three versions, long text, font 1.5

## P61.17 [U] :surfaces: The name behind the words

Depends on: P61.16

Files:
- `surfaces/src/main/kotlin/studio/surfaces/leak/LeakPeople.kt`
- `surfaces/src/test/kotlin/studio/surfaces/leak/LeakPeopleTest.kt`

When the question asks for a person: the faces the player knows, in the order of the contact list, those he told and those he did not. No order by suspicion. The strip stays on the message while he chooses, so that he can see on what he builds. A wrong name is an answer like any other.

Done when:
- [JVM] LeakPeopleTest: order, unknown people absent, nothing marks who was told; [SHOT] five and twelve faces

## P61.18 [U] :apps:evidence: The label on the bag

Depends on: P61.11, P61.14

Files:
- `apps/evidence/src/main/kotlin/studio/apps/evidence/custody/CustodyLabel.kt`, with LabelState and Scrawl beside it
- `engine/src/main/kotlin/studio/engine/query/LabelPage.kt`
- `engine/src/test/kotlin/studio/engine/query/LabelPageTest.kt`
- `script/compiler/src/main/kotlin/studio/script/compiler/check/EarlierPapers.kt`, last week's paper
- `sim/src/test/kotlin/studio/sim/LastWeeksPaperTest.kt`
- `apps/evidence/src/test/kotlin/studio/apps/evidence/CustodyLabelTest.kt`

The label is a log of the title's file directory that names its thing, so level 0 and the search know it already. A thing kept as evidence carries it as a printed form: "handed over by, taken by, day, minute", one ruled line for each hand, filled in as handwriting. It turns up under the thing in its detail when the first of its lines is known. While a question asks for it, the space between two lines can be pressed (48 dp, whatever the font).
Pressing between two lines sets the bracket of P67.10: it grows from the finger up and down, bites into the two lines with one tick each, and the two times stand beside it; no other mark is used for an empty stretch. No line is red, none is empty on purpose. A name the player has not met is a signature he cannot read yet.
The lines come from `Ledgers.page`: a whole cell that names a stranger holds no words, only a number that is the same wherever that stranger signed this page, so the name never reaches the label, neither drawn nor spoken, and the scrawl is known again. An option of the question does not say it either: it names the minute and the place.

Done when:
- [JVM] CustodyLabelTest: rows, press between, marks, semantics "between 06:10 and 09:40"; [SHOT] two, four, nine lines, font 1.5
- [SIM] LastWeeksPaperTest: a paper of the ledger has the same lines in the next episode and in none before, and a question there takes the right hour

## P61.19 [U] :apps:chat: I also wrote this to

Depends on: P61.10

Files:
- `apps/chat/src/main/kotlin/studio/apps/chat/live/AlsoTold.kt`
- `apps/chat/src/test/kotlin/studio/apps/chat/AlsoToldTest.kt`

In the information of the player's own message, under "delivered" and "read": "Also written to" with name and minute of his other messages about the same thing. A tap goes there. Only his own messages, only those he has sent, and never who else read them. So nobody has to keep his lies in his head, and nobody is told that they matter.

Done when:
- [JVM] AlsoToldTest: rows, jump, none for other people's messages, no row before the second is sent; [SHOT] the sheet with two rows

## P61.20 [U] :apps:files: The night book

Depends on: P61.14

Files:
- `apps/files/src/main/kotlin/studio/apps/files/log/NightBook.kt`
- `apps/files/src/test/kotlin/studio/apps/files/NightBookTest.kt`
- `ui/kit/src/main/kotlin/studio/ui/kit/components/PaperLines.kt`, with PaperBracket and Tick beside it (for the label of P61.18 too)
- `ui/testkit/src/main/kotlin/studio/ui/testkit/audit/ReadAloud.kt`, what the phone's own reader finds, with PaperLinesSpokenTest in the kit

A register that a person kept by hand (`[[log]]` with `form = "book"`): ruled page, one hand, the round, the initials, a page for each night, noon to noon, under each other so that the space over a page turn can be pressed too. The hour nobody walked is an ordinary distance between two lines, as it is in a real book: the page shows what was written and not what was not. Pressing between two lines sets the bracket of P67.10: it grows from the finger up and down, bites into the two lines with one tick each, and the two times stand beside it; no other mark is used for an empty stretch.
Lists of cameras keep the printed form.

Done when:
- [JVM] NightBookTest: the same rows and answers as the printed form; a question silences no line for the screen reader (PaperLinesSpokenTest); [SHOT] one night, two nights, font 1.5

## P61.21 [U] :sim: The bait, played

Depends on: P61.12, P61.15

Files:
- `sim/src/test/kotlin/studio/sim/BaitWorldsTest.kt`

The player knows that the way is read (the sign was shown), writes something false there, and somebody comes. The test plays the four worlds: true or false, watched or not, and compares who acts, with which words, and what the player can find out afterwards on his phone.

Done when:
- [SIM] BaitWorldsTest: one actor in one world, none in three; the sign was shown before the question in every watched world

## P61.22 [S] :script:compiler: The writer's page

Depends on: P61.04, P61.06

Files:
- `script/compiler/src/main/kotlin/studio/script/compiler/report/LedgerReport.kt`
- `script/compiler/src/test/kotlin/studio/script/compiler/report/LedgerReportTest.kt`

One page for a season: for each fact who learned it, by which line, on which road and in which worlds; who acts on it and how long before he learned it; for each thing its hands and its gaps; for each place its eyes. For the writer only: it is refused in a pack, and the spoiler scan knows the words of `book/ledger.toml`.

Done when:
- [JVM] LedgerReportTest: the fixture's page word for word; the scan finds the words of a fact in a pack into which they were put on purpose

## P61.23 [S] :surfaces: The words, and everybody can solve it

Depends on: P61.16 to P61.20

Files:
- the lexicon file of Phase 61 in `:script:model`, Hinglish, Hindi, English
- `app/src/main/kotlin/studio/app/book3/P61Wiring.kt`
- `app/src/test/kotlin/studio/app/book3/P61AuditTest.kt`

All strings in three languages, all kinds and entries wired, one audit over every new screen (targets, labels, contrast, font 1.5 and 2.0). The three puzzles are solved once with the screen reader's words alone.

Done when:
- [JVM] P61AuditTest; [SHOT] one sheet of all screens, looked at by the watcher

## P61.24 [U] :sim: The player's walk

Depends on: all before

Files:
- `docs/book3/phase-61-walk.md`
- `app/src/test/kotlin/studio/app/book3/P61WalkTest.kt`

Somebody who built none of it plays the three episodes from the first line, writes down when he understood each puzzle, by which thing on the phone, and where it felt like homework. Every point becomes a fault of its pocket or a line in the report.

Done when:
- [JVM] P61WalkTest: the walk through the real interface is recorded as a journal and replays to the same hash; [DEV] the same walk on a phone

## P61.25 [S] docs: Phase 61 gate

Depends on: P61.24

Files:
- `docs/book3/phase-61-report.md`
- `docs/bindings/ledger.md`

The five exit gates with their numbers, what is pending and for whom.

Done when:
- [DOC] every number in the report comes from a log that is named beside it
