# Phase 70 · Hearing and interrogation kit

**Goal.** An advocate's weapon is the order in which things are shown, an inspector's is the clock on a person in custody. Both are one
machine: a sitting under rules, with a record that writes itself. The second we build for: *you show the paper at the right moment and the
room goes quiet.*

**What the player feels.** He is not filling a form with evidence. He listens to a witness and watches every word go on the record, line by
line, in type that cannot be taken back. His papers lie under his thumb the whole time. Nothing ever says "now". Too early and the witness
explains the paper away; after she has said the sentence it kills, the same paper ends the room. That sentence stays in the record, under
his exhibit number, and he can read it again tomorrow.

**The ideas it stands on.**
1. *The record is the screen.* Not a chat and not a board: a page with numbered lines that types what is said. What he answers is a line of it.
2. *The table is always there, the moment is his.* Exhibit questions are windows (`optional`, `until`): one after the other with other
   outcomes for the same paper. The screen shows one table through all of them and never tells that a window opened.
3. *The bench gives reasons.* Two proofs of one voice are laid side by side and the bench says so; a proof chain is never refused with silence.
4. *Time belongs to somebody.* An objection lives in the breath between question and answer. The custody clock is a clock on the wall with a
   pencil mark on it, and for once it runs against the others.
5. *A mistake is a line, not a red cross.* Whatever he does is on the record in dry words. There is no score, no meter, no "3 of 5".

**After this phase** a story can hold a hearing or an interrogation: turns, exhibits shown from his own papers with the passage marked,
proof chains, objections against the clock, a plea chosen by signing one of several papers, a custody clock, a record in his files, and an
outcome with degrees. Without a binding the same script plays as ordinary questions (level 0).

**Exit gate.** (1) The fixture's hearing reaches four distinct outcomes, each by a road the robot finds. (2) A claim offered with two proofs of
one voice is refused, and the reason names both. (3) On every road of the robot the record and the journal agree: one mark for every answer,
in order, and one line for every spoken line. (4) No type that reaches the screen holds a result, a flag, a target of an option or a line not
yet revealed. (5) Every screen has a picture at 360 dp and tall, dark and light, font 1.0 and 1.5, and a road for a screen reader.

**Reads.** `survey/apps-surfaces.md` (cross, compare, files), `docs/bindings.md` "Targets", `docs/book3/hand/s14-ask.md`.

**Stands on.** `studio.surfaces.cross` (argument board, slots, roaming through `ArgumentLinks`), `Target.Against`, `InteractionView`,
`TitleSession.routeAnswer`, `ComparisonPaper`/`PaperSource`, `Presentation.TOOL`, `Resolution.OPTIONAL`, `deadline`/`onTimeout`. From S02:
`tables`, `SetOf`, `ToolKinds`, `Attempt.answer`. From S01: `TableSpec`, target heads, `MoveSource`. From S10: `TimePolicy`, `DeadlineState`.
From S13: a place or stills for the room. Book 2 `Heard` (P30.08) replaces our own reading of a spoken beat when it joins.

**Gives.** `Sitting`, `Sittings`, `SittingView`, `ChainVerdict`, `WrittenPaper`, `WrittenPapers` (frozen in P70.01; only optional fields may be added).

Tool kinds: `exhibit`, `chain`, `objection`, `plea`. Ring: whoever builds never checks. A engine, B compiler and robot, C screens, L lead.

---

## P70.01 [U] :script:model :engine: The shared types

Files: `script/model/src/main/kotlin/studio/script/model/story/{Clauses,Sittings}.kt`, `engine/src/main/kotlin/studio/engine/{paper/WrittenPaper,sitting/SittingView,sitting/ChainVerdict}.kt`, `script/model/src/test/kotlin/studio/script/model/story/{Clauses,Sittings}Test.kt`, `engine/src/test/kotlin/studio/engine/sitting/ChainVerdictTest.kt`

One table record per sitting: name, kind, first instruction and the one after the last, seats, moves, degrees, floors, custody, voices.

