# Phase 71 · Statement composer

**Goal.** The most serious thing a person does in these stories is write something down. Here he writes it himself: a statement sentence by
sentence, an answer in two words, a speech in an order of his own. The second we build for: *the pen stands over "I knew", and nobody helps him.*

**What the player feels.** The paper asks one line at a time. Under his thumb lie the sentences that could stand there, in pencil. He taps one and
it is written, in ink. If he takes it back, the line stays, struck out, and everybody who reads the paper will see it. When he wants to sign, the
paper says what is still missing, in the words of the officer and not of a form. He holds his thumb on the line until his name is written. Episodes
later somebody reads his own sentence out to him, word for word.

**The ideas it stands on.**
1. *One line at a time.* Not a box of sentence parts: a page that is written from top to bottom. Every line is a decision of its own.
2. *Leaving out is an answer.* "Leave this line out" stands beside the sentences, quietly. The game never remarks on it. The story may.
3. *Ink does not go away.* With a pen, a line taken back stays readable. The story can know that he wrote it and struck it.
4. *Two kinds of no.* What a paper needs to be a paper (a day, a name) the page refuses with a reason. What a person thinks of the content the
   story answers, in dialogue: the officer pushes the paper back, and it comes back with everything he wrote on it.
5. *Saying too much is easy.* A reply in two words shows the tempting third word like all others and warns of nothing.
6. *Silence is a point of a speech.* Each pause has a breath's length. Let it pass and the room answers the silence.
7. *His words are never made up.* A quotation shows the line he wrote or nothing. No later text is assembled around it.

**After this phase** a story can hold a statement written from the writer's sentences, with rules; a reply in a set number of words; a speech whose
points he puts in order against the clock, the room answering between them; the signed paper in the files and as a pin; and his own words quoted
episodes later. Without a binding the same script plays as ordinary questions (level 0).

**Exit gate.** (1) On the fixture a statement without a day is refused by the paper with its reason, one without the deed by the officer, and one that
keeps the rules is accepted. (2) A sentence composed in episode 1 stands word for word in episode 3, after two finished episodes, a save, a cold
start and a replay. (3) The compiler counts every composition, stops at 4,096, and proves that each reaches an answer and each answer has one.
(4) No type that reaches the screen holds a rule's tag, an option, a result or a flag. (5) The composer has pictures in Hinglish, Hindi and English
at 360 dp, font 1.0 and 1.5, dark and light, and a road for a screen reader.

**Reads.** `docs/book3/hand/s14-ask.md`, `engine/vm/{ResolveTool,ResolveCommit,Execution}.kt`, `engine/session/{History,ReplayCodes}.kt`,
`surfaces/card/HeavyChoice.kt`, `phase-70.md` for `WrittenPapers`.

**Stands on.** `Clause`, `ClauseRule`, `Statement`, `Clauses` (P70.01), `WrittenPaper(s)` (P70.01, P70.22), `Presentation.TOOL`, `Resolution.RETRY`,
`deadline`/`onTimeout`, `HeavyChoice` (hold to sign), `SurfaceStyle.Sheet`. From S02: `Target.Clauses`, `Attempt.answers`, replay codes, `writing` in
save 3, `FileContent.Written`. From S01: `TableSpec`, target heads, `MoveSource`. From S07: `PaperSheet`. From S10: the deadline's state.

**Gives.** Signed statements through `WrittenPapers`, with `Line.says` for the ledger of who knows what (61), the chronology (67) and the case file (72);
the table `speeches`; the table `quotes`.

Tool kinds: `statement`, `words`, `speech`. Ring as in Phase 70: A engine, B compiler and robot, C screens, L lead; whoever builds never checks.

---

## P71.01 [U] :engine: A paper being written

Depends on: P70.01

Files: `engine/src/main/kotlin/studio/engine/paper/Composition.kt`, `engine/src/test/kotlin/studio/engine/paper/CompositionTest.kt`

