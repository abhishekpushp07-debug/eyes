# Breaks of S06 worker 3

Base 1d5fa259a with the mends of s06-i-mends.patch and s06-i-breaks.patch over it (never committed applied). One Java part a number.
"old" = the test that noticed it stood in the head before; "new" = it came with the mends or with me. **none** = no test noticed it yet.

## P58.12 photos

| no. | what was broken | noticed by |
|---|---|---|
| 1 | seats kept when the story is played anew | new: PhotosScreenTest "each phone keeps its own seat until the story is played anew" |
| 2 | both phones share one seat | new: PhotosScreenTest "each phone keeps its own seat until the story is played anew" |
| 3 | the app calls with a badge | new: PhotosPluginTest "the pictures are read beside the screen, and the gallery rings for none of them" |
| 4 | grid state not renewed with the seat | old: PhotosScreenTest "another phone in the hand opens at its own newest picture" |
| 5 | page not renewed with the seat | old: PhotosScreenTest "another phone in the hand opens at its own newest picture" |
| 6 | page under an open picture is still read aloud | old: PhotosPluginTest "a page that a finger only uncovers for a moment takes no minute"; new: PhotosScreenTest "an open picture keeps the page under it silent" (+1) |
| 7 | Back is not taken by the app | new: PhotosScreenTest "the back key goes one step at a time and then leaves the app" |
| 8 | Back always goes to the first page | old: PhotosScreenTest "the grid and an album come back to the row he left"; new: PhotosScreenTest "the back key goes one step at a time and then leaves the app" (+2) |
| 9 | empty bin speaks like an empty app | **none** |
| 10 | albums offered where there are none | old: PhotosScreenTest "the way to the bin is there although no album is and leads back through the list" |
| 11 | a closed album can be pressed | new: PhotosScreenTest "a closed album says so and is no button" |
| 12 | album shows its last picture | old: VisitTest "the number of an album is the number of its tiles and a closed one tells none" |
| 13 | days are no headings | new: PhotosScreenTest "the page and each of its days are headings, and a picture without a day says so" |
| 14 | title is no heading | new: PhotosScreenTest "the page and each of its days are headings, and a picture without a day says so" |
| 15 | picture stays open on the next page | **none** |
| 16 | pictures without a day have an empty heading | new: PhotosScreenTest "the page and each of its days are headings, and a picture without a day says so" |
| 17 | place that is gone is not left | **none** |
| 19 | galleries counted on the main thread | new: PhotosPluginTest "the pictures are read beside the screen, and the gallery rings for none of them" |
| 20 | "1 photos" | old: VisitTest "the number of an album is the number of its tiles and a closed one tells none"; new: PhotosScreenTest "a closed album says so and is no button" (+2) |
| 21 | tiles say nothing to a reader | old: PhotosPluginTest "a page that a finger only uncovers for a moment takes no minute"; new: PhotosScreenTest "an open picture keeps the page under it silent" (+9) |
| 23 | clip without its length | **none** |
| 24 | heading as narrow as a tile | old: PhotosScreenTest "a picture that arrives moves no row and turns no page" |
| 26 | closed album has the sign of the bin | new: PhotosScreenTest "the signs in the corners and beside the albums are drawn" |
| 27 | a missing picture is asked for | **none** |
| 28 | album without its number | new: PhotosScreenTest "the signs in the corners and beside the albums are drawn" |
| 29 | tile without its badge | new: PhotosScreenTest "the signs in the corners and beside the albums are drawn" |
| 30 | one day too many in the bin | **none** |
| 220 | three columns on a wide glass too | old: PhotoRowsTest "three columns on a phone and four from six hundred" |
| 221 | reader hears nothing of a burst | old: PhotoRowsTest "a corner says how many or how long and the voice says the same"; new: PhotosScreenTest "the signs in the corners and beside the albums are drawn" |
| 223 | grid does not follow the open picture | old: PhotosScreenTest "a picture he turned to lies whole on the page when he puts it back" |
| 224 | list of albums forgets its place (undoes the mend) | new: PhotosScreenTest "the list of albums stands where he left it" |

Run 31 of 31: a test of the old head noticed 12, now 25.

## P58.11 pads

