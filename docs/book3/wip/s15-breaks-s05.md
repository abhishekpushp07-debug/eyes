# S05's pockets, broken by S15

Base `5302255369c7bc657ed39c42a23359a188471108`. State at the stop line of 30 December 2026, 20:35 UTC. Every "yes" and "nobody" below was seen in a run;
what was only read says so. All breaks with their text: `s15-breaks-s05.json`. Every break is out of the tree again.

| pocket | my breaks | run | noticed by an old test | nobody | not run |
|---|---|---|---|---|---|
| P57.19 | 29 | 13 | 9, and 1 by accident | 3 | 16 on Android (19.a to 19.p). Of S05's own list 4 of 26 ran, in a build that was cut off, and all 4 were noticed |
| P60.09 | 9 | 4 | 3 | 1 | 5 (09.5 to 09.9), S05's list |
| P60.02 | 16 | 0 | - | - | all 16 and S05's four lists: my new test did not compile, so no test of `:sim` ran |
| P60.11 | 10 | 0 | - | - | all. One of S05's list (`tw.22`) ran and `RoundCheckTest.withoutThePlayOfTheRobotsItIsNotFine` noticed it |
| P57.17 | 10 | 0 | - | - | all |
| P60.15 | - | - | - | - | the page was read and not walked |
| P60.03, .04, .05, P57.06, .11, .12, .14, P60.07, .18 | - | 0 | - | - | not begun; drafts of tests for .03 and .04 |

| pocket | break in plain words | file and line | noticed by | the new test, red with it |
|---|---|---|---|---|
| P57.19 | 19.1 a question that opens is not looked at | PanelDesk.kt:87 | nobody | no: in the practice title a question always opens together with a new line, so nothing changes. A test with two tools in a row is written and has not run |
| P57.19 | 19.2 the newest line of the first chat, not of all chats | PlayedLine.kt:103 | PanelAnswerTest, PanelSessionTest (2), PanelWatchTest (2) | - |
| P57.19 | 19.3 what the narrator says is no line | PlayedLine.kt:86 | nobody | no: the compiler always writes the scene as a place of its own (read in Lowering.kt, not proved by a run), so this half line does nothing |
| P57.19 | 19.4 the tap leaves the disk before the page has it | PanelDesk.kt:169 | TheTapStaysTest.aTapIsNotThrownAwayForAPageThatCannotBeWritten | - |
| P57.19 | 19.5 only the open tap is looked at, not the page | PanelDesk.kt:151 | TheTapStaysTest.aSecondTapAtTheSameLineChangesTheFirst | - |
| P57.19 | 19.6 the next start waits with the tap | PanelDesk.kt:65 | TheTapStaysTest (4) | - |
| P57.19 | 19.7 a tap of somebody without his yes | PanelDesk.kt:150 | PanelDeskTest.nothingIsWrittenWithoutHisYes | - |
| P57.19 | 19.8 tonight's tap takes last night's tap with the same line number away | PanelDesk.kt:151 | nobody | yes: TapNamesItsLineTest.aTapTonightLeavesTheSameNumberOfLastNightAlone |
| P57.19 | 19.9 one open tap for both testers of a phone: his tap lands on the other one's page | PanelDesk.kt:32 | only by accident (TheTapStaysTest looks for the file by its path) | yes: TapNamesItsLineTest.theOpenTapOfOneIsNotWrittenDownForTheOther |
| P57.19 | 19.10 what he erased comes back at the next start | PanelDesk.kt:224 | TheTapStaysTest (withoutHisYes...) | - |
| P57.19 | 19.11 a full disk stays full for good | PanelDesk.kt:274 | TheTapStaysTest.onAFullDiskNothingIsCalledNotedAndRoomBringsItBack | - |
| P57.19 | 19.12 only the tap waits for room, the page does not | PanelDesk.kt:273 | TheTapStaysTest (2) | - |
| P57.19 | 19.13 a tap in the seconds of an answer names the question before | PlayedLine.kt:92 | PanelAnswerTest | - |
| P60.09 | 09.1 a place hides a picture of its name | StandIns.kt:40 | StandInsTest.aVoiceDoesNotHideAPictureOfTheSameName | - |
| P60.09 | 09.2 the evening of season two before season one | StandIns.kt:39 | StandInsTest.anEarlierSeasonIsThereToItsEndAndALaterOneNotAtAll | - |
| P60.09 | 09.3 only the last yes to a thing counts | StandIns.kt:61 | nobody | not written. Harmless: the owner is asked once more |
| P60.09 | 09.4 accepted ones are read out of the other list | Round.kt:159 | RoundTest.everyBrokenFileIsRefusedWithItsField | - |

## Read, and not proved by a run

- **P60.15 and P60.11 say opposite things.** The page has the owner invite the store's reviewer as a door in English and calls him "not one of the twelve".
  `RoundCheck.kt` counts every guest and refuses a language outside the round. So a round made by the page would never be clear. Draft of the test: `RoundGapsTest`.
- **P60.02: the seed that is named cannot be used.** `Playtest.replay` has no caller outside the tests, and `studioc sim --seed <that seed>` begins another season.
- **P60.02: a stuck season or an ungiven answer in a book is given the line of the book** (`ThroughEpisode.kt:102` and `:153`), as if it were a line of the script.
- P60.02 does not say which passages only a later episode opens. The pocket promises it, and S05 says so too.

## Patches

`-p57.19.patch` ran green on the untouched code (4 tests; the panel's screens 56 with 7 new ones). The 7 of the ring have not met their breaks yet.
`-p60.02.patch` does not compile yet: line 125. `-drafts.patch` was never compiled.