What he has written so far, as a value: the picked ids in the order of writing, `~id` for a line struck out. A *place* is one line of the paper: all
clauses of one slot, or one clause without a slot, in table order. Writing at a place that has ink on it strikes the old line when the statement is
written with a pen, unless it was the very last thing written (a pen can still be lifted); without a pen the old one is gone. A statement reads in
table order, and inside a place in the order of writing; a reply reads in the order of picking. The same clause written, struck and written again
stands there twice.

Contract:
```kotlin
public class Composition internal constructor(statement: Statement, picked: PersistentList<String>) {
    val places: ImmutableList<Place>; val lines: ImmutableList<WrittenPaper.Line>; val missing: ImmutableList<String>  // the reasons, in words
    fun write(clause: Int): Composition; fun takeBack(place: Int): Composition; internal fun answer(): Target.Clauses
}
```

Done when:
- [JVM] CompositionTest: two clauses of a slot shut each other out; pen strikes, pencil erases, the last line written is erased even with a pen; the
  statement keeps the table's order and the reply his own; every rule that fails gives its sentence and only those; an unknown id in a draft is dropped

## P71.02 [U] :engine: The page and the pen

Depends on: P71.01, S02 `Target.Clauses`

Files: `engine/src/main/kotlin/studio/engine/paper/StatementReader.kt`, `engine/src/test/kotlin/studio/engine/paper/StatementReaderTest.kt`

One reader for one session: the open statement or reply of a frame, with his half-written page. A paper that was pushed back (`RETRY`) opens with
everything he had written; what he changes now is struck, not erased. Signing checks the rules once more and submits through `routeAnswer`. The view has
the sentences and the printed form and nothing else: no `says`, no rule before it fails, no option.

Contract:
```kotlin
public class StatementReader(session: TitleSession) {
    public fun open(frame: SessionState): Writing?                        // ask, kind, form, composition, words
    public fun sign(frame: SessionState, composition: Composition, send: (Input.Submit) -> Unit): Signing   // Sent, Missing(reasons), Stale
}
```

Done when:
- [JVM] StatementReaderTest: a page that breaks a rule is not sent and leaves the journal as it was; the officer's refusal reopens the page with all
  its lines; a second tap on a signed page sends nothing; nothing in the public view carries a tag (looked up by reflection over its properties)

## P71.03 [U] :engine: Sent as he put it

Depends on: S02 `Attempt.answers`

Files: `engine/src/main/kotlin/studio/engine/vm/ComposedReply.kt`, `engine/src/test/kotlin/studio/engine/vm/ComposedReplyTest.kt`

The first line of the option's outcome is the player's bubble with the writer's example. After a composed reply that bubble carries his words, joined by
single spaces, with the closing sign of the example if it had one. Chat, search, quotation and history then know the right words without knowing why.
Only the first line, only in its own outcome, only for a reply.

A page pushed back twice for one reason meets the writer's next answer to it, and the last one again when he has no more: the officer may say something
else the second time and give up the third.

Done when:
- [JVM] ComposedReplyTest: the bubble holds his words in his order, live, after a cold start and in a finished episode; the same option chosen from
  the list keeps the writer's text; the second line of the outcome is untouched; three pages with one fault get his first, his second and again his second answer

## P71.04 [U] :engine: Signed

Depends on: P71.01, P70.22

Files: `engine/src/main/kotlin/studio/engine/paper/SignedStatements.kt`, `engine/src/test/kotlin/studio/engine/paper/SignedStatementsTest.kt`

An accepted statement is a `WrittenPaper`: head, his lines with the struck ones, foot, name and story time. A pushed back one is none. It exists from the
moment the signature is revealed and not from the moment the machine has it. `signedPapers(pack, world)` is what `History` calls for a finished episode.

Done when:
- [JVM] SignedStatementsTest: the paper of the live episode, of a restored one and of a replayed one are equal line by line, struck lines and minute
  included; two refused attempts and one accepted give one paper; an episode finished through the option list gives the paper of the option's example

