# Phase 67 · Timeline: call records, sightings and the gap

**Goal.** The player lays a night out with his own hands and finds the minutes nobody can account for.

**The second.** He puts his finger on a bare stretch of a line. A bracket grows out of the finger, up and down, until it bites into the last
thing that vouches for her and the next one. Only then a number appears: 19 minutes. The tool never told him. It left a place empty and he touched it.

**After this phase**
- Time falls down the screen, like a chat and like an operator's list. Each person or phone is a thread. The thread is inked where something
  vouches for it, bare where nothing does, and it splits in two where two papers put one person in two places.
- What the player has kept drops onto its thread by itself: a message, a row of a register, a line of a paper, a clue with a time.
- An operator's call record is a paper he can read. Touch a cell and only rows with the same number, or the same tower, stay. Keep a row and it is on the line.
- A clock that runs fast is turned by hand. Its marks slide to where they belong and leave a ghost where the paper put them.
- The finished line prints as a paper with a source on every row. Phase 70 uses it.
- The writer is told where his own script puts one person in two places.

**Exit gate**
1. `titles/_fixtures/p67`: a silence of 19 minutes is found from seven kept things and settles the question that asks for it (`SIM`, `JVM`; through the
   real screens `SHOT`).
2. The writer's check finds two seeded clashes in a test script and nothing else (`JVM`).
3. A line of 300 facts lays out in 2 ms or less (`JVM`) and scrolls at the frame target on a mid-tier phone (`DEV`).
4. The same question can be answered with a screen reader, at font 1.5, with reduced motion and without a pinch (`JVM`, `SHOT`).
5. A title without a timeline table has no such tool, and its packs keep their hash (`JVM`).

**Reads.** `docs/book3/survey/apps-surfaces.md` (67, clock, log), `docs/bindings.md`, Book 2 `phase-32.md` P32.01 to P32.05, `phase-34.md` P34.01.

**Stands on.** `Target`, `LogRowTarget`, `FileContent.Log.Table`, `PlayerPin`, `RevealedWorld`, `Selectors.pins`, `ArgumentFiles`, `routeAnswer`, `SurfacePlugin`,
`AnswerMiss`, `LogScreen` of Book 1. From S02: `EpisodePack.tables`, `StoryTable`, `SpanTarget`, `SetOf`, `ToolKinds`, `rowPins`, `SessionStoryIndex`. From S01: `TableSpec`,
`book/*.toml`. From S14: `WrittenPaper`. The old `clock` tool stays as it is: it answers with a time on one paper. This one answers with a stretch of a life.

**Gives**, frozen: `LaneId`, `LaneFact`, `Gap`, `Clash`, `Way`, `gaps`, `clashes`, `lanes`, `Chronology` (P67.01), `TimelineTable` (P67.02), `Timelines` (P67.03).

**Rules of this phase**
- The true minute is what the source shows plus the offset. A clock that runs seven minutes fast has the offset -7.
- A fact vouches for the minutes it lasts. A message, a sighting or a row lasts none. A silence is what lies between, never before the first or after the last.
- Nothing on the screen says "gap", "clash" or "evidence 3 of 7". No red, no counter, no warning sign. Ink, no ink, two inks.
- A phone is not the hand that held it. A call record speaks for a phone's thread; only a voice, a face or a signature speaks for a person's.
- Only what is revealed and kept is on the line. A clock's error is known when the sentence that tells it has been read.

---

## P67.01 [U] :script:model: Lay facts on lanes and find the silences and the clashes

Depends on: nothing

Files:
- `script/model/src/main/kotlin/studio/script/model/story/Timeline.kt`
- `script/model/src/test/kotlin/studio/script/model/story/TimelineTest.kt`

The one rule everybody uses: compiler, engine, tool, hearing. A longer fact covers what lies inside it. A pair of places clashes when both hold the lane at
once, or in the same minute; a stated road asks for its minutes too; a road of zero joins two names of one spot; no stated road means nobody knows, and the
benefit of the doubt. Two names of one spot share all their roads. Sorting once and one sweep a lane. The list names, for each fact and each other spot, only the
closest earlier fact; to ask about one pair, give the function that pair alone (P67.05, P67.14, P67.18 and P67.19 must). Facts of one minute keep the order they were
given in: always the table's, so that row four of the paper is row four for everybody.

