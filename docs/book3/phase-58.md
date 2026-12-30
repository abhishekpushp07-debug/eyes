# Phase 58 · Gallery, picture details and a seized phone

**Goal.** Somebody else's phone opens in the player's hand and he feels that he should not look. What he opens costs time, is written
down, and tells on people: a picture that was made before it was "just taken", a phone that sat in a car it was never near.

**After this phase.** The phone has a photos app with albums, screenshots, bursts and "recently deleted". Every picture and clip shows one
sheet: made, sent, device, place, edited. The story can put a seized phone into the player's hand: read only, for a number of story
minutes, with a custody strip. Its lock is opened by reasoning. Its records place a person at an hour. A saved conversation of 2,000
messages opens like a book, with its own search.

**The ideas that carry it**, so that nobody builds the first thing that comes to mind:

1. *An examination is a hand-over.* The seized phone is an ordinary phone of S02's `PhonesTable`, shown by the ordinary shell: its owner's
   wallpaper, chat list and unread notices. We add a rule row, a strip, a lock and a read-only host. No second shell.
2. *Time is spent, not lost.* Opening a thing for the first time costs story minutes, looking again is free. The seized phone's own clock
   walks on as the player looks. No finger is hurried, a slow reader loses nothing, and still nobody can see everything.
3. *A wrong try costs the same money.* A wrong code takes minutes from the same purse. After three misses the player chooses the
   **reason** ("the day she joined the studio"), never the digits.
4. *Every look is written down*, in order, with its minute, and the player can read that page. Days later somebody else reads it to him.
5. *Silence is a clue.* A forwarded copy has lost its details, so the sheet says "not recorded" and never hides the line.
6. *The sheet never does the sum.* Made and sent stand under each other in the same digits. The gap is the player's to see.

