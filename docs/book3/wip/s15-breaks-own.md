# Breaks by D, who built none of it

State at the stop, 30 December, 20:35 UTC, on 11f3f5b2c. Only P72.07 was begun. No break is left in the code.

**What "nobody" means here.** Engine and compiler: no red test in `engine.query`, `.session`, `.edit`, `.casefile` and in `FairPlay*`, `Picture*`,
`PhotoBindingTest`, `RoadPapersTest`, `FilePicturesTest` (350 tests a round). Robot: `*InHandTest`, `Fair*`, `PlainestFormTest`, `CaseMovesTest`,
`P67NightTest`, `ExamMovesTest`. The whole modules did not run with a break, and no Android test did.
**"Seen red"** means: with the break in. No new test has been run against its break yet, so that column says "not run" everywhere. Without a break they are green.

## P72.07, own breaks (`s15-tools/d-p7207-own.json`): 21 made, 18 ran, 3 noticed, 15 not

| Break in plain words | File | Noticed by | New test | Seen red |
| --- | --- | --- | --- | --- |
| O1 the same message lies on the table twice, and then he cannot say his sentence | OpenCase.kt | nobody | `HisTableTest.aMessageThatIsLaidTwiceLiesThereOnce` | not run |
| O2 a picture sent as a scan counts as still there the evening after | Pictures.kt | nobody | `PictureRoadsTest.aScanOfTheEveningBeforeHasToBeRepeatedToo` | not run |
| O3 the second "Yes." is taken for the first one, which is an exhibit | OpenCase.kt | nobody | `HisTableTest.theSecondYesIsNotTheFirst` | not run |
| O4 of two pictures in one message only the first one has come | Pictures.kt | nobody | `PictureRoadsTest.bothPicturesOfOneMessageHaveCome` | not run |
| O5 after a restart the refused table lies there and not what he changed since | CaseBoard.kt | nobody | `HisTableTest.whatHeTookAwayAfterARefusalStaysAwayAfterARestart` | not run |
| O6 a film that hangs only in yesterday's gallery is not told | Pictures.kt | nobody | `PictureRoadsTest.aFilmOfYesterdaysGalleryHasToBeRepeated` | not run |
| O7 the message that the case names is turned into the exhibit, and he is refused | OpenCase.kt | nobody | `HisTableTest.theMessageHoldsWhereTheCaseNamesItAndNotItsExhibit` | not run |
| O8 the question itself counts as showing the film | Pictures.kt | nobody | the test of O6 | not run |
| O9 a message that is an exhibit is not known as one | OpenCase.kt | `StandingTest`, 2 tests | none needed | - |
| O10 a photo of tonight stands for a film of the same name | Pictures.kt | nobody | the test of O6 | not run |
| O11 a paper that he gave back comes in the words of then | OpenCase.kt | `EditedAnswerTest.aPaperThatHeGaveBackHasTheWordsOfNow` | none needed | - |
| O12 the picture on the card of a clue comes from nowhere | Pictures.kt | nobody | `PictureRoadsTest.aPlaceOnACardComesWithTheCard` | not run |
| O13 the first message is the first row of the bindings: a false error | PhotoBinding.kt | nobody | `PhotoBindingTest`, "a picture that is sent twice" | not run |
| O14 a picture that is an open file is told as missing | FairPlay.kt | `FairPlayFilesTest.aFileThatOpensAtALaterLineIsTooLate` | none needed | - |
| O15 only the first message that brings a picture is compared with its row | PhotoBinding.kt | nobody | the test of O13 | not run |
| O16 a film that is a file behind a line is not asked for | FairPlay.kt | nobody | none: no file can be a film, no case found where it matters | - |
| O17 the robot looks into the gallery of a locked phone | InHand.kt | nobody | `InHandPicturesTest.aLockedPhoneShowsNoPicture` | not run |
| O18 the robot looks into a locked album | InHand.kt | nobody | `HisPicturesTest.aPictureInAnAlbumThatStayedShutIsNotInHisHand` | not run |
| O19 a place in a picture that comes later is in hand at once | InHand.kt | **not run** | `HisPicturesTest.aPlaceInAPictureComesWithTheMessageThatSendsIt` | not run |
| O20 the page of an open file is no picture in his hand | InHand.kt | **not run** | `HisPicturesTest.thePageOfAnOpenFileShowsItsPicture` | not run |
| O21 a film in tonight's chat has no page | InHand.kt | **not run** | none, see fault 2 | - |

## The code itself is wrong: three tests that are red without any break

1. **Serious.** `HisPicturesTest.aPictureOnTheOtherPhoneIsNotInHisHand`. In a title of two phones a question on his phone asks about a picture that lies only
   on hers, in her gallery or her chat. The writer's check is silent, the robot answers, the phone does not show it: he stands still. `Pictures.kt` and
   `InHand.kt` never ask which phone he holds. `PhoneReach.kt` leaves pictures out on purpose.
2. `HisPicturesTest.writerAndRobotSayTheSameOfAFilmOfTheEveningBefore`. `detail(film, made)` about a film sent the evening before: the writer hears nothing, the
   robot stands still. By reading only: the page of a film in a chat has no panel for `detail` at all, so tonight's film would fail on the phone too.
   `PictureRoadsTest.aFilmOfTheEveningBeforeStaysInItsChat` asks with `detail` and holds the writer's side of this fault fast.
3. `HisTableTest.whatNellChangesWhileItLiesThereCanStillBeSaid`. An open case, the story goes on, Nell changes a message that lies on his table and that he
   never kept. The table comes back with the old words, against decision 149. By reading, the screen then drops the paper without a word. `OpenCase.kept`.

## Not run

- The ready breaks (`s15-tools/d-p7207-ready.json`, 15 in 9 rounds, made from `f18.json` and `b-pictures.json`): **none ran**. Adapted to 11f3f5b2c: W4 (now `declared`)
  and R1 (turned round: the still of tonight's film is in hand again). Without an object: both writer-3 breaks on `earlier`, that line is gone.
- P73.03, P73.06, P73.07: nothing begun.
- `GalleryViewTest.twoThousandPhotosAreReadyInTime` was red once without a break, beside two other builds. It measures time.

Next: every new test against its break, O19 to O21, the ready list, then all unnoticed breaks at once over the whole of `:engine`, `:script:compiler`, `:sim`.
