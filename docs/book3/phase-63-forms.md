# Phase 63, second half: four message forms promised to the writer

**Goal.** Four small things a phone does every day that a story can turn into a blow: a message that goes by itself, words that change after they
were read, a word that stands in no line of a paper, and a number that is too large or too small.

**The second.** 23.52. The thread is open. Nobody has typed: there were no three dots. The message is simply there. You hold it, and the
sheet says "Set at 14.10". At 14.10 he was still alive.

**Exit gate**
- A message set for later arrives without a tap and without typing, for the player's own lines too; the sheet says when it was set
- An edited message changes where it stands; list, search and preview give the new words; what was kept keeps the old ones
- In a paper of 2,000 lines a word is found under 4 ms on the JVM here, with its count and its place
- A search that finds nothing can be kept as a pin and shown as a proof; a stated number never contradicts what the player can count
- An episode that uses none of the four compiles to the same bytes as before

## Decisions

1. **The time of setting is the fact, not a mark.** `SayMeta.setAt` is an instant; `sendsItself` follows from it. One field, one truth: a line
   cannot send itself without the phone knowing when it was set. The fact travels with the line, so it is never known too early.
2. **Nobody types a message that sends itself.** The missing dots are the first clue, before the small print. The compiler sets the typing time of
   such a line to none and refuses a binding that asks for typing.
3. **The announcement stays the writer's.** If the story wants the player to know that something waits, an ordinary event line says it. The phone never
   shows a waiting message by itself: it would have to read ahead.
4. **An edit makes no noise.** No notice, no badge, no jump. With the thread open the words change in front of the player; otherwise there is only
   "edited 23.52" in small print. The phone does not offer the old words. Who kept them, has them.
5. **Nothing found is a finding.** "No line with insulin in Ward book, 340 pages" can be kept and shown like any other thing. It is one target,
   `Target.Found(file, words)`: the words in that paper, however often. How often is read, not promised, so the proof cannot be out of step.
6. **A stated number is held to what can be counted.** The writer may show two pages of a book of 340 and state how often a word stands in all of it.
   The compiler refuses a number smaller than what the shown pages hold, and a stated number for a paper that is shown whole.

Ring and watcher as in `phase-63.md`: L is checked by A, A by B, B by C, C by L.

## P63.26 [U] :script:model :engine: A message set for later

Builder L. Files: `script/model/src/main/kotlin/studio/script/model/ir/Op.kt` (`SayMeta`), `engine/src/main/kotlin/studio/engine/vm/OpsSend.kt`, `engine/src/main/kotlin/studio/engine/vm/WorldHash.kt` (one tag, told to S02), `engine/src/test/kotlin/studio/engine/SetForLaterTest.kt`

Done when:
- [JVM] `engine/src/test/kotlin/studio/engine/SetForLaterTest.kt`: the player's line with a setting time goes without a tap, the next one waits for its tap; two in a row; inside an outcome; for
  another person's line nothing changes but the meta; the world's hash knows the setting time and is the old one without it
- [JVM] `script/model/src/test/kotlin/studio/script/model/SetForLaterSerialTest.kt`: a pack without the field has the same bytes as before

## P63.27 [U] :script:compiler: When it was set

Builder B. Depends on: P63.26. Table `later`: `at` (a message), `set` (a clock, or a date with a clock). Files: `script/compiler/src/main/kotlin/studio/script/compiler/bind/LaterBinding.kt`, test.

Done when:
- [JVM] `script/compiler/src/test/kotlin/studio/script/compiler/LaterBindingTest.kt`: set the same day, the day before, over midnight; refused: set after it was sent, on a line without a minute, on an event, on a
  dated line, together with a typing time; the typing time of the line is none

## P63.28 [U] :apps:chat: The mark and the sheet

Builder C. Depends on: P63.26. A small clock before the minute, hollow, of our own drawing. The message sheet: "Set at 14.10", "Sent by itself at 23.52".

Done when:
- [JVM] `apps/chat/src/test/kotlin/studio/apps/chat/SetForLaterUiTest.kt`: the mark is spoken as words; the sheet for own and other lines; a line without it is unchanged
- [SHOT] both sides, dark and light, 1.0 and 1.5

## P63.29 [U] :script:compiler: Which line changes which

Builder B. Depends on: P63.05. Files: `script/model/src/main/kotlin/studio/script/model/story/Edits.kt`
Table `edits`: `at` (the line with the new words), `of` (the line that changes).

Done when:
- [JVM] `script/compiler/src/test/kotlin/studio/script/compiler/EditRulesTest.kt`: a chain of two edits; refused: another writer, another thread, a later line, itself, a voice message onto a text

## P63.30 [U] :engine: Everybody reads the last words

Builder A. Depends on: P63.05. Thread rows, the row in the list of chats, search and preview give the last words; the line that carried the edit is no row of its own.
A pin kept before the edit keeps its words. A thread's unread count does not move.

Done when:
- [JVM] `engine/src/test/kotlin/studio/engine/edit/EditedRowsTest.kt`, `engine/src/test/kotlin/studio/engine/edit/EditedSeasonTest.kt`: six readers before and after one edit and after two; a pin from before; an edit of a line the player never saw; an edit that comes in
  another episode than its line

## P63.31 [U] :apps:chat: Words that change where they stand

Builder C. Depends on: P63.30. The bubble keeps its place; the words change in 180 ms, without motion at once; "edited 23.52" in the small print; a screen
reader hears it once and only with the thread open.

Done when:
- [JVM] `apps/chat/src/test/kotlin/studio/apps/chat/EditInPlaceTest.kt`: scroll position and focus stay; height grows downward; no second announcement
- [SHOT] before and after