Done when:
- [JVM] TimelineTest: 19 minutes between 21:10 and 21:29; midnight; a long stay is not hidden by a short sighting inside it; a corrected clock brings out a
  clash; 300 random nights agree with a count minute by minute

## P67.02 [U] :script:model: The timeline table in the pack

Depends on: P67.01

Files:
- `script/model/src/main/kotlin/studio/script/model/story/TimelineTable.kt`
- `script/model/src/test/kotlin/studio/script/model/story/TimelineTableTest.kt`

`EpisodePack.tables["timeline"]`: lanes with a name (a cast contact, or an own name for a phone or a car), facts whose source is any target, clocks with their
offset and the operation that tells of it, roads, and the shortest silence worth showing (5 minutes unless the title says otherwise). The compiler resolves
everything into the episode, so the engine never asks a second place. A fact of an earlier episode is repeated only when its source is a clue that travels.
Reading bad data gives null and never throws. A table that is absent leaves pack and hash as they were.

Contract:
```kotlin
data class TimelineTable(val lanes: List<Lane>, val facts: List<Fact>, val clocks: List<Clock>, val ways: List<Way>, val shortest: Int = 5)
fun TimelineTable.Companion.read(tables: Map<String, JsonObject>): TimelineTable?
```

Done when:
- [JVM] TimelineTableTest: round trip of every field; an unknown lane, a negative length and an unknown clock give null; defaults are not encoded

## P67.03 [U] :engine: What the player has laid

Depends on: P67.02

Files:
- `engine/src/main/kotlin/studio/engine/query/Timelines.kt`
- `engine/src/main/kotlin/studio/engine/query/TimelineSources.kt`
- `engine/src/test/kotlin/studio/engine/night/TimelinesTest.kt`

One public object. It takes a session and one frame and gives the board: threads that have something on them, entries with their words, and the clocks
whose error has been read. An entry is a table fact whose source the player holds (clue, kept message, kept row, kept line), or a kept message with no table
fact: it goes on its sender's thread at its own minute, with no place. An unknown number stays unknown here too. Nothing unrevealed, no count of what is missing.

Contract:
```kotlin
class Timelines private constructor(table: TimelineTable, pack: EpisodePack) {
    fun board(session: TitleSession, frame: SessionState): Board
    class Entry(val source: Target, val text: String, val from: String, val clock: String?)
    class Board(val lanes: PersistentList<Lane>, val entries: PersistentList<Entry>, val clocks: PersistentList<Clock>) {
        fun facts(set: Set<String> = emptySet()): PersistentList<LaneFact>   // one for each entry, in the same order
        fun gaps(set: Set<String> = emptySet()): List<Gap>
        fun clashes(set: Set<String> = emptySet()): List<Clash>
    }
    companion object { fun of(pack: EpisodePack): Timelines? }               // null: this title keeps no timeline
}
```

Done when:
- [JVM] TimelinesTest: a fact whose source is revealed but not kept is absent, and appears when it is kept; a clock appears with the sentence that tells it and
  not one item earlier; the board of a rebuilt session equals the live one; a title with no table gives null

## P67.04 [S] :engine: Keep a row

Depends on: P67.03, S02's save 3

Files:
- `engine/src/main/kotlin/studio/engine/files/RowPins.kt`
- `engine/src/test/kotlin/studio/engine/RowPinsTest.kt`

A row of a register is kept and dropped as a line of a paper is today (`DocumentPins.kt`), under the same limit and with the same refusal of a paper that is not
revealed. Several rows can be kept in one act, all or none, so that a filtered call record goes to the line with one touch.

Done when:
- [JVM] RowPinsTest: keep, drop, keep again; a row of an unrevealed paper is refused; four rows at once count as four; the limit refuses all four together;
  an old save loads with none

## P67.05 [U] :script:compiler: Reading `book/timeline.toml`

Depends on: P67.02, S01's tables

Files:
- `script/compiler/src/main/kotlin/studio/script/compiler/book/TimelineBook.kt`
- `script/compiler/src/test/kotlin/studio/script/compiler/book/TimelineBookTest.kt`