Done when:
- [JVM] SittingsTest, ClausesTest: a record comes back unchanged; what the writer left out is not written (a damaged table reads as absent: `StoryTableTest`)
- [JVM] ChainVerdictTest: two voices carry two; one voice twice is named with both places, before a missing proof is

## P70.02 [U] :engine: Whose voice is it

Depends on: P70.01

Files: `engine/src/main/kotlin/studio/engine/sitting/Voices.kt`, `engine/src/test/kotlin/studio/engine/sitting/VoicesTest.kt`

Every item has one voice. A message speaks with its sender; a pin with the declared voice, else with the sender of the revealed message it was
taken from; a line, a row and a file with the declared voice, else with the paper itself. Lines of one paper are one voice. **Never spoil:** an
unknown number is its own voice, whoever it is, until the story has shown the name (the rule of `sourceLabel`); the reason the bench gives uses
the visible name only. A `SetOf` or `Sequence` has the voices of its items, in order.

Contract:
```kotlin
internal class Voices(frame: SessionState, declared: Map<String, String>) { fun of(item: Target): String; fun label(voice: String): String? }
```

Done when:
- [JVM] VoicesTest: two messages of one person are one voice, also from a chat and a group; a pin cut from her message is hers too; two lines of one
  register are one; an unknown number and the same person under her name stay two until the reveal, and one after it; no label is ever a hidden name

## P70.03 [U] :engine: What is said is on the record

Depends on: P70.01

Files: `engine/src/main/kotlin/studio/engine/sitting/RecordLines.kt`, `engine/src/main/kotlin/studio/engine/sitting/RoomSpeech.kt`, `engine/src/test/kotlin/studio/engine/sitting/RecordLinesTest.kt`

The record is a projection of what is revealed between the sitting's first and last instruction. Every bubble is a line with its speaker. In a room
people speak in beats: a beat `Name: "words"` whose name is one of the seat's `names` is a line of that seat; the tail of the beat and every other
narration stay out, because a clerk writes what is said and not what is felt. Time goes to the margin and only where it changes. Nothing is
taken from the pack that is not revealed.

Contract:
```kotlin
internal fun recordLines(frame: SessionState, sitting: Sitting): PersistentList<RecordLine>   // seq, WrittenPaper.Line, mark
internal fun spoken(beat: String, seats: List<Sitting.Seat>): RoomSpeech?                       // P30.08 plugs in here
```

Done when:
- [JVM] RecordLinesTest: a bubble and a spoken beat become lines in order; narration, typing and presence do not; a frame before the last line does
  not know it; a sitting that has not begun has no line; a colon in ordinary prose is not a speaker

## P70.04 [U] :engine: What is done is on the record

Depends on: P70.03, S02 `Attempt.answer`

Files: `engine/src/main/kotlin/studio/engine/sitting/RecordMarks.kt`, `engine/src/test/kotlin/studio/engine/sitting/RecordMarksTest.kt`

Every answer of a move writes exactly one mark, where it happened: a question the player's words; an exhibit its number, its title, the passage and
the line it was put to; a chain its numbers together; an objection "Objection", and time that ran out "No objection"; a plea the paper's title. The
other side's papers (`Move.answers`) follow with their own number. Numbers run in the order of tendering, a paper shown twice keeps its number.
An option in `strikes` strikes the last line the other side said: it stays readable. Dry words through the lexicon, never a judgement: an answer the
writer calls wrong and one he calls right are written the same way.

Done when:
- [JVM] RecordMarksTest: one mark for every answer in order, also for a timeout; `D-1`, `P-1`, `D-2` in tendering order and `D-1` again for the same
  paper; the struck line is still there with `struck`; two options that differ only in result give equal marks

## P70.05 [U] :engine: Where the sitting stands

Depends on: P70.03, P70.04

Files: `engine/src/main/kotlin/studio/engine/sitting/SittingReader.kt`, `engine/src/main/kotlin/studio/engine/sitting/SittingView.kt`, `engine/src/test/kotlin/studio/engine/sitting/SittingReaderTest.kt`

