# P64, a third pair of eyes

State of 2026-12-30, 06:05 UTC, on 29e98604e. 53 rules broken on purpose: 50 caught, 1 slipped through, 2 stood behind another failure in the same test and did not run again. 24 more are prepared and not run.

| Pocket | Verdict | Broken and caught | Seen green on this tree |
|---|---|---|---|
| 05 | confirmed | 8: half a day, a question that is asked again, a page, a scene, the length of a stretch, where the next one begins, no way out, the minute of the later road. Not run: how many stretches, unknown words | RealtimeBindingTest |
| 06 | confirmed | 2: silence counts as its option, a scene outside without a clock. Not run: what silence means outside, two places | WaitPolicyTest, FieldMovesTest |
| 07 | confirmed | 10, among them both of 1b222f13f and the proof he may lose. Not run: the line of a Hindi name, the second end of a call | Call*Test in the compiler, HangUpAnswerTest |
| 11 | confirmed | 9, among them who the ring comes from. Not run: `role` as the second spelling | CallBindingTest |
| 18 | confirmed | 7: no face, a fork, the owner's yes, a clip outside, its length, two blocks, no still | VideoCallBindingTest |
| 02, 03, 04, 08 | not yet | 02: 2, 03: 2, 04: 1, 08: 1. No fault found, the other breaks wait | only DeadlineTest and CallTrackTest |
| 09, 10 | **not** | 09: 4, 10: 4 with c470020c9. I found a fault in each and mended it, so somebody else has to confirm them | Call*Test and RingTest in the engine, TwoCallsOneFriendTest, RefusedCallLogTest, CallProofTest |

## Two faults, mended

1. **P64.10, `callWords()`.** Until the first word he saw what was said in the last call with this person. `CallsInARowTest.aNewCallBeginsWithoutTheWordsOfTheLastOne`: red before, green after.
2. **P64.09, `decide()`.** He decides about one ring, another one rings, the phone dies: the old answer counted for the new ring. `CallsInARowTest.wheneverThePhoneDiesTheSameCallsGoOn`: red for "not now" in a build where other rules were broken too, green after. That "pick up" took a call he had not taken is read in the code and was not seen.

## Slipped through

- **P64.09: a faster pace hurries the ring.** `RingTest` changed the pace after the ring had begun. It does so before now and is green. The break has not run against it.

## Open

- `LockedRingTest` (a locked phone takes the answer to a ring and no other) was moved out of `MountedControlsTest`, which was over 300 lines with it. There it was green, and red without the rule. As a file of its own it was never compiled.
- `detekt` for the whole tree was stopped by the computer for lack of memory. On the changed files ktlint is clean, and detekt without the house's own rules finds nothing.
- "Both phones in one log" needs no test of its own: three of `TwoCallsOneFriendTest` fall. `mode != PATIENCE` in `CallAnswers` is a real rule and stays.
- P64.21, the walk that asks for "Shown before" on the table, is not in the tree. Only read, not broken: 252695e14, 24d70fcf0, 835727141, 85dcc63dc.
- The pockets with a screen (12 to 16, 19, 21 to 24) are not begun.
