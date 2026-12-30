# P64, the screens, worker B of crew S10 (stopped by the limit, 30 December, 17:10 UTC)

**No pocket has a verdict. No break was noticed or missed, because no group of breaks ever ran to the end.**
Three runs ended with tests, of `:apps:calls` and the call, clock and errand classes of `:ui:phone`. `:app` was never built here.

| Run | Tree | Tests | Red |
|---|---|---|---|
| 163914 | both mends out | 120, only `:apps:calls` | 4, three of them by faults in the tests |
| 164430 | both mends out | 164 | 4, see below |
| 165019 | both mends in | 163 | 1: `RingWaysTest.everyWayOutIsWholeOnTheSmallestPhone` |

| Pocket | State |
|---|---|
| 14 | open. Mend "a ring takes the keyboard away": red without, green with. Whoever checks 14 must not be B for that part |
| 12 | open. Mend "a tap on the receiver": red without, green with. A second fault found, its mend is WIP, see below |
| 13, 15, 16 | not begun. `NeedsTimeTest` (3 tests, 15) ran green, never red |

## A fault in P64.12: on 360 x 568 the last ways out of a ring are cut
Seen red in run 165019. "Let it pass" is 11 dp high with ordinary letters and 0 dp under a name of two lines. "Message" is 15 dp under
such a name, and at 2.0 it is 37 dp, or 0 under such a name. "Let it pass" stands only where no clock runs, so it hits whoever uses a
screen reader. If a story offers nothing but letting it ring, such a player stands still for good (thought through, not played).
**The mend is WIP and was never compiled:** in `RingRail.kt` the two ways between the words and the receiver give, not the keys.
The test was widened after the red run (three languages, words as well) and was not compiled in that form either.

## Traps
- `Modifier.size` as the root of `onPhone` is stretched to 412 x 915. Put a `Box` around it.
- `hasVisualOverflow` says yes for whole short words here. Measure lines and height (`isWhole` in `RingWaysTest`).
- A ring is deaf for 400 ms. A test that taps before that proves nothing.
- `quick.sh` finds no jars on this computer: ktlint and detekt did not run on any of these files.

## P64.16, "on hold" while a real call rings (read in the code, not run, nothing built)
Seen: nothing. No word for it in `P64Words`, and the room does not change. Heard: `CallVoice` loses the voice and takes it again as soon as it may.
Whether the story stands meanwhile was not looked up. A real call over the whole screen puts the app away, and that is the ordinary pause.

## Next step
1. `g.sh :apps:calls:testDebugUnitTest :ui:phone:testDebugUnitTest --tests '*CallWhileBusyTest' --continue`: is the small-phone mend green?
   Then the pictures `call-in-*` must be unchanged. `aPhoneThatLocksAndRingsAtOnceIsAnsweredLikeAnyOther` is new and never ran.
2. `batch.py docs/book3/wip/s10-n2-breaks.json phone1`, then `docs/book3/wip/s10-b-breaks.json` x1 to x6 (the old calls1 and calls2 with B's own, 38 breaks).
3. `wip/s10-n2-ScratchLookTest.kt.txt` back to `app/src/test/kotlin/studio/app/ScratchLookTest.kt`: look at the ring and the chip at 360 x 568, font 2.0.