One reader for one session. It reads the table once for each pack and gives the view of a frame: seats, who has the floor, who spoke last, record,
exhibits, the open move, custody. After the last instruction is revealed the outcome is the first degree whose condition holds on the flags
settled so far, and its words are the last line of the record. Between two sittings there is none. An exhibit window that opens or closes changes
`move` and nothing else, and the screen must not show it.

Contract:
```kotlin
public class SittingReader(session: TitleSession) { public fun view(frame: SessionState): SittingView? }
```

Done when:
- [JVM] SittingReaderTest: nothing before the first instruction; floor and speaker follow the reveal, not the machine ahead of it; the outcome appears
  with the last line and not before; the same frame gives the same view without reading the table again

## P70.06 [U] :engine: Laying a paper before the bench

Depends on: P70.02, P70.05, S02 `SetOf`

Files: `engine/src/main/kotlin/studio/engine/sitting/Tender.kt`, `engine/src/test/kotlin/studio/engine/sitting/TenderTest.kt`

The screen says "these items, against this line of the record". Without a line it is the last one the other side said: laying a paper down means
*now*. The reader finds the claim behind the line itself, so nothing on the screen can tell which lines matter. It checks that every item is held
or revealed, that the floor is his (else only an objection may interrupt), then a chain's voices, and only then submits through `routeAnswer`.
A refused chain is never journaled. A paper that answers nothing is a miss: the bench says "Go on", three times at most before the option list
is offered, as on the cross board.

Contract:
```kotlin
public sealed interface Tender { Sent; Refused(verdict: ChainVerdict); OutOfTurn(floor: ContactId); Unmoved }
public fun SittingReader.tender(frame: SessionState, items: List<Target>, line: Int? = null, send: (Input.Submit) -> Unit): Tender
```

Done when:
- [JVM] TenderTest: the same paper before and after the sentence reaches two different options; no line given takes the last one of the other side; two
  proofs of one voice are refused, name both, and leave the journal as it was; an item not yet revealed is never sent; a stale frame sends nothing

## P70.07 [S] :engine: The clock that runs against them

Depends on: P70.05

Files: `engine/src/main/kotlin/studio/engine/sitting/CustodyClock.kt`, `engine/src/test/kotlin/studio/engine/sitting/CustodyClockTest.kt`

Hours on a person are story time, from the revealed clock: `left` minutes until he must be let go or brought before the bench, never below zero.
It never runs in real time and never expires a question by itself; the writer's lines move it. At zero the record writes one line, once.

Done when:
- [JVM] CustodyClockTest: it follows the revealed clock and not the machine; midnight and a month's end count right; the line at zero comes once and
  survives a rebuild from the journal

## P70.08 [U] :script:model :script:compiler: Binding a sitting

Depends on: P70.01, P51.01, S01's registry of tables (P51.02)

Files: `script/model/src/main/kotlin/studio/script/model/story/Sittings.kt`, `script/compiler/src/main/kotlin/studio/script/compiler/bind/StoryTables.kt`, `script/compiler/src/test/kotlin/studio/script/compiler/SittingBindingTest.kt`, `docs/bindings/sittings.md`

A sitting is one row `[sittings.first]` in `eNN.bind.toml`. The type `Sitting` is the whole schema: S01's registry reads it, so there is no reader of our
own. The writer names lines (`from`, `until`, a floor, a move) and the first words of an option; the engine turns them into its numbers once for a pack
(`PlayedMove`). The example with every key is `docs/bindings/sittings.md`.

Changed while building: a seat has no `names`, the engine asks the cast (a name can say who hides behind a number); and the tool of a question is never set
behind the writer's back. A move that needs a table and has none is refused, with the two words to write (P70.10). A sitting changes no line, no order and
no outcome of the episode.

Done when:
- [JVM] SittingBindingTest: the example becomes the record the engine reads; the pack without its tables is byte for byte the pack of an episode without the
  row; an unknown line, contact or question is refused at its own line number, and all mistakes at once
