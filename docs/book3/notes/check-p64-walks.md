# Check of the walks of p64 and of the things in a hand, by worker C of S10

State of 2026-12-30, 17:10 UTC, branch s10-c. Stopped early. **No rule was broken on purpose yet**: the breaks lie ready in
`docs/book3/wip/s10-c-breaks.json` (show 9, w1 4, w2 2) and have never run. So nothing here is confirmed.
Last run: 136 tests, 4 red. `:apps:calls` 116 tests, 1 red. `P64WalkTest` 10 of 10 in three runs, with my additions
to `P64Walk` in it. After the last run only prints and one line of a test were changed, and that has not been compiled.

## P64.24, the walks: not confirmed
- The hash is compared with an engine-only twin after every answer and at the end. It is not hollow in one case that was seen: a finger that
  missed a line in the message sheet ended in "World differs". `putAwayForAnHourInEveryCall` lets it ring out, so a ring that ends while he is
  away ends in the same world. `P64LeaveTest.anHourInAnotherAppCostsHimNothing` looks at the clock itself and is green.
- No walk had sound, vibration and motion off, as the exit gate asks. The one written for it is not green yet, see below.
- **Fault, red, not mended:** on a phone that was started anew in a call, Back goes to the phone under the call and not to the call.
  `P64LeaveTest.backOnlyEverMakesTheCallSmall` is red at the first ring. In the walk to the library one Back led out of the story at a
  choice and with a thing in his hand. The trace ends in `shellBackHandler` (`ui/phone` `PredictiveBack.kt`), which stays on under an open call.
  Not tried: `enabled = LocalCallPlace.current?.open != true` there.
- **Fault, red, not mended (IncomingCall.kt, worker B):** 360 x 568 at 2.0 without a clock: "Let it pass" is cut on the ring.
  `P64SmallestTest.withoutAClock`.
- `P64SmallestTest.withTheFinger` and `withAMessage` are green since the mend of P64.21. `withoutSoundTouchAndMotionByNamesAlone` was red
  through a fault of the test (settings asked for before the title was open). That is changed and has not run.
- Killed, an hour away, the settings, the library: green in every state of a call, in every question and with a thing in his hand.
  Left out: the library during the ring with a choice. There a sheet with all four answers lies over the phone, and Back only shakes it.
- Only seen in pictures at 360 x 568 and 2.0: the banner "Missed voice call" of Wim lies over the name of Tove while she rings (CallLayer.kt).
  The day chip lies over the two call buttons in the head of the chat. The first line of her words is cut above a choice (OpenCall.kt).

## P64.21, a thing in a hand: not confirmed, I mended a fault in it
- At 2.0 the names stood there as "My own..." and "Wim ha...". `ThingInHandTest.aNameIsWholeHoweverLargeTheLetters` was red, now green.
- Seven more new tests in `ThingInHandTest` are green, but none was ever red. `P64Walk` now asks for "Shown before" as well.
- On 360 x 568 at 2.0 there is no picture of the caller left, so a drag has no place to end. Two taps work.

## P64.23, a kept call: not confirmed, my mend is not finished
- At 2.0 the time 12:40 stood in two lines. `KeptCallTest.aLongCallKeepsItsTimesWholeInLargeLetters` was red, now green.
- `KeptCallShotsTest.largeWordsOnASmallPhone` is red with the mend: the picture has to be recorded again. The column takes room from the words.
- No test opens `keptCallScreen` on a session.

## P64.19 and P64.22: not begun
Doors, read and not tried: 19, `film` in `P64Wiring.Around`, where `CallsPlugin.Call` is given none. 22, `liveStage` in `StreamPage`.