**Exit gate** (the plan's PROOF)
- On title `p58` a picture's `made` line answers the question that breaks an alibi, in the engine, by the robot and on the screen.
- The seized phone opens from two clues that the player has already read (a message and the marks on the glass) and one row of its records
  answers a proof. Trying codes without reasoning empties the purse before one in five of the possible codes is tried.
- An archive of 2,000 messages: ready to draw in under 300 ms on this computer, under one second on a mid-tier phone (`DEV`).
- The robot plays `p58` 400 times: no stuck state, every passage entered, each lock opened, and passed by when time runs out.
- Nothing on any screen, in search, in counts or in speech names a thing that is not revealed (a test per reader).

**Reads.** `survey/apps-surfaces.md`, `survey/phone-shell.md`, `CONTRACT.md` 3 to 6. Pockets name the rest.

**Stands on.** Book 1: `EpisodePack.direction`, `AssetRef.details`, `RevealedFiles`, `SessionMediaIndex`, `FileContent.Log` and `OldChat`,
`LogRowTarget`, `Input.Submit/Timeout`, `ImageSlot`, `ZoomState`, `AppPlugin`, `SurfacePlugin`, `routeAnswer`, `LocalArgumentLinks`. S02:
`EpisodePack.tables`, `PhoneId`, `PhonesTable`, holder lookup, `Detail`, `ToolKinds`, save v3. S01: `EpisodeTable`, `SeasonCheck`,
`MoveSource`. S11: `:apps:photos`, `P58Wiring.kt`, lexicon file of the phase. S04: `VideoSlot`. S10: the pace rule (Extended, Untimed).

**Gives.** `PictureFacts`, `PhotoTable` (the contract's `Gallery`), `Examination.Seen`, `ExamTable`, `LockDef`, `Examination`, `pictureSheet`.

**Ring.** A = lead, B = model and compiler, C = engine and robot, D = screens. Checker: the next letter. Watcher: the one after.

---

## P58.01 [S] :script:model: What a picture file says about itself (B)

Files: `script/model/src/main/kotlin/studio/script/model/story/PictureFacts.kt`, `script/model/src/test/kotlin/studio/script/model/story/PictureFactsTest.kt`

Published first; frozen.

`made`, `sent`, `device`, `place`, `edited`, each unknown until said. `Field.wire` is the `field` of S02's `Detail` target. Older
`PictureDetails` become facts with the day of the message; a "taken" clock later than "sent" is the evening before.

Done when:
- [JVM] PictureFactsTest: unknown lines stay off the wire; `edited = false` is a fact; 23:58 sent 00:01 is three minutes, not a day

## P58.02 [U] :script:model: The photo table (B)

Depends on: P58.01, S02 tables and `PhoneId`

Files: `script/model/src/main/kotlin/studio/script/model/story/PhotoTable.kt`, `script/model/src/test/kotlin/studio/script/model/story/PhotoTableTest.kt`

Table `photos` of an episode pack. A photo names its asset, phone, album, kind, burst, the op whose reveal adds it, and when it was thrown
away. Pure question: where is this photo at this story minute? Album, bin (with whole days left, 30 unless the table says otherwise), or
gone. A photo thrown away "later" shows no sign of it now. A malformed table reads as none, never as half a gallery.

Contract:
```kotlin
public data class Photo(asset, phone: PhoneId, album: String?, kind: Kind /* PHOTO, SCREENSHOT, CLIP */, burst: String?, after: Int?, deleted: StoryInstant?)
public class PhotoTable { albums: List<Album>; photos: List<Photo>; facts: Map<AssetId, PictureFacts>; keepDays: Int
  fun shelf(photo: Photo, now: StoryInstant?): Shelf   /* Album | Bin(daysLeft) | Gone */
  companion { const val NAME = "photos"; fun read(table: JsonObject?): PhotoTable? } }
```
Done when:
- [JVM] PhotoTableTest: day 0, 29 and 30 after deletion; deletion ahead of now; unknown clock; a bad row empties nothing silently

## P58.03 [U] :engine: Pictures from every app land in the gallery (C)

Depends on: P58.02

Files: `engine/src/main/kotlin/studio/engine/query/GalleryView.kt`, `engine/src/main/kotlin/studio/engine/query/GalleryPictures.kt`, `engine/src/test/kotlin/studio/engine/query/GalleryViewTest.kt`

One reader over a `SessionState`: the photos of one phone, newest made first, unknown "made" by arrival, plus every revealed picture of that phone's
chats, once, with the facts of its table row or of its message. `sent` comes from the message, whatever the table says of `made`. Albums that
hold nothing yet are not listed; counts count what is revealed. A burst is one entry with its frames.

Contract: `public fun Selectors.gallery(frame: SessionState, phone: PhoneId): GalleryView?`

Done when:
- [JVM] GalleryViewTest: a picture one row beyond the reveal is absent from entries, counts and albums; the same picture in two chats is one entry
  with two senders; a frame that is no longer current gives null
- [JVM] 2,000 photos in under 50 ms on this computer

## P58.04 [S] :script:compiler: `[[photo]]`, `[[album]]` and facts on `[[art]]` (B)

Depends on: P58.02, S01's `EpisodeTable`

Files: `script/compiler/src/main/kotlin/studio/script/compiler/bind/story/PhotoBinding.kt`, `script/compiler/src/test/kotlin/studio/script/compiler/bind/story/PhotoBindingTest.kt`, `docs/bindings.md`

`[[photo]] asset phone album kind burst at made place device edited deleted`, `[[album]] id name phone`. `made` is a date and a clock. `at` is an
anchor like everywhere. Existing `[[art]] taken/sent/device` keeps working. Every message says which row, which key and what to write instead.

Done when:
- [JVM] PhotoBindingTest: one good row; unknown phone, album without rows, `made` after `sent`, deleted before made, burst of one: each refused by name

## P58.05 [U] :engine: The look log (C)

Depends on: S02 `PhoneId`

Files: `engine/src/main/kotlin/studio/engine/phone/LookLog.kt`, `engine/src/main/kotlin/studio/engine/phone/PhoneContents.kt`, `engine/src/main/kotlin/studio/engine/phone/ExamDesk.kt`, `engine/src/test/kotlin/studio/engine/phone/LookLogTest.kt`

Contract:
```kotlin
public data class Examination.Seen(val phone: PhoneId, val target: Target, val at: StoryInstant)
public data class LookCost(val chat: Int = 3, val paper: Int = 2, val picture: Int = 1)
internal fun looks(phone, from: StoryInstant, seen: List<Target>, rule): PersistentList<Examination.Seen>
```
A look has no stored minute: it follows from the order. First look at a chat 3 minutes, a paper or record 2, a picture 1; its details, rows and lines are
free. The same thing again is no new entry and costs nothing. Apps and lists cost nothing: the way in is free. **A wrong try is a look too**
(`Target.Text` of the code, sent as `Intent.Look`): it costs what the lock says, the same code again is free, and it survives a restart.

Done when:
- [JVM] LookLogTest: order gives the minutes; a repeat changes nothing; restoring a save gives the same log; a look at a thing that is not on the phone is refused

## P58.06 [U] :script:model: Examinations and locks as data (B)

Depends on: S02 `PhoneId`, tables

Files: `script/model/src/main/kotlin/studio/script/model/story/ExamTable.kt`, `script/model/src/main/kotlin/studio/script/model/story/LockDef.kt`, `script/model/src/test/kotlin/studio/script/model/story/ExamTableTest.kt`, `script/model/src/test/kotlin/studio/script/model/story/LockDefTest.kt`

Table `exam`: phone, minutes (none = as long as the story stays there), costs, note, custodian. Table `lock`: id, kind `DIGITS` or `PATTERN`,
length, marked keys, minutes for a wrong try, what it stands before (a phone, a folder of files, an album). **The answer is not in this table**: it
stays in the option's target like every answer, so that no screen can read it.

Done when:
- [JVM] ExamTableTest, LockDefTest: round trip; a pattern through a key twice, a mark outside the keys, zero minutes: refused

## P58.07 [U] :engine: The examination, as the player has it (C)

Depends on: P58.05, P58.06, S02 holder lookup and save v3

Files: `engine/src/main/kotlin/studio/engine/phone/Examination.kt`, `engine/src/test/kotlin/studio/engine/phone/ExaminationTest.kt`

A projection of the frame: which phone, since when, minutes given and spent, its clock now, note, looks, `locked` and `over`. The purse is spent by
looks and never by time, so it is the same under Standard, Extended and Untimed. It begins and ends with S02's hand-over pill. Spending the last minute ends it: `over` is true, new things stay shut,
what is open may be read to its end. Then the waiting question gets `Input.Timeout`, exactly once. That journaled input is the only way in which
looks touch the story (DECISIONS 7): no flag, condition or right answer reads them.

Contract: `public fun Selectors.examination(frame: SessionState, pace: Pace): Examination?`

Done when:
- [JVM] ExaminationTest: 40 minutes, a look that costs more than is left, wrong tries and looks from one purse, a second examination of the same
  phone starts a new purse but keeps the old log; before the hand-over and after it null

## P58.08 [S] :script:compiler: `[[exam]]`, `[[lock]]` and what they must not allow (B)

Depends on: P58.06, S01 registries

Files: `script/compiler/src/main/kotlin/studio/script/compiler/bind/story/ExamBinding.kt`, `script/compiler/src/main/kotlin/studio/script/compiler/check/ExamCheck.kt`, `script/compiler/src/test/kotlin/studio/script/compiler/bind/story/ExamBindingTest.kt`, `script/compiler/src/test/kotlin/studio/script/compiler/check/ExamCheckTest.kt`

Refused: an examination with minutes whose waiting question has no `onTimeout` option (the story would stop); a thing behind a lock that is
visible before the lock's question; an answer that does not use every marked key; a purse that lets more than a fifth of the possible codes be tried; a
purse smaller than twice the cost of what the answers need. A lock without a clue: the writer lists the messages or papers that give it
(`clues = [...]`, two at least) and each must be revealed before the question.

Done when:
- [JVM] ExamBindingTest, ExamCheckTest: each refusal once, each with the number that was found and the number that is allowed

## P58.09 [U] :engine :sim: A lock is a tool, and the robot can open it (C)

Depends on: P58.06, S02 `ToolKinds`, S01 `MoveSource`

Files: `engine/src/main/kotlin/studio/engine/query/LockView.kt`, `engine/src/test/kotlin/studio/engine/query/LockViewTest.kt`, `sim/src/main/kotlin/studio/sim/ExamMoves.kt`, `sim/src/test/kotlin/studio/sim/ExamMovesTest.kt`

Kind `unlock`. The player submits `Target.Text` with the digits; the journal keeps the option, never the code. `LockView` gives length, keys, marks,
minutes a try costs, misses, never the answer. After three misses the options appear by their labels, which are reasons. The robot does not look at
things (DECISIONS 7): it opens the lock, fails until the reasons appear, or lets the time run out in one run of five.

Done when:
- [JVM] LockViewTest: neither view nor `toString` holds the answer; a wrong try is counted once; restored saves count the same
- [SIM] a made-up episode with one lock: opened, missed three times then chosen, timed out: all three end the episode

## P58.10 [U] :surfaces: The pad's own mind (A)

Files: `surfaces/src/main/kotlin/studio/surfaces/unlock/PadState.kt`, `surfaces/src/main/kotlin/studio/surfaces/unlock/PatternPath.kt`, `surfaces/src/test/kotlin/studio/surfaces/unlock/PadStateTest.kt`, `surfaces/src/test/kotlin/studio/surfaces/unlock/PadAgreementTest.kt`

Pure: no Compose, compiled and tested here.

Digits: enter and delete. Pattern: a three by three grid, a finger path that takes each dot once and picks up a dot it crosses between two others; at least
four dots. Nothing sends itself: a try costs minutes, so the player reads the glass, sees the price and decides. A slip (too few dots) and a code that was
wrong already cost nothing and say so. The pad never tells how long a pattern is.

Done when:
- [JVM] PadStateTest: crossing from 1 to 3 takes 2; two fingers; lifting on nothing; a repeated wrong code costs nothing

## P58.11 [U] :surfaces: The pad you read before you touch it (A)

Depends on: P58.09, P58.10

Files: `surfaces/src/main/kotlin/studio/surfaces/unlock/UnlockPlugin.kt`, `surfaces/src/main/kotlin/studio/surfaces/unlock/PadView.kt`, `surfaces/src/test/kotlin/studio/surfaces/unlock/PadTouchTest.kt`, `surfaces/src/test/kotlin/studio/surfaces/unlock/PadShotsTest.kt`

The glass of a stranger's phone: marks are the soft shine of fingers, more on one key than on another only if the writer says so. Digits and
dots of 64 dp. No red screen: a wrong try moves the clock forward where the player sees it. Spoken: "one, with a mark". Pattern without a gesture: dots are
buttons in order. The option list replaces the pad and never covers it.

Done when:
- [SHOT] 360 dp and tall, dark and light, 1.0 and 1.5, marks, three misses with the list; [JVM] every key reachable and named by the screen reader

## P58.12 [U] :apps:photos: Albums and the grid (D)

Depends on: P58.03, S11 module

Files: `apps/photos/src/main/kotlin/studio/apps/photos/PhotosPlugin.kt`, `apps/photos/src/main/kotlin/studio/apps/photos/PhotoGrid.kt`, `apps/photos/src/test/kotlin/studio/apps/photos/PhotoRowsTest.kt`, `apps/photos/src/test/kotlin/studio/apps/photos/PhotosShotsTest.kt`

Kind `photos`. Opens on the newest pictures under day headings, albums behind one tap. Three columns at 360 dp, four from 600. A burst shows its count, a clip
its length, a screenshot its shape. The picture the player leaves is the one he returns to. Own design: no look of a real gallery.

Done when:
- [JVM] keys are stable while pictures arrive above; back returns to the same row
- [SHOT] the matrix with 1, 5 and 200 pictures, a placeholder among them; [DEV] 2,000 pictures scroll at P95 under 16.6 ms

## P58.13 [U] :apps:photos: One picture, close (D)

Depends on: P58.12

Files: `apps/photos/src/main/kotlin/studio/apps/photos/view/PictureView.kt`, `apps/photos/src/main/kotlin/studio/apps/photos/view/BurstStrip.kt`, `apps/photos/src/test/kotlin/studio/apps/photos/view/PictureViewTest.kt`, `apps/photos/src/test/kotlin/studio/apps/photos/view/PictureShotsTest.kt`

Opens out of its tile, zooms with S02's shared `ZoomState` to 6 times, turns to the next by swipe only at rest size. Marked regions answer a question when one
asks and are otherwise silent: nothing glows to tell where to look. A burst has its frames below, one tap each.

Done when:
- [JVM] a zoomed picture does not turn; a region answers only the frame it was shown in; reduced motion opens without flight
- [SHOT] rest, 3 times, burst, no picture ("could not be opened") in the matrix

## P58.14 [U] :ui:phone: The sheet (D)

Depends on: P58.01, S02 `Detail`

Files: `ui/phone/src/main/kotlin/studio/ui/phone/media/PictureSheet.kt`, `ui/phone/src/main/kotlin/studio/ui/phone/media/PictureSheetState.kt`, `ui/phone/src/test/kotlin/studio/ui/phone/PictureSheetTapTest.kt`, `ui/phone/src/test/kotlin/studio/ui/phone/PictureSheetShotsTest.kt`

Five lines, always five, in one order. Made and sent stand under each other, same digits, same size. "Not recorded" in the quiet colour. The message a picture
came with is one tap away. While a question asks for a detail each recorded line is a button and submits `Detail(asset, field)`; with an open argument it can be
attached. Used by photos and by the picture viewer of the chat, so that all 109 photographs in messages have it.

Done when:
- [JVM] five lines for every combination; a line without a record cannot be submitted; the state is built without Compose and tested here
- [SHOT] full, all unknown, with a question, font 1.5

## P58.15 [S] :apps:photos: Recently deleted (D)

Depends on: P58.02, P58.12

Files: `apps/photos/src/main/kotlin/studio/apps/photos/bin/DeletedAlbum.kt`, `apps/photos/src/test/kotlin/studio/apps/photos/bin/DeletedAlbumTest.kt`

Behind the albums, never pushed forward. Each picture with whole days left; "today" on the last. The player cannot restore or delete: it is a record. When the days are over it is gone, and
the count with it.

Done when:
- [JVM] 30, 1, 0 days and gone at the story clock of the frame; [SHOT] bin with three, bin empty

## P58.16 [S] :apps:photos: Clips in the gallery (D)

Depends on: P58.12, S04 `VideoSlot`

Files: `apps/photos/src/main/kotlin/studio/apps/photos/view/ClipPage.kt`, `apps/photos/src/test/kotlin/studio/apps/photos/view/ClipPageTest.kt`

A clip has a poster, a length, captions and the same sheet. One decoder: leaving the page gives it back. Without video: poster and
captions as text, and the same answers.

Done when:
- [JVM] with S04's fake: one player at a time, released on turn, back and pause; [SHOT] poster form

## P58.17 [U] :ui:phone: Read only, and the strip (A)

Depends on: P58.07, S02 hand-over in the shell

Files: `ui/phone/src/main/kotlin/studio/ui/phone/examine/ExaminedHost.kt`, `ui/phone/src/main/kotlin/studio/ui/phone/examine/ExamStrip.kt`, `ui/phone/src/test/kotlin/studio/ui/phone/examine/ExaminedHostTest.kt`, `engine/src/test/kotlin/studio/engine/phone/ExamTouchTest.kt`

A host that lets reading, routes and answers through and drops everything that would change the phone: no draft, no act, no read mark (the owner would see it).
The first display of a thing sends one look. The strip is one line at the edge, tape over glass: whose phone, minutes left, tap for the custody page. When the time is over the page the player
reads stays until he leaves it; then the phone is taken out of his hand.
The strip stands still while he reads and steps only at the first look at a thing; the price of a chat, a paper and a picture is shown and spoken before it is opened.

Done when:
- [JVM] a list of every `Intent` with pass or drop, and a new one fails the test until it is decided; one look per thing in ten recompositions
- [SHOT] strip full, five minutes, over, font 1.5

## P58.18 [U] :ui:phone: The lock of somebody else's life (A)

Depends on: P58.11, P58.17

Files: `ui/phone/src/main/kotlin/studio/ui/phone/examine/StrangerLock.kt`, `ui/phone/src/test/kotlin/studio/ui/phone/examine/StrangerLockTest.kt`, `ui/phone/src/test/kotlin/studio/ui/phone/examine/StrangerLockShotsTest.kt`

Before the pad: the owner's wallpaper and the notices that nobody has read. Their previews follow the owner's setting, and what they say is revealed story or nothing. One swipe brings
the pad. This is the second of the crew: no music cue, no text of ours, four seconds without anything asking for a tap.

Done when:
- [JVM] notices belong to that phone and to the revealed part only; [SHOT] matrix with 0, 3 and 14 notices

## P58.19 [U] :apps:files: Records that place a person (C, screen D)

Files: `script/model/src/main/kotlin/studio/script/model/story/RecordKind.kt`, `apps/files/src/main/kotlin/studio/apps/files/record/RecordScreen.kt`, `apps/files/src/main/kotlin/studio/apps/files/record/RecordLine.kt`, `apps/files/src/test/kotlin/studio/apps/files/record/RecordLineTest.kt`

A `[[log]]` may say what it is: battery, screen, notices, networks, cars, steps. The phone draws it the way a phone would: a line for the battery, bars for steps, joined blocks for
networks and cars, each on the hours of that day, and the rows below. The drawing is a way to the row and never says more than the rows do. The answers are the existing `LogRowTarget` and
gap. An unknown kind is the plain register of today.

Done when:
- [JVM] points from rows without Compose: a gap in the rows is a gap in the line, never a guess; charge and drain; a day that ends at midnight
- [SHOT] each kind once, two in the matrix

## P58.20 [U] :apps:files: A year of messages opens at once (C)

Files: `apps/files/src/main/kotlin/studio/apps/files/archive/ArchiveBook.kt`, `apps/files/src/main/kotlin/studio/apps/files/archive/ArchiveScreen.kt`, `apps/files/src/test/kotlin/studio/apps/files/ArchiveBookTest.kt`, `apps/files/src/test/kotlin/studio/apps/files/ArchiveThreadShotsTest.kt`

`EpisodeFiles.oldChat` builds the archive while drawing. Build it away from the main thread, once per file and playback, show the title and the date at once, the messages after. Opens at the last
page read, or at the first unread like a book. A strip of months jumps.

Done when:
- [JVM] 2,000 messages ready in under 300 ms cold on this computer (median of five, printed); the build never runs on the main dispatcher; a closed book drops its work
- [DEV] under one second to the first drawn message on a mid-tier phone

## P58.21 [U] :apps:files: Search inside the archive (C)

Depends on: P58.20.
Files: `apps/files/src/main/kotlin/studio/apps/files/archive/BookSearch.kt`, `apps/files/src/main/kotlin/studio/apps/files/archive/BookSearchBar.kt`, `apps/files/src/test/kotlin/studio/apps/files/BookSearchTest.kt`

Hindi, Hinglish and English through `Fold`, results as you type, "7 found", next and previous, each jump lands with the line in the middle. Nothing found is said in one plain line: it can be the
clue. S09's search inside a paper uses the same state; the number it states is this one.

Done when:
- [JVM] 2,000 messages: each keystroke under 16 ms after the first; the count equals the marks; a query from the last book never lands in this one

## P58.22 [S] :engine: The custody page (C)

Depends on: P58.05, P58.07.
Files: `engine/src/main/kotlin/studio/engine/phone/CustodyPage.kt`, `engine/src/test/kotlin/studio/engine/phone/CustodyPageTest.kt`

The looks as lines that a paper can quote: minute, thing by the name the player saw, "wrong try" at the lock without the digits. From every finished examination of the season, through the journal of
that episode. S03's custody ledger reads this; it never names a thing that was not opened, not even by a count.

Done when:
- [JVM] CustodyPageTest: two episodes later the same lines; a phone never opened gives an empty page

## P58.23 [U] title `p58`: The small story that needs all of it (B)

Files: `titles/_fixtures/p58/project.toml`, `script/compiler/src/test/kotlin/studio/script/compiler/bind/story/ExamStoryTest.kt`

Dull names, two episodes. A picture "from just now" that was made two hours before. A phone in a bag: one message gives a day, the glass gives four marks. Behind the lock a chat list, a
record of cars, a folder with a second lock. Time for about half of it. Episode two reads the custody page back to the player. An archive of 2,000 lines made by a script.

Done when:
- [SIM] 400 runs: no stuck state, all passages entered; [JVM] the three roads of the exit gate by journal: solved, chosen by reason, time over

## P58.24 [U] The player's walk (whoever built least of it)

From a clean start through `p58` on the real screens, once with touch, once with the screen reader and font 1.5, once with time over. Every point with its picture. Faults go back to their pocket.

Files: `app/src/test/kotlin/studio/app/walk/ExamWalkTest.kt`

Done when:
- [SHOT] the walk as one sheet of frames, looked at by the watcher; [DEV] the same on a phone

## P58.25 [S] Gate and report

Files: `docs/book3/phase-58-report.md`

Done when:
- [BUILD] the tests, detekt, ktlint, purity, genericity and mount of every touched module, compared with the base
- [DOC] `docs/book3/phase-58-report.md`, one page, with the numbers above
