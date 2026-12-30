# S06 worker 2: the breaks of P66.07 and P58.17

Base 1d5fa259a. The words are the ones of `s06-h-breaks.sh` / `s06-h-3-breaks.patch`; the patch needed no mending. One compile through
Gradle, then each break in a Java of its own (`tools/book3/shards/shards.py`). No break is in the source of any commit here.

## Without a break
- 33 tests in ten classes: 30 green. HomeAnswerTest, PictureAnswersTest and RecapPlaceTest could not start (the Android jar of
  Robolectric was still being fetched). Run again with ExaminedHostTest and PhoneLookTest: 21 tests, 0 failed.

## The thirteen
| break | what was broken | | the test that noticed it |
|---|---|---|---|
| word | the last word of a question is not kept | red | HomeAnswerTest whileTheStoryIsBusyThePhoneStillAsks, PictureAnswersTest (2), AskedOnceTest (2) |
| last | a second yes does not take the place of the first | red | AskedOnceTest his last word counts |
| yes | his yes does not wait for the story | red | PictureAnswersTest (2), AskedOnceTest (2) |
| told | a question counts as open only while it is shown | red | PictureAnswersTest whileALineIsToldThePictureKeepsItsAnswersAndAYesWaits |
| paper | the open files are only those of this frame | red | AskedOnceTest (2) |
| search | a found message is no longer there while he is away | red | DocumentMessageTest aShortAbsenceTakesNoQuestionBack |
| gate | a covered page may not be opened again | red | ExaminedHostTest a night away does not cost him the page he was reading |
| taken | the phone is taken under the recap | red | ExaminedHostTest, the same test |
| recap | the page leaves the composition under the recap | red | RecapPlaceTest whatHeHadOpenLiesThereAfterTheRecap |
| cast | the strip uses the names of the strange phone | red | ExaminedHostTest one page is one look however often it is drawn |
| same | the same title builds the phone anew | red | PhoneInHandTest aPhoneThatCallsEverybodyTheSameIsNotBuiltAnew |
| group | a member row belongs to a frame, not to the question | red | GroupAnswerTest (2) |
| dialog | a dialog goes by the player's own phone | red | PhoneLookTest aDialogBelongsToThePhoneInTheHand |

## Six more that no list had
Each ran over 27 tests in seven classes of :ui:phone, and only the new test noticed it: before it the spot was open.
| break | what was broken | | the test that noticed it |
|---|---|---|---|
| again | a yes from before a new start of the evening still counts | red | OpenQuestionTest aYesFromBeforeTheNewStartAnswersNothing |
| overtaken | a yes that a newer frame overtook counts as said | red | OpenQuestionTest aYesThatIsOvertakenGoesToTheNextMoment |
| paused | he is called away, and the phone goes meanwhile | red | ExaminedHostTest whoever is called away in that moment still sees why the phone goes |
| restored | the recap of an ended app does not cover the page | red | ExaminedHostTest an app that was ended over night keeps the page he was reading |
| asleep | the page under the recap stays awake | not finished | meant for RecapPlaceTest |
| open | a member row answers a question that is closed | not run | nothing written yet |

## Found by new tests, on the code as it is
- A night away (more than 6 h, the recap comes): the phone no longer asks what it asked under his finger. A short absence keeps it.
  Red: AnswerLeadTest aNightAwayLeavesTheQuestionOnThePicture; green: aShortAbsenceLeavesTheQuestionOnThePicture.
- The settings: the open question is gone. Red: OpenQuestionWalkTest the settings leave the open question on the glass;
  the control (an hour in his pocket) is green.
- The settings while he reads the last paper of a strange phone: the paper closes and the phone is taken. Red: OpenQuestionWalkTest
  the settings do not take the last paper out of his hand; the control is green.
- A pin as an answer, without the patch s06-h-2: three tests of ProofChoicesTest red (a short absence, a yes while a line is told,
  what the story publishes on the way to the chat).
- The mends and these red tests: `s06-w2-1-pin.patch` and `s06-w2-2-settings-and-night.patch`. The mends were never compiled.