- [JVM] BindingsReferenceTest: every key is explained to the writer

## P70.09 [U] :script:compiler: Any two of these

Depends on: P70.08, S02 `SetOf`, S15's way for `case` in `TargetBinding` (joined)

Files: `script/compiler/src/main/kotlin/studio/script/compiler/bind/ChainTargets.kt`, `script/compiler/src/main/kotlin/studio/script/compiler/bind/ChainBinding.kt`, `script/compiler/src/test/kotlin/studio/script/compiler/ChainTargetsTest.kt`, `script/compiler/src/test/kotlin/studio/script/compiler/ChainBindingTest.kt`

`chain(claim, 2, pin(P01), line(register, 4), message(nell, "I closed"))` says: any two of these with different voices carry the claim. It becomes
one `against(claim, set(..))` for every allowed pair (or triple), in a stable order, at most 60; a pair of one voice is left out. Two options whose
sets meet are an error, and so is a chain that no pair can carry.

A single `SetOf` with `enough = 2` would be shorter and is not enough: a finished episode keeps the file of a laid paper and not its line, so the record would
say less tomorrow than today. A pair is one number, kept exactly. `TargetBinding` hands the questions with `tool = "chain"` to `ChainTargets`, one line.

Done when:
- [JVM] PracticeHearingTest: "What carries it?" of the practice title is a chain in the compiled pack
- [JVM] ChainTargetsTest: three proofs, two of them of one voice, give two sets and not three; eight choose three (56) passes, nine choose three (84)
  is refused; a set in two options is `BIND_TARGET_SHARED`

## P70.10 [U] :script:compiler: A sitting that cannot be won, lost or left

Depends on: P70.08, P70.09

Files: `script/compiler/src/main/kotlin/studio/script/compiler/check/SittingCheck.kt`, `script/compiler/src/test/kotlin/studio/script/compiler/SittingCheckTest.kt`

Refused with a reason in plain words: a move outside its sitting; two sittings that overlap; an objection without a deadline or without an outcome for
letting it pass; a plea with fewer than two papers; a floor or an answer of somebody who has no seat; a last degree that has a condition, or one that
an earlier one always hides; a paper that is asked for and cannot be held on any road to that question. A warning, for the writer's eye: a chain
whose two voices are one person of the cast (true in the story, and the bench cannot know it yet).

Decided while building: "on any road" was too little (AUDIT-5, writer-5). Every road that leads to a question with papers has to bring a right one, else the writer
hears of the shortest road without, once for each question: an error when the story waits there and nothing else lets it go on, a warning when only the scene is
lost. Another right paper on that road is enough, and nobody misses a wrong one. A question of the room without papers goes back to the rule for every other question.

Done when:
- [JVM] SittingCheckTest: one small bound episode for each of these, each refused with its own code; the good one passes without a word

## P70.11 [U] titles: A small hearing, a smaller interrogation

Depends on: P70.08

Files: `titles/_fixtures/p70/{title,cast}.toml`, `titles/_fixtures/p70/seasons/s1/e1.story`, `e1.bind.toml`

Our own practice title, written for this phase, in dull names. Episode 1 is a hearing about a parcel: a witness, a tray of five papers, one window
before and one after the sentence, one chain of two voices, one objection, one plea of two papers. Four outcomes: struck, reduced, put off,
upheld. Episode 2 is an interrogation with a custody clock that runs out on the inspector. It must be good enough that a stranger wants to try
it again.

Done when:
- [SIM] `sim/src/test/kotlin/studio/sim/PracticeHearingTest.kt`: it compiles without a warning and level 0 (without bindings) plays to the end
- [SIM] `sim/src/test/kotlin/studio/sim/PracticeHearingTest.kt`: every option of every question is reached by some road

## P70.12 [U] :sim: The robot goes to the hearing

Depends on: P70.06, P70.11, S01 `MoveSource`

Files: `sim/src/main/kotlin/studio/sim/SittingMoves.kt`, `sim/src/test/kotlin/studio/sim/SittingSimTest.kt`