`[[lane]] id, name` for what is not a person of the cast. `[[clock]] id, name, fast or slow, log or doc, learned = 'message(...)'`. `[[road]] from, to, minutes`.
`[[fact]] source, who, place, at, until or lasts, clock`. The time of a row or a message comes from the thing itself; writing it again is an error, because the
two could differ. Every message names the line and says what to write instead.

Done when:
- [JVM] TimelineBookTest: one good book gives the exact table; unknown lane, unknown place, `fast` with `slow`, an end before its start, a time on a row and an anchor
  that is not in the script, a second length for one road and a road from a place to itself are `BIND_TIMELINE_INVALID` at their line

## P67.06 [U] :script:compiler: An operator's call record

Depends on: P67.05

Files:
- `script/compiler/src/main/kotlin/studio/script/compiler/book/CallRecordBook.kt`
- `script/compiler/src/test/kotlin/studio/script/compiler/book/CallRecordBookTest.kt`

`[[calls]] id, of = lane, places = { "Tower 3" = "yard" }, rows = [{ time, way = "out", number, length = "4:32", tower }]`. It becomes an ordinary log
paper, so every reader that exists shows it, and one fact a row on the thread of the phone: it vouches for whole minutes only, never more than the paper states.
A missed call lasts none. Rows may cross midnight once.

Done when:
- [JVM] CallRecordBookTest: 60 rows give 60 log rows and 60 facts with the right minutes and places; 4:32 vouches for 4 minutes; a tower without a place
  has none; a row before the row above it and further back than ten hours is the next day

## P67.07 [U] :surfaces: The falling axis

Depends on: P67.01

Files:
- `surfaces/src/main/kotlin/studio/surfaces/timeline/LaneAxis.kt`
- `surfaces/src/test/kotlin/studio/surfaces/timeline/LaneAxisTest.kt`

Pure numbers. From a whole day on the screen to one minute the height of a finger. The minute under the fingers stays under them while they spread. Ticks change
from hours to quarters, five minutes and one minute, and never stand closer than a line of text at the reader's font size. Double tap goes one step in, at the
finger; two buttons do the same for hands that cannot pinch. The view stops at the first and the last fact with a finger's room.

Done when:
- [JVM] LaneAxisTest: the held minute moves less than half a pixel over 200 random pinches; at every zoom ticks are 24 dp or more apart; pan ends at both sides

## P67.08 [U] :surfaces: Threads: ink, no ink, two inks

Depends on: P67.07

Files:
- `surfaces/src/main/kotlin/studio/surfaces/timeline/Strands.kt`
- `surfaces/src/test/kotlin/studio/surfaces/timeline/StrandsTest.kt`

Turns facts into what is drawn: strokes, knots, bare stretches, splits, and the words beside them. Two facts that would touch on the screen share one knot with both
inside. A silence shorter than the table's shortest is bridged with a thin stroke. A split starts and ends where both hold the thread. Words give way when there is no
room and return when there is; they never overlap.

Done when:
- [JVM] StrandsTest: at three zooms no two words overlap; a silence of 19 minutes is bare at every zoom where it is 2 dp or more; 300 facts lay out in 2 ms or less
  (median of 50 after 50 warm rounds)

## P67.09 [U] :surfaces: Drawing the night

Depends on: P67.08

Files:
- `surfaces/src/main/kotlin/studio/surfaces/timeline/NightCanvas.kt`
- `surfaces/src/main/kotlin/studio/surfaces/timeline/NightStyle.kt`
- `surfaces/src/test/kotlin/studio/surfaces/timeline/NightShotsTest.kt`

One canvas, draw phase only: a pan or a pinch recomposes nothing. Names stay at the top. The date is written where midnight passes. New things fall from the top edge
to their minute, one after the other, 220 ms each and 600 ms for all together; with reduced motion they are there. Up to three threads stand side by side at
360 dp, more are chosen by their names.

Done when:
- [JVM] a pan of 60 frames recomposes nothing and allocates no text layout
- [SHOT] one thread, three threads, a split, midnight; 360 dp and tall, dark and light, font 1.0 and 1.5