| no. | what was broken | noticed by |
|---|---|---|
| 41 | shell hears nothing of a miss | old: UnlockPluginTest "every wrong code on a seized phone takes its minutes, and after three the reasons are offered"; new: UnlockPluginTest "a code that was wrong before is still known when the pad comes back" |
| 42 | a wrong code takes no minutes | old: UnlockPluginTest "every wrong code on a seized phone takes its minutes, and after three the reasons are offered"; new: UnlockPluginTest "a code that was wrong before is still known when the pad comes back" |
| 43 | wrong code stays on the glass | old: UnlockPluginTest "every wrong code on a seized phone takes its minutes, and after three the reasons are offered" |
| 44 | glass not emptied after an answer of the story | old: UnlockPluginTest "a code that the story answers leaves the glass"; new: UnlockPluginTest "a code that was wrong before is still known when the pad comes back" (+4) |
| 45 | digits and pattern exchanged | old: UnlockPluginTest "a code that the story answers leaves the glass"; new: UnlockPluginTest "a code that was wrong before is still known when the pad comes back" (+3) |
| 46 | pad forgets old tries when drawn | old: UnlockPluginTest "a code that the story answers leaves the glass"; new: UnlockPluginTest "a code that was wrong before is still known when the pad comes back" (+4) |
| 47 | pad forgets old tries when pressed | new: UnlockPluginTest "a code that was wrong before is still known when the pad comes back" |
| 48 | too short is told as known | old: UnlockPluginTest "a code that the story answers leaves the glass"; new: UnlockPluginTest "a code that was wrong before is still known when the pad comes back" (+5) |
| 49 | price one minute too high | old: UnlockPluginTest "a code that the story answers leaves the glass"; new: UnlockPluginTest "a code that was wrong before is still known when the pad comes back" (+5) |
| 50 | a key or dot is not felt | old: UnlockPluginTest "a code that the story answers leaves the glass"; new: UnlockPluginTest "a code that was wrong before is still known when the pad comes back" (+5) |
| 51 | felt twice | old: UnlockPluginTest "a code that the story answers leaves the glass"; new: UnlockPluginTest "a code that was wrong before is still known when the pad comes back" (+5) |
| 52 | taken dot not said | new: PadNamesTest "a dot that belongs to the drawing says so" |
| 53 | line stays after the finger is gone | old: UnlockPluginTest "a code that the story answers leaves the glass"; new: UnlockPluginTest "a code that was wrong before is still known when the pad comes back" (+5) |
| 54 | entered digits not read aloud | new: PadNamesTest "the count and the price speak when they change" |
| 55 | price line not read aloud | old: UnlockPluginTest "a code that the story answers leaves the glass"; new: UnlockPluginTest "a code that was wrong before is still known when the pad comes back" (+5) |
| 58 | Delete takes everything | **none** |
| 59 | one place too many is filled | old: UnlockPluginTest "a code that the story answers leaves the glass"; new: UnlockPluginTest "a code that was wrong before is still known when the pad comes back" (+4) |
| 60 | marked dot not said | old: PadNamesTest "every dot can be pressed without a gesture and says its mark"; new: PadNamesTest "a dot that belongs to the drawing says so" |
| 130 | tries of other episodes count | old: LockViewTest "anotherLockAndAnotherEpisodeCountTheirOwnTries" |
| 132 | own misses forgotten beside those of the save | old: LockViewTest "theTriesInTheSaveCountForTheListOfReasons" |
| 133 | answers of the story not counted | old: UnlockPluginTest "a code that the story answers leaves the glass" |
| 134 | price also where nobody counts (undoes the mend) | new: LockViewTest "aTryHasAPriceOnlyWhereSomebodyCountsTheMinutes" (+1) |
| 135 | any text is a code | new: LockViewTest "onlyWhatThePadCanTypeIsACode" |
| 136 | log shows the wrong codes | old: LockViewTest "neitherTheViewNorItsTextHoldsACode" |
| 200 | lamp ignores less motion | new: PadGlassTest "the lamp passes over the glass, and without motion it has passed already" |
| 201 | finger marks not drawn | new: PadGlassTest "the lamp passes over the glass, and without motion it has passed already" |
| 203 | marks on keys not said | old: PadNamesTest "every key can be pressed and says its mark" |
| 204 | fast keys use an old state | **none** |
| 240 | pattern tells its length | old: LockViewTest "aPatternNeverSaysHowLongItIs" |