The robot lays every paper it holds, right and wrong, early and late, and lets objections pass. For every road the record is compared with the journal.

Done when:
- [SIM] SittingSimTest: all roads of Episode 1 are walked; the four outcomes are reached and no fifth; on every road one mark for every journaled answer,
  in order, and one line for every spoken line; the record rebuilt from the stored journal is equal, line by line

## P70.13 [U] :surfaces: The record page

Depends on: P70.03

Files: `surfaces/src/main/kotlin/studio/surfaces/hearing/RecordPage.kt`, `hearing/RecordType.kt`, `surfaces/src/test/kotlin/studio/surfaces/RecordPageShotsTest.kt`

A page of paper in the theme's colours: line numbers in the margin, the speaker as a small label, the words in the reading size, a mark as a stamp in
the margin, a struck line with one rule through it that stays readable. The newest line types itself at the pace the words were spoken, in the
draw phase only; tapping it finishes it. The page keeps the newest line in sight until the reader scrolls back, then it waits for him. Any
line can be taken as the one he answers; it keeps a held look. Two hundred lines scroll without a recomposition of the page.

Done when:
- [SHOT] first line, a full page with a stamp and a struck line, a held line, 360 dp and tall, dark and light, font 1.0 and 1.5
- [JVM] a typed line recomposes nothing but itself; scrolling back stops the following

## P70.14 [U] :surfaces: The room

Depends on: P70.05

Files: `surfaces/src/main/kotlin/studio/surfaces/hearing/Room.kt`, `hearing/RoomPlan.kt`, `surfaces/src/test/kotlin/studio/surfaces/RoomShotsTest.kt`

Above the page a strip of the room: the bench, the two sides, the witness, as seats seen from where he stands. Who speaks is lit, who has the floor
stands. A still or a place of Phase 68 lies behind it when the title has one; without it the seats are drawn, and that is a full look and not a
hole. In an interrogation it is one table with two chairs and the wall clock. It folds away when a paper is open or the font is large.

Done when:
- [SHOT] a hearing with four seats, an interrogation, both with and without a still, 360 dp at font 1.5
- [JVM] a screen reader hears the room as one sentence: who presides, who speaks, whose turn it is

## P70.15 [U] :surfaces: The table

Depends on: P70.06, P70.13

Files: `surfaces/src/main/kotlin/studio/surfaces/hearing/Table.kt`, `hearing/OpenPaper.kt`, `hearing/HearingPlugin.kt`, `surfaces/src/test/kotlin/studio/surfaces/TableTest.kt`

His papers lie at the lower edge, the last used on top, their headings showing. One pulls up to be read in full; a tap on a passage marks it with a
stroke of the marker, a second tap takes the stroke off. Laying it down is one movement upward or one button, never a confirmation: a hesitation is
his own. "All papers" opens the phone to fetch anything else (`ArgumentLinks`). The table looks the same whether a window is open or not.

Done when:
- [JVM] TableTest: the marked line is what is submitted; without a mark the whole paper is; a paper comes back to the table after a miss with its mark;
  the same picture is drawn with and without an open window
- [SHOT] table closed, a paper open with a mark, three papers fanned

## P70.16 [U] :surfaces: The room goes quiet

Depends on: P70.15

Files: `surfaces/src/main/kotlin/studio/surfaces/hearing/Hush.kt`, `surfaces/src/test/kotlin/studio/surfaces/HushTest.kt`, and for the ear
`media/src/main/kotlin/studio/media/audio/TitleSound.kt`. The wiring of P70.21 hands it in.

The paper slides over the rail and lands (180 ms, a dull knock, one haptic tick). Then nothing: the typing stops in the middle of its beat, the room's
sound sinks to nothing in 120 ms, no cursor blinks, for 1,200 ms. The stamp falls. Only then does the room answer. Every paper gets the same quiet,
the right one and the wrong one: silence must not tell. With reduced motion the paper is simply there and the quiet is 600 ms; without sound the
stopped cursor and the haptic carry it.