## P63.32 [U] :engine: A word in one paper

Builder L. Files: `engine/src/main/kotlin/studio/engine/find/Finds.kt`, `engine/src/test/kotlin/studio/engine/find/PaperFindTest.kt`. Lines in, places out: line and range in the words as written, folded like
the phone's own search. Next, previous and nearest from where the reader stands.

Done when:
- [JVM] `engine/src/test/kotlin/studio/engine/find/PaperFindTest.kt`: case, accents, joined signs and another script; words over the end of a line; empty input finds nothing and not everything; 2,000 lines under 4 ms (median of 200)

## P63.33 [U] :script:model :engine: Nothing, or a stated number

Builder L. Depends on: P63.32. Table `finds`: `Stated(file, words, count, pages)`. Result: counted, stated or none.

Done when:
- [JVM] `engine/src/test/kotlin/studio/engine/find/PaperFindTest.kt` (`aPartOfAPaperSaysOnlyWhatIsKnown`, `aPlaceTheReaderSeesWinsOverAStatedZero`, `aStatedNumberBelongsToOneWordOnly`), `script/model/src/test/kotlin/studio/script/model/story/ExcerptsTest.kt` (`aWordIsKnownInEveryWritingOfItAndUnknownIsNotNone`): counted wins where the paper is whole; stated where the writer shows a part; none as its own answer; an unknown word in a paper shown in part says "not on these pages" and never "none"

## P63.34 [U] :script:compiler: The number that holds

Builder B. Depends on: P63.33. Table `finds` and the head `found("words", file)` for an answer.

Done when:
- [JVM] `script/compiler/src/test/kotlin/studio/script/compiler/FindRulesTest.kt`: refused: a number below what the shown pages hold; a number for a whole paper; two numbers for one word; a question whose word is not stated and not in the paper

**Decided: an absence is a proof.** `targets = ['found("insulin", harbour-report)']`, the target `FoundTarget(file, words)` beside `LogRowTarget`, on the same road: kept,
saved, handed in, without a new input. The engine looks again itself and accepts only what the paper says: nowhere, or a stated number. What stands on a page is
handed in as the line, as before. "Not on these pages" is no result. The fourth refusal: a word that stands in the shown paper, or a paper shown in part without a
stated number for it. Builder A.

## P63.35 [U] :apps:files with S06: The strip over the paper

Builder C, in a folder of its own `apps/files/.../find/`; S06 mounts it. One field, "3 of 7", a thin rail at the paper's edge with a tick for every place, so the player sees at a glance
*where* in the book a name stands and where it stops. Nothing found: an empty rail and one sentence. That sentence can be kept.

Done when:
- [JVM] `apps/files/src/test/kotlin/studio/apps/files/find/FindStripTest.kt`: next and previous with keys and by voice; count spoken; keep on nothing found
- [SHOT] seven places, none, a stated number, dark and light, 1.5

## P63.36 [U] titles/_fixtures/p63: The four forms, played

Builder A. Depends on: P63.26, P63.27, P63.28, P63.29, P63.30, P63.31, P63.32, P63.33, P63.34. Files: `titles/_fixtures/p63/seasons/s2/e1.story`, `sim/src/test/kotlin/studio/sim/FourFormsTest.kt`
One evening in the fixture: a message goes by itself, a comment is changed, a name stands nowhere in the book.

Done when:
- [SIM] `sim/src/test/kotlin/studio/sim/FourFormsTest.kt`: the robot plays every road; the question that asks for nothing found is answered with nothing found
- [JVM] `sim/src/test/kotlin/studio/sim/FourFormsTest.kt`: the replay after a kill at every line gives the same state

## P63.37 [S] docs: The writer's page and the report

Builder L. Depends on: P63.36. Files: `docs/bindings.md`, `docs/book3/phase-63-report.md`

Done when:
- [DOC] `docs/bindings.md` has the four tables with one example each, and `docs/book3/phase-63-report.md` the numbers of the runs

# Found on the way

## P63.38 [U] :apps:social: The feed with everything else gone

Builder L, checked by B. Depends on: P63.06, P63.13. Files: `apps/social/src/main/kotlin/studio/apps/social/find/{FindScreen,FoundRow}.kt`

P63.06 finds, but no page let the player look. The sign over the feed opens one: a field with the keyboard, and below it what is left of the feed, at the same minutes, under the
same days, newest first. A row has the writer, the words with every place marked, what the picture shows, and what it is: a story, or a comment and to whom.
What is gone stands nowhere, and the page says no more than that. The search works away from the screen.

Done when:
- [JVM] `apps/social/src/test/kotlin/studio/apps/social/find/FoundRowTest.kt`, `apps/social/src/test/kotlin/studio/apps/social/PageFacesTest.kt`: what was found leads to where it stands, also a comment under a story that only he still has
- [JVM] `apps/social/src/test/kotlin/studio/apps/social/find/SocialFindRoadTest.kt`: letter by letter; to a comment and back to the same list; a story that is up and one that ended; a line that comes while he looks
- [SHOT] found, nowhere, empty, Hindi; dark and light, 1.0 and 1.5

## P63.39 [U] :apps:social: What people write under a story

Builder L, checked by B. Depends on: P63.15. The compiler lets a story have comments, the search finds them, and the page of a story did not show them.
They stand under it as under a post, can be kept while the story is up, and go with it.

Done when:
- [JVM] `apps/social/src/test/kotlin/studio/apps/social/story/StoryScreenTest.kt`, `apps/social/src/test/kotlin/studio/apps/social/SocialRoadsTest.kt`: read, kept, and only read once the story has ended; a link to such a comment leads to the story
- [SHOT] a story with a comment