Run 29 of 29: a test of the old head noticed 20, now 27.

## P58.18 shut phone

| no. | what was broken | noticed by |
|---|---|---|
| 71 | notice is read without its sender | old: ShutPhoneTest "a message that comes to a shut phone keeps nobody waiting and costs nothing"; new: ShutPhoneTest "in the largest letters the hour, the day and the notice stand whole on a small glass" |
| 74 | hour of the story, not of the phone | new: ShutPhoneTest "a wrong code moves the hour on the glass" (+1) |
| 75 | pad comes back by itself after Back | old: ShutPhoneTest "a message that comes to a shut phone keeps nobody waiting and costs nothing"; new: ShutPhoneTest "a wrong code moves the hour on the glass" (+2) |
| 76 | any tool comes up at the glass | **none** |
| 77 | last visit forgotten | **none** |
| 78 | touch does not wake the glass | old: ShutPhoneTest "a message that comes to a shut phone keeps nobody waiting and costs nothing"; new: ShutPhoneTest "a wrong code moves the hour on the glass" (+5) |
| 79 | notices drop in one frame late | **none** |
| 82 | wall drawn whole and not cut (undoes the mend) | **none** |
| 83 | wall missing | new: ShutPhoneTest "the wall of its owner lies behind the glass" |
| 212 | previews shown though the phone hides them | old: ShutPhoneTest "a message that comes to a shut phone keeps nobody waiting and costs nothing"; new: ShutPhoneTest "in the largest letters the hour, the day and the notice stand whole on a small glass" (+1) |
| 215 | count of a notice always 1 | old: StrangerLockTest "an owner who shows no previews still shows who wrote and how often" (+1) |
| 216 | notices of another phone | old: StrangerLockTest "a message on another phone stays there" (+1) |

Run 12 of 12: a test of the old head noticed 6, now 8.

## P58.22 custody page

| no. | what was broken | noticed by |
|---|---|---|
| 111 | a phone without examination ends the list | old: CustodyPageTest "aMessageMoreInFrontChangesNoLineOfAnOldPage" (+8) |
| 113 | words under a picture win over its file name | new: CustodyPageTest "aFileKeepsItsOwnNameAndAPaperHasNoMinuteOfACamera" |
| 114 | pictures listed as papers | old: CustodyPageTest "aLineSaysTheMinuteAndTheNameThatThePlayerSaw" |
| 115 | a paper is said to be taken | new: CustodyPageTest "aFileKeepsItsOwnNameAndAPaperHasNoMinuteOfACamera" |
| 116 | minute of sending instead of the camera | old: CustodyPageTest "aLineSaysTheMinuteAndTheNameThatThePlayerSaw" |
| 117 | page of an old frame still speaks | old: CustodyPageTest "aRunningSeasonReadsItsOwnPastFromTheSave" |
| 119 | evening of now is missing | old: CustodyPageTest "aRunningSeasonReadsItsOwnPastFromTheSave" |
| 120 | strip of an old frame still speaks | new: CustodyPageTest "aRunningSeasonReadsItsOwnPastFromTheSave" |
| 121 | strip shows the first phone, not the one in hand | old: CustodyPageTest "aPictureWithoutAFileIsCalledByTheWordsUnderIt" (+1) |
| 231 | examination that still runs is on the page | old: CustodyPageTest "aRunningSeasonReadsItsOwnPastFromTheSave" (+1) |
| 232 | usual prices instead of those of this phone | new: CustodyPageTest "twoEpisodesLaterTheLinesAreTheSame" |

Run 11 of 11: a test of the old head noticed 7, now 11.

## P58.09/23 robot

| no. | what was broken | noticed by |
|---|---|---|
| 140 | robot leaves where nobody lends a phone | new: ExamMovesTest "aSeasonLetsTheMinutesRunOutAtTimes" (+1) |
| 141 | robot leaves a question that has no answer for it | old: ExamMovesTest "aQuestionWithoutAnAnswerForTheTimeCannotBeLeft"; new: ExamMovesTest "aSeasonLetsTheMinutesRunOutAtTimes" |
| 142 | leaving always right | old: ExamMovesTest "leavingIsRightWhereTheWriterSaysSo"; new: ExamMovesTest "aSeasonLetsTheMinutesRunOutAtTimes" |
| 143 | robot never lets the minutes run out (undoes the mend) | old: ExamMovesTest "theLockCanBeOpenedMissedOrLeft"; new: ExamMovesTest "aSeasonLetsTheMinutesRunOutAtTimes" |

