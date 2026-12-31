# S05's pockets, broken by S15

## P57.20, 31 December 2026, base `1cbb6ef8b82f0889f80eebd7f5589f6011fac83f`

**The named checks, unbroken** (log 011715-26523): AfterEpisodeTest 6, AfterShotsTest 3, PanelReplyTest 2: 11 tests, 0 failed. The pictures were compared and are unchanged; the one of the night at 1.5
was looked at. With all of the panel (log 012404-31356): `:panel` 150 old tests, `:ui:settings` 50, `:app` 40 old ones, 0 failed.

**Faults in the code itself**, each with a test that is red on the untouched code:

1. **A Back that comes too early throws the answer away unseen, for good.** `BackHandler` (PanelStepScreen.kt:48) stands outside `InWordsOf`. While the title is still being read the screen is empty, and
   a Back in that moment (two quick ones in a row would do) writes the answer down as read. `PanelTwoAnswersTest.aBackBeforeTheAnswerIsOnTheScreenDoesNotPutItAway`. How long the screen
   is empty on a real phone was not measured.
2. **Back at a question works on what lies behind it.** After an evening the page of the title lies under the question. Back closes that page, he sees nothing happen, and the question stays; the
   answers got their own Back, the questions did not. `PanelTwoAnswersTest.backAtAQuestionChangesNothingBehindIt`. That the next Back then leaves the app was read and not run.
3. **An answer that he put away on a full phone comes again**, although there is room by now. The page, his words and his tap are written then, the list of read answers is not (PanelDesk.kt:273).
   `AnswerPutAwayTest.whatHePutAwayOnAFullPhoneIsWrittenDownWhenThereIsRoom`. Small.

Still to run: 20.15, 20.16 and the five breaks of S05's own list.

**Who calls it:** `PanelStepScreen` from PanelGate.kt:48, inside StudioActivity.kt:32; the steps come from `PanelHost.talk` (PanelHost.kt:108), called at a start (RootHost.kt:71), back in the library
(PanelGate.kt, `Watched`) and between two evenings of an app of one title (SoloRoot.kt:34). The build gets the answers through `studioc seal --replies` (SealedReplies.kt:34). One half is called by nobody:
`episodeToAskAbout(..., endingInSight)` is always false in the app (PanelHost.kt:138), so the half of AfterEpisodeTest.neverWhileTheEndingIsInSight that gives it a name proves nothing about
the app. What keeps the question away from the ending is the calls above, and PanelLeavingTest.noQuestionCoversTheEndingWhenTheAppIsBuiltAnew looks at one of them.
**When it finds nothing** it says nothing and the library comes at once: no answer, no question, a file that cannot be read, no invitation.
**At 360 x 568 with letters 2.0 and words twice as long:** everything can be reached and nothing is cut (AnswerTouchTest.wordsTwiceAsLongStillLetHimOn, green; pictures `twice-*` in
`ui/settings/build/small-phone`, looked at). The way out of an answer always stands there; "Skip" of the questions lies below the edge then, behind one scroll. On its side, 568 x 360, the way out stands
there too (PanelTwoAnswersTest.onItsSideTheWayOutIsThereToo).

| pocket | break in plain words | file and line | noticed by | the new test, red with it |
|---|---|---|---|---|
| P57.20 | 20.1 Back puts away every answer at once: the second one is never seen | PanelStepScreen.kt:48 | nobody | yes: PanelTwoAnswersTest.oneBackPutsAwayOneAnswerAndTheOtherIsThereTomorrow |
| P57.20 | 20.2 Back closes the card and nothing is written down | PanelStepScreen.kt:48 | PanelReplyTest.backPutsItAwayToo | - |
| P57.20 | 20.3 the next answer begins where he had scrolled to in the one before | Reply.kt:68 | nobody | yes: AnswerTouchTest.theNextAnswerBeginsAtItsTop |
| P57.20 | 20.4 he ticks, and the screen still says that his words stay on this phone | AfterEpisode.kt:129 | AfterShotsTest.threeQuestionsAndTheReply (the picture) | yes, in words: AnswerTouchTest.withTheTickItSaysThatHisWordsGo |
| P57.20 | 20.5 skipping passes one question, the others are open again tomorrow | AfterState.kt:70 | AfterEpisodeTest.oneTapPassesAllByAndIsRemembered, PanelScreensTest.heIsAskedOnTheNextStartAndNeverAgain | - |
| P57.20 | 20.6 two testers, one phone: one list of read answers for both | PanelDesk.kt:33 | nobody | yes: AnswerPutAwayTest.twoOnOnePhoneEachReadTheirOwnAnswer |
| P57.20 | 20.7 on a full phone the app falls when he puts the answer away | PanelDesk.kt:216 | nobody | yes: AnswerPutAwayTest.aFullPhoneLetsHimPastTheAnswer |
| P57.20 | 20.8 his letters grow while he writes, and what he wrote is gone | PanelStepScreen.kt:57 | nobody | yes: PanelTwoAnswersTest.whatHeWritesIsStillThereWhenHisLettersGrow |
| P57.20 | 20.9 he is asked before he is answered | PanelHost.kt:108 | nobody | yes: PanelTwoAnswersTest.whatIsAnsweredComesBeforeWhatIsAsked |
| P57.20 | 20.10 the first evening of the next season counts as asked | PanelDesk.kt:191 | nobody | yes: AnswerPutAwayTest.theFirstEveningOfTheNextSeasonIsAskedAboutToo |
| P57.20 | 20.11 the last answer is put away and the library does not come | PanelStepScreen.kt:47 | PanelReplyTest (2) | - |
| P57.20 | 20.12 a long answer pushes the button out of the screen | Reply.kt:68 | PanelReplyTest.aLongAnswerStaysUntilHePutsItAwayAndTheWayOutIsAlwaysThere, SmallPhoneTest.aLongAnswerIsReadToItsEndAndPutAway | - |
| P57.20 | 20.13 he is asked about the evening before the last one | AfterState.kt:27 | AfterEpisodeTest.neverWhileTheEndingIsInSight | - |
| P57.20 | 20.14 he puts the first answer away, and all of them count as read | PanelHost.kt:111 | nobody | yes: PanelTwoAnswersTest.oneBackPutsAwayOneAnswerAndTheOtherIsThereTomorrow |

