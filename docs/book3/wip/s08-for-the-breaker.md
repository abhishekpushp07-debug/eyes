# For S10: three pieces of S08 that want a stranger

Head: the pushed one of `book3/s08` (2ae39afe0 or later). You did not build any of it. Six breaks where an answer or his voice is lost, three elsewhere. What is
worth most is a break that we did not think of; the list under each piece is only where we would begin. Your tests come as a patch on your branch, name it to us.

## 1. The late answer, 5d95a7ec1 (decision 144)
**The player gets:** what he answers while somebody writes or the story is away is taken as soon as it listens, or stays open with his work in it. It is never lost and never "looks answered".
- One way for all tools: `ui/phone/.../shell/ToolAnswer.kt` (`rememberToolAnswer`), `OpenQuestion.kt` (`rememberYes`, `rememberAsked`), and `InteractionSurface.kt` for the phone's own options. Used by the nine plugins of `surfaces/` and by `SessionCard.kt`.
- Tests: `OpenToolAnswerTest` (:ui:phone) · `BenchPluginTest`, `ChannelSheetTest`, `LeakPluginTest`, `FilmPluginTest`, `ClockSessionTest` (:surfaces) · `BusyStoryWalkTest` (four walks through whole episodes), `LateAnswerListTest` (:app; a new tool must be named there).
- We would begin with: the second of two answers wins or the first · the answer goes to the next question of the same words · a restart, a load or a "go back" between the tap and the hearing · a kill in between · Back between tap and hearing ·
  two taps · the board of claims while a slot waits · a paper that is taken away while it lies in the clock · the option list open while the story speaks.
- Known and left: a tap in the list of Files while the story stands still must be given again (nothing he said lies in it). The timeline is S12's, the hearing's four are S14's.

## 2. The note under a phone call, ce4eff6a7 (P62.13, decision 139)
**The player gets:** a voice note that a real call interrupted does not begin to speak into the sound bench when the call is over; and a bench that runs in silence because a call was there first does not stop by itself.
- `media/.../audio/TitleSound.kt` `lease`, `requestFocus`, `focusHeld`; `media/.../bench/HeardAgain.kt` `comesBack`; `app/.../book3/P62Wiring.kt`.
- Tests: `OneVoiceTest`, `HeardAgainTest`, `TrackTransportTest`, `LayerDecoderTest`, `LayerPcmTest` (:media, Robolectric).
- We would begin with: focus lost for good, then asked again · a call while the finger drags · the switch for voices in the settings during the call · your own story call (`call = true`) beside a real one.

## 3. The practice title is fair, 9f293f52e (P62.08, decision 160)
**The player gets:** he is told whose each note is before he hears it, and the last question asks by name who was not where they say. He can know it from the five questions before.
- `titles/_fixtures/p62`, `BenchTitleTest.everyNoteBelongsToSomebodyAndTheLastNameChangesTheEnd` (:sim), `BenchAnswersTest`, the walks `BenchWalkTest` and `CallErrandWalkTest` (:app).
- We would begin with: play it once with the sound off and only with the words, and say at which line you knew. A name in a mark, a note without a speaker, the wrong flag on the wrong name.