Run 4 of 4: a test of the old head noticed 3, now 4.

## Found on the way

- Mended, red first: a key of the pad beat twice under a real finger (PadTouchTest "each digit is felt once ...": 1 expected, 2 felt).
- Mended, red first: a wrong code was answered with the word for an empty search. `tool.miss.unlock` has a word of its own now (AnswerMissTest without it: 1 of 5 red, "Actual: No matches found.").
- Mended: the list of albums forgot where it stood (break 224).
- At letters 2.0 on 360 x 568 the keys of the pad are 66 dp in the app in English (Hindi: see below), the shut phone stands whole, every page of the photos passes the audit at 1.3 and 2.0 in three languages.
- Not ours, open: at letters 2.0 on 360 x 568 the button that confirms in the sheet "Details" of a picture lies below the edge, and nothing says so.
- Tests of s06-i-mends that were wrong themselves: PadTouchTest and PhotosScreenTest looked for dark dots under the dark theme, ShutPhoneTest measured the edge of the case, ExamMovesTest took warnings of the compiler for faults.
- Dropped from s06-i-breaks: 160 to 166 (LockCheck, P58.08, not my pocket).

## State at the stop

- Break 82 undoes the wall mend of P58.18 and nobody noticed it: ShutPhoneTest does not see it, and ShutPhoneShotsTest wall, which should, was not run against it. So that mend is in the head without a red proof.
- The runs held the tests on source with the breaks switched off (number 0). There: photos 27 tests, 0 failed; ShutPhoneTest, ShutFramesTest, StrangerLockTest, ExaminedHostTest 18, 0; CustodyPageTest 9, 0; LockViewTest 11, 0; ExamMovesTest 6, 0. The pads had 31 tests, 2 failed at number 0: "each digit is felt once ..." because the mend of the double beat was not in that source, and PadGlassTest "every key keeps the size of a finger ..." in Hindi at a height of 425 dp. Both are left out of the count above, so 58 and others may be noticed later. The second is open: either my 425 dp (497 measured in the app in English without bars, less 72 for bars) is too strict, or the keys do get smaller than 48 dp in Hindi at letters 2.0.
- Clean source: all seven modules compiled; :ui:phone 28 tests, 1 failed (wall, second picture missing, since added, not run again). The runs of photos, pads, engine, sim and app on clean source were stopped before they reported.
- Written for 9, 17, 23, 27 and 30: PhotosPageTest, in s06-w3-pads.patch, never compiled. 15 has only its pure half to test (Visit.go), no test yet. For 58 and 204 (two keys inside one frame) nothing is written.
- Never ran: 160 to 166 (P58.08), all modules whole, PhotosShotsTest and PadShotsTest after the mends, detekt, mountCheck, checkGenericity, checkPurity, StudioLint, ShutPhoneShotsTest wall with both pictures, SeizedLockWalkTest in its last form (its half "the app is killed between two keys" was green once).
- Next: `git apply docs/book3/wip/s06-w3-pads.patch`, compile :surfaces and :apps:photos, run unlock. and photos., then commit P58.11 and P58.12.

## Second round, over 6790a3ffd: what of the tables above is out of date

- Photos: 9, 15, 17, 23, 27 and 30 are noticed now, and 42 breaks ran on the new source. The table is in `s06-p58.12-for-the-breaker.md`.
- Shut phone: 76, 77 and 79 are noticed by ShutGlassTest, 82 by ShutPhoneShotsTest "wall". Number 0 on the same source: 15 tests, 0 failed.
- Pads: 58 and 204 have a test in `s06-w3-pads.patch` (PadTouchTest). It never ran.
- 160 to 166 never ran. The rule moved from LockCheck.kt to ShutLocks.kt, so the old patch does not fit. `s06-w3-on.py` holds the seven as edits of the new file; they compiled.
- kill-2 (d07e78c4d): the code is read, no break is made and none ran.