## P60.02, 31 December 2026, base `1cbb6ef8b82f0889f80eebd7f5589f6011fac83f`

**The named checks, unbroken** (log 012404-31356): ThroughEpisodeTest 12 tests, 0 failed, among them the 10,000 seasons of `p75` through its second episode of three. With PutDownTest 4 and
CarriedOverTest 13: 29 old tests of `:sim`, 0 failed; `cli.round` and SimCommandTest 62, 0 failed. My ThroughSeasonsTest now compiles: 8 tests, 1 red on purpose (fault 1).

**Faults in the code itself:**

1. **An answer that nobody gave inside a book is told with the line of the book, as if it were a line of the script** (`s1.e1:5` for a question that is opened at line 30). ThroughEpisode.kt:153 takes the
   line as it stands; `LoweredEpisode.line` in the same file does it right. `ThroughSeasonsTest.anAnswerInABookIsNamedByTheLineItIsOpenedFor`, red on the untouched code.
2. Read, its test has not run yet: the same for a season that stops inside a book (ThroughEpisode.kt:102).
3. Read, its test has not run yet: the page names a seed, and nobody can use it. `Playtest.replay` has no caller outside the tests, and `--seed` with that number begins another season.
4. Read: which passages only a later episode can open is not said. The pocket promises it; S05's row says so too.

**The tap of last night** (19.8 of P57.19: tonight's tap takes away last night's tap with the same line number): the code is right, `it.at == at` in PanelDesk.kt:151. Only the test was missing.
It stands in `s15-breaks-s05-p57.19.patch`: TapNamesItsLineTest.aTapTonightLeavesTheSameNumberOfLastNightAlone.

**Who calls it:** `studioc sim <title> --through`: SimCommand.kt:31, RobotSeasons.kt:34 (`studio::round`), SimStudio.kt:85. SimStudio.seasons (line 75) is called by tests only. Nothing in the app calls it.
**When it finds nothing** the page says "Nothing stands in the way" (ThroughReport.kt:48). It has no screen on the phone, so there is nothing to see at 360 x 568.

| pocket | break in plain words | file and line | noticed by | the new test (ThroughSeasonsTest), red with it |
|---|---|---|---|---|
| P60.02 | 02.1 a passage that some robots only just miss is not named | ThroughEpisode.kt:86 | ThroughEpisodeTest.everythingThatIsNotFinishedStandsInOneReport | - |
| P60.02 | 02.2 a season that never ends is called "nothing left to do" | ThroughEpisode.kt:99 | nobody | yes: aSeasonThatStoodStillSaysWhy |
| P60.02 | 02.3 a fault of the engine is called the same | ThroughEpisode.kt:100 | nobody | yes: aSeasonThatStoodStillSaysWhy |
| P60.02 | 02.4 of a passage of several lines only the first is named | ThroughEpisode.kt:88 | nobody | yes: aPassageOfSeveralLinesIsNamedLineByLine |
| P60.02 | 02.5 closed places of season two are taken for season one | ThroughEpisode.kt:73 | nobody | yes: aClosedPlaceOfALaterSeasonWaitsForItsTurn |
| P60.02 | 02.6 a torn order of the phone is not counted (seasons) | SimStudio.kt:75 | nobody | no: I found no title that compiles and in which it happens |
| P60.02 | 02.8 rules of the engine that broke are lost | ThroughEpisode.kt:76 | nobody | yes: aRuleOfTheEngineThatBrokeIsCounted |
| P60.02 | 02.9 an evening that was changed and not compiled is left out in silence | SimStudio.kt:110 | nobody | yes: aScriptThatWasChangedAndNotCompiledIsNotPlayedShorter |
| P60.02 | 02.10 the title's rules for endings are not looked at | SimStudio.kt:111 | nobody | yes: theRulesOfTheTitleAreCountedInItsSeasons |
| P60.02 | 02.11 the title's rules for the season are not looked at | SimStudio.kt:111 | nobody | yes: theRulesOfTheTitleAreCountedInItsSeasons |
| P60.02 | 02.12 a line closed in one evening is closed in all of them | ThroughEpisode.kt:136 | ThroughEpisodeTest.aFinishedTitleHasNothingToSayAndAnEpisodeInItCanBeTheEnd | yes as well |

"Nobody" means: no test of ThroughEpisodeTest, PutDownTest, CarriedOverTest, `cli.round` and SimCommandTest. The whole of `:sim` and `:script:cli` comes once at the end.

## Before it, 30 December 2026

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