## P71.05 [U] :engine: Nothing is lost

Depends on: P71.02, S02 replay codes and `writing`

Files: `engine/src/test/kotlin/studio/engine/paper/ComposedJournalTest.kt`, `engine/src/main/kotlin/studio/engine/paper/HalfWritten.kt`

The half-written page survives a call, a home press and a phone that kills the app: it is view state, positions in the clause table, dropped when the
question closes or the pack no longer has it. A finished episode keeps the composition through the new replay codes; an old journal reads as before.

Done when:
- [JVM] ComposedJournalTest: 500 seeded compositions go through save, load, compaction and history and come back the same; a journal of today keeps its
  bytes; a table that lost a clause gives the option's example and no crash

## P71.06 [U] :engine: A speech

Depends on: P70.03, S10 deadline

Files: `engine/src/main/kotlin/studio/engine/paper/SpeechReader.kt`, `engine/src/main/kotlin/studio/engine/paper/SpeechView.kt`, `script/model/src/main/kotlin/studio/script/model/story/Speeches.kt`, `engine/src/test/kotlin/studio/engine/paper/SpeechReaderTest.kt`

A speech is a run of ordinary questions, one for each breath. The options with the same label are the same point. The view gives his card: the points still
unsaid, those said in order, the silences, and whether the floor is his now or the room is answering. A point said once is not offered again. When it is
over the speech is a paper too, if the writer gave it a title: his own words as the room heard them, else the point, and an empty line for a silence.

Decided while building: his answer is his at once, the next breath only when the room has finished; the card shows no point before a question has offered it;
if the story takes the floor from him early, the card goes with the first line after the speech and not a moment sooner, for that would tell him.
A point the room pushes back (`RETRY`) has been said: it leaves the card and stands on the paper with the rest, and the breath is still his, also the last one. The minute
stands in the margin only where it changes, as in every record, so a line of the same minute as the one before has none.

Done when:
- [JVM] SpeechReaderTest: said points leave the card and keep their order; between two questions the floor is the room's; a silence stands in the order
  as a silence; the last breath closes the card; at level 0 the same journal plays the same speech

## P71.07 [U] :engine: Read out to him

Depends on: P71.04

Files: `engine/src/main/kotlin/studio/engine/paper/Quotes.kt`, `script/model/src/main/kotlin/studio/script/model/story/QuoteTable.kt`, `engine/src/test/kotlin/studio/engine/paper/QuotesTest.kt`

A revealed line of the story can carry a quotation: a paper of his and a tag. The reader finds the first unstruck line of that paper with the tag, else the
struck one marked as struck, else nothing at all; the story's own line stands either way. Papers of finished episodes are loaded once at the start of
the session, never while a row is drawn.

Contract:
```kotlin
public class Quotes(papers: WrittenPapers) { suspend fun prepare(frame: SessionState); fun at(frame: SessionState, seq: Int): Quoted? }  // paper, line, words, struck
```

A paper signed tonight is quoted from the row after its signature on: what he signs later never appears under a line he has already heard.

Done when:
- [JVM] QuotesTest: the sentence written in episode 1 stands in episode 3 letter by letter, for every one of the fixture's compositions; a road on which
  he left it out shows no quotation; a line not yet revealed has none

## P71.08 [U] :script:compiler: The clause table

Depends on: S01 `TableSpec`

Files: `script/compiler/src/main/kotlin/studio/script/compiler/bind/ClauseBinding.kt`, `script/compiler/src/test/kotlin/studio/script/compiler/ClauseBindingTest.kt`, `docs/book3/bind/statement.md`

