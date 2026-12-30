# P64, a fourth pair of eyes: stopped by the clock, 24 of 64 breaks have run

State of 2026-12-30, 17:10 UTC, branch s10-a. Whole `:engine:test :sim:test` with both mends: 2226 tests, 0 failed, 1 skipped (engine 1831).
Breaks: groups E1, E2, E3 of `wip/s10-n1/breaks.json`, against all of `:engine:test` and the call, ring, hang-up and wait classes of `:sim`.

| Pocket | Broken | Noticed | Verdict |
|---|---|---|---|
| 02 | 4 | 4 | holds. My mend for the ring lies in its file `ClockTrack`; the four breaks ran with it |
| 03 | 3 | 3 | the ring in the last second was a fault and is mended by me, so somebody else confirms it. The rest holds |
| 04 | 2 | 2 | no fault found. Not confirmed: a third break of mine did not run |
| 08 | 4 | 2, 1 not certain | **not yet**: a clock that runs backwards got through |
| 09 | 8 | 5, 2 share one red test | **not yet**: 1 got through, and the mend in 03 is about its ring |
| 10 | 3 | 3 | the third missed call was a fault and is mended by me, so somebody else confirms it |
| 05, 06, 07, 11, 18 | 0 | | not begun by me. The words of `check-p64-third.md` stand |

## Two faults, both red before and green after

1. **4ea09965b, P64.03 / 09.** A question about a ringing phone had 700 ms where 9 seconds were written, in the last second of an evening. Now it
   has all of them. The clock of the evening runs to its end meanwhile, and the story waits at the ring. `RingEdgeTest`, also with a dead phone.
2. **48e3d93ec, P64.10.** Two who rang in vain one after the other stood as three calls. `CallLogEdgesTest.twoWhoRangInARowAreTwoCallsAndNotThree`.
   Its price: a ring that no line has told of, and a missed call of the same person much later, are one call, also when somebody else rang between.

## No fault

- After a save in the middle of a call `cameFrom` is empty. The page under the call says where he is as soon as the phone is back (`PhoneFocus`,
  `CallPlace`, read), and then the call brings him back there: `RingEdgeTest.aCallThatOutlivesThePhoneTakesHimBackToThePageUnderIt`, green without
  a mend. Without such a page he has no focus, and the story still goes on. No Android test of this was looked for in depth or run.
- `DyingRingTest` (the phone dies after 0.1, 9 and 17.9 seconds of a ring) and `LockedRingTest`: green at the first run.

## Got through, or not certain

- **08, the clock of a call runs backwards** (`coerceAtLeast(from)` in `CallTrack.said`): no test. It can only happen on a road where nobody hangs
  up. The test is written: `more-tests.kt.txt`, never compiled.
- **09, whoever takes it at the first ring hears the second**: the break does not touch that rule, it only leaves `fixed` standing. A better one
  takes out `waitMs = calls.speech.pause(...)` in `answer`.
- Run alone: 08 the first of two equal lines (E1), 09 an answer lost to a second ring and 09 a closed line that never lets go (E2). The red test
  `CallsInARowTest.wheneverThePhoneDiesTheSameCallsGoOn` may belong to either.

## Suspicion, read and not seen

A ring in vain, without a question, is cut short when the next row of an evening is due within its six seconds (`fitted` in `Playback.drain`).
P64.09 promises two whole rings, P64.03 says that no wait pushes a row. The lead decides. Test: `more-tests.kt.txt`.

## Not run

E4 to E7 (32 breaks), C (8), O1 to O4 (22 of my own), `DyingCallTest.kt.txt` (the phone dies at any moment of an evening with a call, three
policies, he answers or only looks on), and `ktlintCheck`, `detekt`, `checkPurity`, `checkGenericity` on the two mends and the new tests.