Done when:
- [JVM] HushTest in virtual time: nothing is revealed or typed for the whole quiet; right and wrong are the same to the frame; reduced motion moves nothing
- [JVM] `app/src/test/kotlin/studio/app/book3/RoomSoundTest.kt`: on the phone his paper knocks once, never when his sound is off, and the room answers all the same
- [JVM] `media/src/test/kotlin/studio/media/HushedPlaceTest.kt`: the bed sinks to nothing in 120 ms, nothing brings it back in the quiet, and it is as loud as before afterwards

## P70.17 [U] :surfaces: Links of a chain

Depends on: P70.15

Files: `surfaces/src/main/kotlin/studio/surfaces/hearing/ChainRow.kt`, `surfaces/src/test/kotlin/studio/surfaces/ChainRowTest.kt`

A claim that needs more than one proof shows its places side by side under the claim, joined. When two of them are one voice, the join between
them opens and the bench says so by name: "Both of these are Nell's word." Nothing says how many more would be enough beyond the places
themselves.

Done when:
- [JVM] ChainRowTest: the reason names the visible speaker, or "one hand" for an unknown one; taking one out closes the row; a screen reader hears it
- [SHOT] an empty chain, a full one, a refused one

## P70.18 [U] :surfaces: Between question and answer

Depends on: P70.13, S10 countdown

Files: `surfaces/src/main/kotlin/studio/surfaces/hearing/Objection.kt`, `surfaces/src/test/kotlin/studio/surfaces/ObjectionTest.kt`

The other side has asked and the witness draws breath: the next line of the record is already numbered, and its beginning warms up from the margin
towards the words. While it does, "Object" lies under the thumb. One touch and the breath stops; the bench asks for the ground, which is an ordinary
question without a clock. If the breath ends the answer is on the record. Never a number, never red. `Extended` breathes three times as long,
`Untimed` waits and offers "Let it pass".

Decided while building: the writer asks for it with `tool = "objection"`, one option to object and one silence (`docs/bindings/sittings.md`); anything else is
asked in words. The button never shows the writer's words, they give the ground away. It counts when the finger comes down, not before 600 ms of the breath,
and for 600 ms after the breath there is only wood where it lay: "All papers" is under its right end and leads out of the room. A word that the phone did not
take can be said again after a second. A question for which the director has no time waits, like `Untimed`.