## P67.10 [U] :surfaces: The finger in a silence

Depends on: P67.09

Files:
- `surfaces/src/main/kotlin/studio/surfaces/timeline/SilenceMark.kt`
- `surfaces/src/test/kotlin/studio/surfaces/timeline/SilenceMarkTest.kt`

A touch on a bare stretch starts the bracket at the finger in the next frame. It grows to both ends in 180 ms, bites with one short tick of the phone at each end, and the
length and both times appear. The finger may also be drawn from one end to the other. Lifting keeps the bracket; a touch elsewhere lets it go. A finger
that travels further than the touch slop before 120 ms is a scroll and opens nothing. With reduced motion the bracket is there at once.

Done when:
- [JVM] SilenceMarkTest: a touch anywhere in the silence gives the same ends; a scroll gives none; the numbers are the gap's; no touch on ink opens a bracket
- [SHOT] the bracket half grown and grown

## P67.11 [S] :surfaces: Touch a fact and read its paper

Depends on: P67.09

Files:
- `surfaces/src/main/kotlin/studio/surfaces/timeline/FactPeek.kt`
- `surfaces/src/test/kotlin/studio/surfaces/timeline/FactPeekTest.kt`

A touched knot shows what it is at the foot of the screen, in the words of the paper: its text, its time as printed, its place, where it was kept. Two knots can be held
at once, which is how two papers that disagree are shown together; a touch on a split holds both of its sides. A knot with several things in it opens as a short list.

Done when:
- [JVM] FactPeekTest: a split holds its two facts; a third touch lets the older one go; the peek shows the printed time and, only if they differ, the true one

## P67.12 [U] :surfaces: Turn the clock

Depends on: P67.09, P67.03

Files:
- `surfaces/src/main/kotlin/studio/surfaces/timeline/ClockChip.kt`
- `surfaces/src/test/kotlin/studio/surfaces/timeline/ClockChipTest.kt`

A clock whose error has been read stands above the threads as a small dial with the paper's name: "Gate register, 7 minutes fast". He holds the dial and turns it as he
slides a lane of the camera wall: the marks of that paper move under his finger with the minutes beside it, the silence opens as he turns, and it comes to rest only at the
two times he has read, the printed and the told, leaving a pale tick where the paper put them; plus, minus and a double tap do the same. The sentence that told him is one
touch away. A clock that is wrong and has not been turned says so only when an answer misses because of it.

Done when:
- [JVM] ClockChipTest: seven minutes fast moves 21:07 to 21:00 and leaves the ghost at 21:07; only that paper's marks move; turned back everything stands as before; half way
  the marks stand half way and the minutes beside the finger say how many; let go in between, the dial rests at the nearer of the two times and never at a third; plus, minus and
  a double tap reach the same two times; with less motion nothing slides by itself
- [SHOT] before, half way, after

## P67.13 [U] :surfaces: The tool

Depends on: P67.10, P67.11, P67.12

Files:
- `surfaces/src/main/kotlin/studio/surfaces/timeline/TimelinePlugin.kt`
- `surfaces/src/main/kotlin/studio/surfaces/timeline/NightList.kt`
- `surfaces/src/test/kotlin/studio/surfaces/timeline/TimelinePluginTest.kt`

Kind `timeline`. It opens from the question as every tool does, on the stretch where the player's things are. A bracket answers with `Span`, two held facts with `SetOf`. The
same night as a list, for a reader who does not see or cannot pinch: each thread in order, a row for each fact and a row for each silence, with "show this". The option list comes after
three misses. Without a question the tool can be looked at and answers nothing.

Done when:
- [JVM] TimelinePluginTest: bracket, pair and list row submit the same targets; a stale frame submits nothing; every row of the list has a name and a role
- [SHOT] the list at font 1.5 on 360 dp

## P67.14 [U] :engine: Answer only with what is on the line

Depends on: P67.03, S02's targets

Files:
- `engine/src/main/kotlin/studio/engine/query/TimelineAnswers.kt`
- `engine/src/test/kotlin/studio/engine/TimelineAnswersTest.kt`

