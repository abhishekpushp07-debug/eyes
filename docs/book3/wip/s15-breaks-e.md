# Breaks by E, who built none of it

Base 6a3d06039. "Nobody" means: none of the tests of the pocket that stood before turned red. The whole modules did not run with a break.
"Seen red": the new test was red with the break in and green without it. No break is left in the code.

## P73.03, one ending on every road (`s15-tools/e-p7303.json`), 31 December

Unbroken: `EndingProofTest` 10, `check.RoadsTest` 10, `EndingsReaderTest` 11, `FourEndsTest` 4, `LastScenesTest` 12, `LastSceneTrapsTest` 7,
`ReleasedEndingsTest` 6, `EndingsCommandTest` 5 (3 before), `OneForgottenRoadTest` 6 (new). 0 failed.
Breaks 1 and 2 ran alone, 3 to 8 in one build: six breaks, six red tests, each the one that names its rule.

| Break in plain words | File | Noticed before by | New test | Seen red |
| --- | --- | --- | --- | --- |
| 1 what he answers on the last evening itself is not looked at | EndingProof.kt | nobody | `OneForgottenRoadTest.whatHeSaysOnTheLastEveningDecidesToo` | yes |
| 2 a single road without an end passes | EndingProof.kt | nobody | `.oneRoadWithoutAnEndIsEnough` | yes |
| 3 two ends on a single road pass | EndingProof.kt | nobody | `.oneRoadWithTwoEndsIsEnough` | yes |
| 4 the proof gave up (too many roads) and the build goes on without a word | EndingProof.kt | nobody | `.aTableThatNobodyCanWalkIsNoBuild` | yes |
| 5 the answer that the clock takes for him is not counted as his | EpisodeWalk.kt | nobody | `.whatTheClockTakesIsHisAnswer` | yes |
| 6 the proof takes somebody else for the player, so what he left open is lost | EndingProof.kt | nobody | `.whatHeLeftOpenHeSaysAtHisNextLine` | yes |
| 7 `studioc endings` shows numbers and keeps the faults to itself | Commands.kt | nobody | `EndingsCommandTest.theCommandNamesTheRoadThatEndsNowhere` | yes |
| 8 only the first season of a title is looked at | Commands.kt | nobody | `EndingsCommandTest.everySeasonOfTheTitleIsLookedAt` | yes |

Not run here: "a released build is looked at like a draft", its test comes from the lead's tree.
Small, no test: `studioc` without words lists every command but `endings` (`Main.kt:44`).
