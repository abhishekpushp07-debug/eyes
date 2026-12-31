# S08's open bench and its binding, broken by S10 (30 December, 14:11 to 14:36 UTC)

Tree b3dc429b8 (joined b1520ffa5). Broken by the lead of S10, who built none of it. Every break is out of the code; the list is `breaks.json`, run with `wip/s08-lead-tools/batch.py <json> <group> <command>`. All groups ran, none is left over. New tests: dc706745b, all green, nothing of S08's code changed. No fault found.

## P62.21, `BenchDoor.kt`, `BenchMemory.kt`, the wiring: 21 breaks, 14 noticed, 3 held by new tests, 1 not held, 3 without harm
| Break | Noticed by |
|---|---|
| Another playback of the same sitting finds the old bench | `BenchKeptTest.aRecordingInHandAndAnotherPlaybackAreLeftAlone` |
| Who began anew in another sitting finds it | `BenchKeptTest.inAnotherSittingTheSameEveningIsKnownByItsAnswers` |
| Another evening finds it | the same |
| A page opens for a recording he has not got | `BenchAgainTest.aRecordingThatHeDoesNotHaveOpensNoPage` |
| A note that was never played jumps | `BenchDoorTest.aNoteThatRestsOpensAtRest...` |
| What was found is forgotten when the app ends twice | `BenchKeptTest.placePinAndFadersComeBack...` |
| The same question begins with fresh faders after a restart | the same |
| The note does not learn the place after the phone was built anew | `BenchAgainTest.thePageLiesOpenAgain...` |
| The place goes back only when the strip runs | `thePageLiesOpenAgain...`, `whenAToolAsksTheNoteLearnsThePlaceToo` |
| The layers do not take over from the note that plays | `BenchDoorTest.aPullOpensTheNoteWhereItPlays...` |
| Back is asked only once after the phone was built anew | `BenchRoadsTest.whateverTakesThePhoneAway...` (`:app`) |
| The memory stands outside the shell's `ToolMemory` | the same |
| A question for a tool does not close the page | `CoveredGlassTest.aQuestionForAToolClosesTheBench` (`:app`) |
| A page that lay open slides in again | only by luck (a tap missed the moving page); now `BenchAgainTest.aPageThatLayOpenDoesNotComeDownAgain` |
| The page closes behind the lock of a new phone | nobody; now `BenchUnderLockTest.aPageThatLayOpenWaitsBehindTheLockOfTheNewPhone` |
| With the sound off the note plays on in the chat after Back | nobody; now `BenchAgainTest.withTheSoundOffNothingGoesOnInTheChat` |
| Begun again from the library, the old bench is there | not tried before; now `BenchRoadsTest.anEveningThatHeBeginsAgainKnowsNothingOfTheOldBench` |
| **The hint of the pull stands on the last note, not the first** | **nobody, still open**: `DoorStory` has only one note with a bench |
| `BenchMemory.shown` forgets while the phone is locked | nobody; no harm found, the next frame brings it back |
| `again()` begins another sitting | nobody; no harm found, the shell forgets the title as well |
| `P62Wiring.memory` gives one memory to all playbacks of a session | nobody; no road leads there in p62, which has one episode. Read, not proved, for a title with two |

The row P62.21 stays `built`: P62.17 under it is not done (decision 65), and its DEV check waits for a phone.

## P62.07, the binding: 14 breaks, 12 noticed, 1 held by a new test, 1 no rule. The row is `done`
Noticed: rooms that he cannot lay beside it yet · a mark shorter than one step · each half of the rule for two voices · a place at the very end · an hour without a source · the hour steady on both sides of the sound · the other recording has reached him · a break in the hum · words of the whole recording as an answer · length of file and measurement · stretches cut to the mark.
New: `SoundBindingTest.everyWrongOptionIsLookedAt` (only the first wrong option was held to its form). No rule: words of the whole recording that begin at second 0.