Done when:
- [JVM] ObjectionTest in virtual time: a press in the last frame before the end counts, one on the exact end does not (S10's rule); a finger already on
  the glass for the first 600 ms does not; untimed never ends and offers the pass
- [SHOT] three moments of one breath, untimed, 360 dp at font 1.5

## P70.19 [U] :surfaces: The plea

Depends on: P70.15

Files: `surfaces/src/main/kotlin/studio/surfaces/hearing/Plea.kt`, `ui/phone/src/main/kotlin/studio/ui/phone/gesture/HoldToSign.kt`, `surfaces/src/test/kotlin/studio/surfaces/PleaTest.kt`

Two to four papers, each readable to its last line before it can be signed; the pen appears at the foot of the one he has read. Holding for 600 ms draws
the signature and settles it; letting go earlier draws nothing. The others are taken off the table, unread or not. A second road for whoever cannot
hold: press, then "Sign" and "Not yet".

Done when:
- [JVM] PleaTest: no paper can be signed before its end has been seen; letting go at 590 ms signs nothing; the press road gives the same input
- [SHOT] three papers side by side, one read to the end with the pen, font 1.5

## P70.20 [S] :surfaces: The clock on the wall

Depends on: P70.07, P70.14

Files: `surfaces/src/main/kotlin/studio/surfaces/hearing/WallClock.kt`, `surfaces/src/test/kotlin/studio/surfaces/WallClockTest.kt`

A plain clock on the wall of the room, with the story's time and a pencil mark at the hour he must go. The hands step when the story's clock does.
Tapping it says it in words.
This pocket also hangs it: `room` has had an empty place for it since P70.14 (`wall`), and `hearing` hands the clock in whenever the sitting has a
`custody`. So the room of P70.14, one table with two chairs and the wall clock, is complete only here.

Done when:
- [JVM] WallClockTest: the hands of 06:40 and 18:40, the mark on the right hour, the sentence of the screen reader; a sitting with a custody has the
  clock in its room, one without has none
- [SHOT] three hours left, eleven minutes left, over

## P70.21 [S] :app :surfaces: Wired, worded, coached

Depends on: P70.15 to P70.20, S11 wiring and lexicon files

Files: `app/src/main/kotlin/studio/app/book3/P70Wiring.kt`, `script/model/src/main/kotlin/studio/script/model/words/P70Words.kt`, `script/model/src/test/kotlin/studio/script/model/words/P70WordsTest.kt`

Four tool kinds, their words in Hinglish, Hindi and English, icons, one coach gesture for the table (pull a paper up) shown once and never again.

Decided while building (decision 94, second crew):
- **The room stays from its first word to its last.** It is a `ScenePlugin` (`ui/phone/plugin`), which the phone draws in place of its plain page of narration while
  `SittingReader` has a view. Before, its page stood only while a paper question was open, and the plain page of narration came back between two questions.
- **He may say something or lay a paper down, both at the same moment.** The writer's exhibit is a window (`optional`) and the next question blocks behind it; the engine offered
  only the blocking one, so no window could be answered in the app. `SessionState.window` is the tool that stays open beside the question. The room draws the question's own card
  between the record and his table and takes papers for the window.
- **What nobody says is not lost.** The plain page showed "She almost laughs."; the record leaves it out, for a clerk writes what is said. `SittingView.asides` keeps it, and the page
  shows it in pencil between the numbered lines, without a number: he saw it, the record did not.
- **All papers** lets him leave the room for his phone (`PhoneUiState.away`) and come back under its name. While they speak a paper goes back to the table with its mark, and the bench
  says whose turn it is or "Let that be said first."
- A tool that the story waits for in a scene that stays open by itself opens at once and cannot be put away, because no bar would bring it back. (Not run yet; see `resume/s14.md`.)

**Here is what you wrote first** (decision 156: one more check of the room, and no pocket of its own). Wants P70.12, S02's kept messages with their first words, P72.09.
Touches `Tender.kt`, `HisPapers.kt`, `HearingPlugin.kt`, `surfaces/src/test/kotlin/studio/surfaces/FirstWordsTest.kt`.
He kept her message. Later she changed it or took it down. In the hearing he lays down what he kept, and she sees both: what she wrote first, and what stands there now.
Ordered by the CTO on 30 December. Today the room answers "This is gone" to it, though the case table takes it.

- A kept message lies on his table with its first words, and under them in pencil the words of today, or that nothing stands there any more. Kept and never changed, it is one paper with one text.
- It is given as a piece that names its own row with the first words in it (not `Input.Submit(saved = true)`, which every tool that takes pieces refuses), so it is judged by what he kept. The same message fetched from the chat today is judged by what it says today.
- Both together are one voice (P70.06): her first words and her second are no two proofs.
- The record writes both down, the first words first. It never says who is right.

What is there already (read on 30 December): `argumentView(..).evidence` offers a kept message with its first words and its own row (`heldBefore`), and `ArgumentLinks` lets it pass. Four places turn it away or lose it:
- `PaperNames.says` knows only the words of today. A row he kept counts with the words he kept (`SessionState.held`). Without a row nothing changes.
- The record names a thing as it stood when it was laid down (`Answered.seq`): only words that had been changed *before* get their second half. What she writes afterwards changes no line of the record (`theRecordKeepsTheWordsHeLaidDown`).
- `HisPapers.fetchedAgain` and `stillSays` ask what the row says today. For a kept row they ask what he kept, or the paper comes back from a killed app with other words.
- The page of a saved message (`MountedPinDetail.kt`) offers only pins of the story. It needs the same button for the message he kept.

Left open by P70.13 to P70.16:
- `RoomSound` is driven by the phone since P70.16 came back: `roomSound()` in `P70Wiring.kt`, `ui.paper` and `TitleSound.hush`.
- The hint after a miss lies over the room: it belongs beside the page or on the edge of the table.

Done when:
- [JVM] P70WiringTest: the practice title is opened in the real app; the room is there from the first word to the last, two questions are answered with papers, one with words, and the
  journal is the engine's own
- [BUILD] `PluginWiringTest` lists the four kinds; a release build has no word of the fixture; `checkGenericity`, `mountCheck` pass
- [JVM] P70WordsTest: every key has its three languages and no word is longer than its button at 360 dp, font 1.5
- [JVM] first words, `surfaces/src/test/kotlin/studio/surfaces/FirstWordsTest.kt`: a message kept, then changed, then laid down: heard, with both texts on the page and in the record; the same for one taken down
- [JVM] first words, `surfaces/src/test/kotlin/studio/surfaces/FirstWordsTest.kt`: never kept, it is refused as before; kept and unchanged it counts as before, and once in a chain
- [JVM] first words, `surfaces/src/test/kotlin/studio/surfaces/FirstWordsTest.kt`: it is there again after settings, library, Back and a killed app; a reader hears "first" and "now" as two sentences
- [JVM] first words, `surfaces/src/test/kotlin/studio/surfaces/FirstWordsTest.kt`: the compiler lets a writer ask for the first words and refuses it where nobody can have kept them
- [SHOT] first words: 360 x 568 at letters 1.0 and 2.0

## P70.22 [U] :engine :apps:files: The record in the files

Depends on: P70.05, S06, S02 `History.papers`

Files: `engine/src/main/kotlin/studio/engine/paper/WrittenPapers.kt`, `engine/src/test/kotlin/studio/engine/paper/WrittenPapersTest.kt`, S02's two doors (`docs/book3/hand/s14-papers.patch`)

`WrittenPapers` for a session: this episode's papers at this frame, and those of finished episodes rebuilt by replay. The record can be opened from the
files at any time, also while the sitting runs, and its lines can be answers later.

Decided while building: a written paper is no `FileContent`. The directory is data of the title, and a paper out of play has no folder, no date and no gate there. The
files app (S06) lists `WrittenPapers.now` and `earlier` beside its folders and opens the record page. The key is the episode and the id together, for every evening can
have a `record.first`.

Done when:
- [JVM] WrittenPapersTest: the record two episodes later is equal line by line to the one he saw; an episode replayed from an old save without the new
  codes still gives a record, with the option's first paper in place of the exact one
- [JVM] `app/src/test/kotlin/studio/app/book3/RecordInFilesTest.kt`: in the real app the record is opened from the files while the sitting runs, and two episodes later

## P70.23 [S] The road without eyes, ears or a steady hand

Depends on: P70.13 to P70.21

Files: `surfaces/src/test/kotlin/studio/surfaces/HearingA11yTest.kt`

One whole sitting by screen reader, by switch and at font 1.5 on 360 dp: reading order, every action named, new lines announced politely and never over
the player's own reading, no action that needs a drag, a hold or a hurry.

Done when:
- [JVM] HearingA11yTest: the hearing is played to each of its four outcomes with semantics actions alone
- [DEV] once with TalkBack on a phone

## P70.24 [U] The player's walk

Files: `docs/book3/phase-70-walk.md`

Somebody who built none of it plays both episodes through the real interface and writes what he felt second by second, what he misread, and the three
things he would change. The faults go back to their pockets.

Done when:
- [SHOT] ten frames of the paper going down; every fault is closed or listed with its reason

## P70.25 [S] The gate

Files: `docs/book3/phase-70-report.md`

Done when:
- [BUILD] the exit gate above, each line with its number; detekt, ktlint, purity, genericity, mount and module checks on the joined branch
- [DOC] the page for the lawyer and the police officer who will read every sitting: what the kit lets happen, and what it cannot know