```toml
[[statement]]
id = "first"     at = "Write it down."     kind = "statement"     pen = true
paper = { title = "Statement", by = "me", head = ["Taken at the desk"], foot = ["Read over and found right"] }
[[statement.clause]] id = "tuesday"   slot = "day"    text = "On Tuesday I had the key."          says = ["day"]
[[statement.clause]] id = "monday"    slot = "day"    text = "On Monday I had the key."           says = ["day", "monday"]
[[statement.clause]] id = "knew"                      text = "I knew the box was empty."          says = ["knew"]
[[statement.rule]]   needs = "day"    why = "A statement without a day is a letter. Which day was it?"
```

Texts are the writer's: the binding hands them through letter by letter, in every script. A reply takes `words = 2` and single words. The tool kind of the
question is set when the keyword did not. Nothing else of the episode changes.
An option's label is shown as what he did ("You sign"), so the page for writers warns against writing the reason of a refusal into it.

Decided while building: the block is `[statements.first]` with one row to a line, like every other table (`docs/bindings/statements.md`). A form names its question by
the line, `at`. A rule is one row with `needs`, `bars` or `apart = ["knew", "never"]`: each tag may stand there and the two together may not, and the page points at the line
of the pair he wrote last. Two papers of one evening have two ids. `words` is one number: a title has one language, so its table is the table of that language.

Done when:
- [JVM] ClauseBindingTest: the example lowers to the record of `ClausesTest`; operations are byte for byte those without the block; a second clause of
  one id, a rule for a tag nobody says, a missing `why`, more than 12 places, 6 sentences a place or 12 words of a reply are refused with their line

## P71.09 [U] :script:compiler: What an answer asks for

Depends on: P71.08, S01 heads, S02 `Target.Clauses`

Files: `script/compiler/src/main/kotlin/studio/script/compiler/bind/ClauseTargets.kt`, `script/compiler/src/test/kotlin/studio/script/compiler/ClauseTargetsTest.kt`

`targets = ["clauses(needs(knew), bars(monday), most(3))"]`; `needs(a, b)` is one of the two, two `needs` are both; `needs(~knew)` is "written and struck";
`clauses()` is anything else. A name may be a clause or a tag, a tag stands for its clauses. The first option that fits wins, as everywhere.
The compiler works out one valid page for the option and keeps it as the example.

Decided while building: a name that is a sentence and a tag at once is refused only when the two mean different sentences, so the row `knew` may say `knew`. A tag stands for its
retired sentences too, for a page that was signed before meets the same answer again. The example is the shortest page that no earlier answer takes.

Done when:
- [JVM] ClauseTargetsTest: each form above; the example matches its own option and not an earlier one; a name that is neither clause nor tag, and one
  that is both, are refused

## P71.10 [U] :script:compiler: Every page he could write

Depends on: P71.09

Files: `script/compiler/src/main/kotlin/studio/script/compiler/check/ClauseCheck.kt`, `script/compiler/src/main/kotlin/studio/script/compiler/check/Compositions.kt`, `script/compiler/src/test/kotlin/studio/script/compiler/ClauseCheckTest.kt`

All compositions that keep the rules are counted before they are built, and built once: for a statement one choice for each place or none, for a reply
every set of its words (at most twelve words, which are 4,095 sets), a struck line only where an answer asks about it. Above 4,096 the count is refused with the places that cost most.
A page that reaches no answer and an answer that no page reaches are errors, each with the shortest such page written out; so is a rule nothing can satisfy.

Decided while building: an answer that pushes the page back leaves it to the next one, for the page can come again. The answer of a silence needs no page. A form with too many
rows is told so first, and its answers are looked at when it is mended.

Done when:
- [JVM] ClauseCheckTest: the count of a table worked out by hand (three places of 3, 2, 1: 23 pages, the empty one left out); 4,096 passes and 4,097
  does not; the shortest page without an answer is the one a person finds; 4,096 pages against 8 options stay under 200 ms on this computer

## P71.11 [S] :script:compiler: Binding a speech

Depends on: P71.08