The visibility rule of the kind, for `VisibleToolOptions` and `permitsAnswer` (one line each, S02's files): a `Span` must be a silence of his own board with some setting of the
clocks he knows; both sides of a pair must be on it. A miss that would have been right with a known clock turned returns that clock, and only its name, so that the
tool can say it.

Done when:
- [JVM] TimelineAnswersTest: a silence that exists only because a fact is not kept is submitted and misses; a pair with one unkept side is refused before the journal; the
  forgotten clock is named; the option list offers nothing he cannot see

## P67.15 [U] :apps:files: Reading a call record

Depends on: P67.04, P67.06

Files:
- `apps/files/src/main/kotlin/studio/apps/files/calls/CallRecord.kt`
- `apps/files/src/main/kotlin/studio/apps/files/calls/CallRows.kt`
- `apps/files/src/test/kotlin/studio/apps/files/calls/CallRecordTest.kt`

A paper with small print. A touch on a cell keeps only rows with the same value, and the value stands above as a tab to take off; two tabs narrow further. No search field, no
filter dialog. A row is kept with the mark at its edge, or all rows that are left with one. A number becomes a name only when that contact is in the phone. Rows keep the
number they have on the paper, whatever is filtered.

Done when:
- [JVM] CallRecordTest: 60 rows, touch a number, 4 stay, keep all, and the four targets carry their numbers on the paper; two tabs; a screen reader has the same acts
- [SHOT] whole and filtered; 360 dp and tall, dark and light, font 1.0 and 1.5

## P67.16 [S] :apps:evidence, :app: The line behind the board

Depends on: P67.13

Files:
- `ui/phone/src/main/kotlin/studio/ui/phone/plugin/NightBoard.kt`
- `apps/evidence/src/main/kotlin/studio/apps/evidence/board/BoardLine.kt`
- `app/src/main/kotlin/studio/app/book3/P67Wiring.kt`
- `app/src/test/kotlin/studio/app/book3/P67WiringTest.kt`

The player lays a night out when he wants to, not only when he is asked. The evidence board gets one control that turns the board into the line, where the title has a timeline and something
kept has a time. Same drawing, no answer. `ComparisonPaper` is the pattern: the app does not see the tool.

Done when:
- [JVM] P67WiringTest: the kind is listed once; a title without the table has no control; a touched fact opens its message or paper at that very row, and the
  row is marked there, also a row of a call record (G44)

## P67.17 [U] :engine: The finished line as a paper

Depends on: P67.03, S14's WrittenPaper

Files:
- `engine/src/main/kotlin/studio/engine/query/ChronologyPaper.kt`
- `engine/src/test/kotlin/studio/engine/ChronologyPaperTest.kt`

When a timeline question is settled, the line is written: what vouches, in true order, with its source on every row, the silence or the split he marked at its place, and a corrected
time with the printed one beside it. It is computed from the table, what was revealed and the settled answer, so it is the same on every phone and after every load, and a
binding of Phase 70 can point at row 4. Sentences come from the lexicon, facts from the papers.

Done when:
- [JVM] ChronologyPaperTest: seven facts and one silence give eight rows; the paper after a reload is equal; an unsettled question has none; two languages have the same rows;
  every row names the message, row or paper it stands on, so that a touch opens it (G49, G61, with S14's `WrittenPaper.Line`)

## P67.18 [U] :script:compiler: A question may only ask for what can be seen

Depends on: P67.05, P67.06

Files:
- `script/compiler/src/main/kotlin/studio/script/compiler/book/TimelineAnswerCheck.kt`
- `script/compiler/src/test/kotlin/studio/script/compiler/book/TimelineAnswerCheckTest.kt`

For each option of a timeline question the compiler lays everything that can be kept before it, on every path that reaches it, with every clock known there turned. The silence the
option asks for must be there, and the pair must disagree. If it is not, the message says what stands in the way: "a message of 21:20 fills it".

Done when:
- [JVM] TimelineAnswerCheckTest: a filled silence, a clock learned after the question, a pair that does not disagree and a thing that is granted later are `BIND_TIMELINE_NO_ANSWER`,
  each with the thing that stands in the way

## P67.19 [U] :script:compiler: The writer's check

Depends on: P67.05

Files:
- `script/compiler/src/main/kotlin/studio/script/compiler/check/PeopleLines.kt`
- `script/compiler/src/main/kotlin/studio/script/compiler/check/TwoPlacesCheck.kt`
- `script/compiler/src/test/kotlin/studio/script/compiler/check/TwoPlacesCheckTest.kt`

Everybody's line from the script alone, with nothing bound: a voice heard in a scene is at that scene's place at that minute; the table adds what it states. Two facts that no single path
holds together never clash. A clash that an option asks for is meant. Everything else is `STORY_TWO_PLACES`, a warning, once for each pair, with both lines of the script.

Done when:
- [JVM] TwoPlacesCheckTest: two seeded clashes in a test script are found with their lines, and nothing else; the same two in two branches that exclude each other are not; the
  practice title and `mini` give the number written down in the test; somebody who says "about nine" (`about = 10`) clashes only where he does at every minute he may have meant (G45)

## P67.20 [S] :script:compiler: The writer's page of everybody's day

Depends on: P67.19

Files:
- `script/compiler/src/main/kotlin/studio/script/compiler/report/DaysReport.kt`
- `script/compiler/src/test/kotlin/studio/script/compiler/report/DaysReportTest.kt`

One page an episode: each person's day as text, from where the script puts him, with silences of an hour and more and the clashes. Author only, never in a pack.

Done when:
- [JVM] DaysReportTest: the page of the test script, letter for letter; the spoiler scan finds no word of it in a pack

## P67.21 [S] :script:model, :ui:phone: Words, sign and first use

Depends on: P67.13

Files:
- `script/model/src/main/kotlin/studio/script/model/words/P67Words.kt`
- `surfaces/src/main/kotlin/studio/surfaces/timeline/NightSentences.kt` and `NightCoach.kt`
- `surfaces/src/test/kotlin/studio/surfaces/timeline/NightCoachTest.kt` (NightSentencesTest lies beside it)

Every word in Hinglish, Hindi and English; numbers with their unit in the right form. A sign for the question bar: a thread with a bare stretch. The first use is shown once by a finger that touches the
bare stretch, and never again.

Done when:
- [JVM] WordsTest of `:script:model`, which was there: every key in three languages. NightSentencesTest: no key unused, numbers with their unit in the right form
- [JVM] NightCoachTest: the coach is shown once and never again

## P67.22 [U] titles/_fixtures/p67: The practice night

Depends on: P67.05, P67.06, P67.14

Files:
- `titles/_fixtures/p67/**`
- `sim/src/test/kotlin/studio/sim/P67NightTest.kt`

One evening in a public library: seven things worth keeping, one of them behind a clock that runs seven minutes fast, and nineteen minutes. A second question asks for the pair that disagrees. Dull names.
Hindi and English lines. The robot plays it to the end on every road.

Done when:
- [SIM] P67NightTest: every road ends; the silence is 19 minutes with the clock turned and does not exist without it; wrong answers cost what the title says
- [JVM] the seven sources are all reachable before the question

## P67.23 [S] :surfaces, :benchmark: Three hundred

Depends on: P67.13

Files:
- `surfaces/src/test/kotlin/studio/surfaces/timeline/BigNightTest.kt`
- `benchmark/src/main/kotlin/studio/benchmark/TimelineBenchmark.kt`

Done when:
- [JVM] BigNightTest: 300 facts on six threads: layout 2 ms or less, opening the board 8 ms or less, no layout while only the pan changes
- [DEV] TimelineBenchmark on a mid-tier phone: pan and pinch at the frame target; pending-device until then

## P67.24 [U] The player's walk

Depends on: all above

Somebody who built none of it plays `p67` through the real screens, once by touch and once by list only, and writes down what he did not understand.

Done when:
- [SHOT] the walk as pictures; every remark is answered in the report

## P67.25 [S] Gate and report

Depends on: P67.24

Files:
- `docs/book3/phase-67-report.md`
- `docs/decisions/ADR-3067-timeline.md`

Done when:
- [DOC] the report names every test of the phase and of the modules it touched, with the numbers before and after
- [DOC] one page: what is there, measured numbers, what is open; ADR-3067: the rule in the model, time falls, the table in the episode