Files: `script/compiler/src/main/kotlin/studio/script/compiler/check/SpeechCheck.kt`, `script/compiler/src/test/kotlin/studio/script/compiler/SpeechBindingTest.kt`, `docs/bindings/speeches.md`

`[speeches.closing] name, breaths = ["Begin.", "And then?", "And last?"], paper?`: consecutive questions, the same labels in each, every one with a deadline and an
option for the silence. Refused: a gap with another question in it, a point that stands only once in the middle, no silence.

Decided while building: nothing has to be bound, for the table is read by its type; what is left is the check. "The same labels in each" was too strict: the
room may hand him a new point, so one can come late. Once on his card it stays in every later breath, and that finds the point in the middle and every slip of the
pen in one rule. Refused too: two breaths no road has both (the card counts them), one question in two speeches, a point that is the silence of another breath, two
papers of one name in an evening. The questions stay ordinary ones, no tool is set: whether a table opens `speech` by itself is for P71.19 to say.

Done when:
- [JVM] SpeechBindingTest: three breaths of four points lower to one record; each refusal once, with its line

## P71.12 [S] :script:compiler: Binding a quotation

Depends on: P71.08

Files: `script/compiler/src/main/kotlin/studio/script/compiler/check/QuotedBackCheck.kt`, `docs/bindings/quotes.md`, `script/compiler/src/test/kotlin/studio/script/compiler/QuoteBindingTest.kt`

`[quotes.page-one] at = 'message(kit, "Page one.")' paper = "form" says = "knew"`, the paper by the id its form has, one in a season. The season is checked as a whole: the paper is of an earlier point of the season,
the tag exists. If the line can be reached on a road without that sentence, the writer gets a warning with the road: his line will stand alone there.

Decided while building: a line he struck is a sentence too, for it is read out as struck. Both warnings use the walkers that are there, `Roads` for the sentence and
`Worlds` of S03 for the reader; the message shows the shortest page he can sign on that road. Who was not there when it was signed can have been shown the paper
later, and the studio cannot see that: a `[[fact]]` in the ledger with the id of the paper says so in its `told`. Without this way out a judge who reads from the
file would be a warning for ever. A quotation under a question is refused, no row of the story carries it.

Done when:
- [JVM] QuoteBindingTest: a paper of a later episode is refused; the warning names the branch; a line behind the right condition gives none
- [JVM] QuoteBindingTest: whoever quotes the paper and could not have seen it on some road (the season's ledger, S03) gives a warning with the road (HOLES G58, G59)

## P71.13 [U] titles: The key, the two words, the reading

Files: `titles/_fixtures/p71/{title,cast}.toml`, `titles/_fixtures/p71/seasons/s1/e{1,2,3}.story`, `.bind.toml`, `sim/src/test/kotlin/studio/sim/PracticeStatementTest.kt`

Not built yet: the title and its test stand in `docs/book3/wip/s14-p71.patch`, and the test has never been compiled.

Our own practice title in three short episodes. Episode 1: a statement at a desk about a borrowed key, seven places, a rule of the paper, one refusal by the
officer, one sentence that is worth striking. Episode 2: an answer in two words where the third gives a friend away, and a speech of four points in
three breaths with a silence in it. Episode 3: his sentence is read out to him, and what he struck, if he did.

Done when:
- [SIM] `sim/src/test/kotlin/studio/sim/PracticeStatementTest.kt`: all three compile without a warning and play at level 0
- [SIM] `sim/src/test/kotlin/studio/sim/PracticeStatementTest.kt`: every option is reached; the count of pages of the statement is printed and under 4,096

## P71.14 [U] :sim: The robot writes every page

Depends on: P71.10, P71.13, S01 `MoveSource`

Files: `sim/src/main/kotlin/studio/sim/ClauseMoves.kt`, `sim/src/test/kotlin/studio/sim/ClauseMovesTest.kt`

The robot takes the compiler's pages as moves, one for each different answer on its roads, and all of them once at the question itself. It also writes pages
the paper must refuse and expects the refusal.

Done when:
- [SIM] the three exits of the statement, both replies and all orders of the speech (4 x 3 x 2 and the silences) end without a fault; the road report has
  the number of pages written, refused and answered

## P71.15 [U] :surfaces: The page

Depends on: P71.01

Files: `surfaces/src/main/kotlin/studio/surfaces/statement/StatementPage.kt`, `surfaces/src/main/kotlin/studio/surfaces/statement/Ink.kt`, `surfaces/src/test/kotlin/studio/surfaces/StatementPageTest.kt`

A sheet with its printed head, ruled lines, his sentences in the hand of the player's typeface, struck lines struck by a pen and still readable. A line that is
written runs in from the left over 240 ms, drawn by clipping and never laid out again; with reduced motion it is there at once. The next open line
breathes a little; nothing else on the page moves. Long sentences in Devanagari break between words and keep the ruling.

Decided while building: the open line draws breath twice and then stands still, so a page that waits asks for no frames. What stood there when the page was laid
down is not written again. A place is as high before a line is written as after it, in every script and letter size, so nothing below it moves, and the open
line is brought back into sight when the slip grows over it. Read aloud, a line says what stands on it first and then what he struck. The signed page is drawn with P71.17.

Done when:
- [SHOT] StatementPageTest: empty, half, with a struck line, full; Latin and Devanagari letters; 360 dp and tall, dark and light, font 1.0 and 1.5
- [JVM] writing a line recomposes that line only; nothing is allocated while it runs

## P71.16 [U] :surfaces: The sentence under the thumb

Depends on: P71.15, P71.02

Files: `surfaces/src/main/kotlin/studio/surfaces/statement/PlaceChooser.kt`, `surfaces/src/main/kotlin/studio/surfaces/statement/StatementSurface.kt`, `surfaces/src/test/kotlin/studio/surfaces/PlaceChooserTest.kt`

Below the page, in reach of the thumb: the sentences for the line that is open, in pencil, in the writer's order, and "Leave this line out" in small type
under them. A tap writes, the page goes to the next line. A tap on a written line opens it again. No counter, no progress, no colour that judges.

Done when:
- [JVM] PlaceChooserTest: the whole fixture statement with taps alone and with a keyboard alone; at font 1.5 on 360 dp every sentence can be read in full
  before it is chosen; leaving the page and coming back finds it as it was

## P71.17 [U] :surfaces: Signing

Depends on: P71.16

Files: `surfaces/src/main/kotlin/studio/surfaces/statement/SignatureLine.kt`, `surfaces/src/test/kotlin/studio/surfaces/SignatureLineTest.kt`

He holds, and his name is written along the line for as long as he holds; letting go too early leaves a stroke that fades. Then the story's time is
stamped beside it and the page lies still for 1,200 ms before anybody speaks. If the paper refuses, its sentence is written into the margin at the place it
means, and that line opens. For a hand that cannot hold there is "Sign" and "Yes, sign", the road `HeavyChoice` already knows.

Done when:
- [JVM] SignatureLineTest: 599 ms do not sign and 600 do; two taps sign where holding is off; a refusal opens the line it means and is read out
- [SHOT] refused, half signed, signed

## P71.18 [U] :surfaces: Two words

Depends on: P71.02, P71.03

Files: `surfaces/src/main/kotlin/studio/surfaces/words/WordsSurface.kt`, `surfaces/src/test/kotlin/studio/surfaces/WordsSurfaceTest.kt`

The conversation stays in sight. Where the keyboard would be lie the words he could say, as large as he needs them; tapped words stand in the message field in
his order, a tap in the field takes one out. He sends with the button he always sends with. The third word can be tapped like the first and nothing warns
him. An empty field cannot be sent.

Done when:
- [JVM] WordsSurfaceTest: order of tapping is the order of the message; three words are sent where two were asked for; the bubble that appears is the
  field's text
- [SHOT] none, two and four words, three languages

## P71.19 [U] :surfaces: The card in his hand

Depends on: P71.06, S10

Files: `surfaces/src/main/kotlin/studio/surfaces/speech/SpeechSurface.kt`, `surfaces/src/test/kotlin/studio/surfaces/SpeechSurfaceTest.kt`

A card with his points in his own short words. A tap says one: it goes from the card and the room answers above it. The breath is the space between: the
light on the card falls slowly while the pause grows, without a number. Untimed players have "Say nothing". What is said cannot be put back.

Done when:
- [JVM] SpeechSurfaceTest: three breaths, one of them silence; a point said is gone; Extended waits three times as long and Untimed for ever
- [SHOT] first breath, the room answering, last breath

## P71.20 [S] :apps:files :apps:chat: Kept and read out

Depends on: P71.04, P71.07, S02 `FileContent.Written`, S07 `PaperSheet`

Files: `ui/phone/src/main/kotlin/studio/ui/phone/plugin/QuotedPaper.kt`, `ui/phone/src/test/kotlin/studio/ui/phone/QuotedPaperTest.kt`, the patches for `apps/files` and `apps/chat`

The signed paper lies in the files under its title and minute, reads like every other paper there and can be shown, pinned and compared; a pin of the writer's can
open it. Under the line that quotes him stands his sentence, set as a quotation with the paper's title and day. A tap opens the paper at that line.

Done when:
- [SHOT] QuotedPaperTest: a quotation of one line and of three, struck and not; the paper in the file list and open
- [JVM] a tap on the quotation opens that line
- [JVM] two episodes later and after an update that rewords the form, the pin opens the version he signed (HOLES G56)

## P71.21 [S] :engine: His own line as a proof

Depends on: P71.04

Files: `engine/src/main/kotlin/studio/engine/paper/WrittenLines.kt`, `engine/src/test/kotlin/studio/engine/paper/WrittenLinesTest.kt`

A line of a signed paper is a `Target.Line` of that paper, numbered by its clause and not by its place on the page, so `line(first, knew)` means the same
sentence on every road. In a hearing it is a paper like any other, and its voice is his own.

Done when:
- [JVM] WrittenLinesTest: the same clause has the same number on two different pages; a line he did not write cannot be tendered; the bench counts his
  statement and his message as one voice

## P71.22 [S] :app :surfaces: Wired, worded, coached

Files: `app/src/main/kotlin/studio/app/book3/P71Wiring.kt`, the lexicon file of the phase, `app/src/test/kotlin/studio/app/book3/P71WiringTest.kt`

The three tools in the registry with icon and coach line, all words in three languages, pen sound and touch from the existing cues, held back in silent mode.

Done when:
- [JVM] P71WiringTest: every tool kind of the phase opens its own surface; no key without its three languages; the coach line is shown once

## P71.23 [S] The road without eyes, ears or a steady hand

Files: `surfaces/src/test/kotlin/studio/surfaces/StatementA11yTest.kt`

Statement, reply and speech by screen reader, by switch and at font 1.5 on 360 dp. A struck line is read as "struck out" and then its words. Nothing needs a
hold, a drag or a hurry.

Done when:
- [JVM] StatementA11yTest: the whole of the fixture with semantics actions alone, in each of the three languages
- [DEV] once with TalkBack on a phone

## P71.24 [U] The player's walk

Files: `docs/book3/phase-71-walk.md`

Somebody who built none of it plays all three episodes through the real interface, once honest and once careful, and writes what he felt while the pen stood over
the sentence, what he misread, and the three things he would change. The faults go back to their pockets.

Done when:
- [SHOT] the page at six moments; every fault is closed or listed with its reason

## P71.25 [S] The gate

Files: `docs/book3/phase-71-report.md`

Done when:
- [BUILD] the exit gate above, each line with its number; detekt, ktlint, purity, genericity, mount and module checks on the joined branch
