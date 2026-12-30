# P64, a fourth pair of eyes: stopped by the CTO's pause, no verdict yet

State of 2026-12-30, 12:25 UTC, on fd26fdcfc. **Not one break has run. 02, 03, 04, 08, 09 and 10 stay as they were.**

Green on this tree: `:script:model:test` 392, `:script:compiler:test` 1512, none failed. `:engine:test` and `:sim:test` were stopped before
they had a result.

## Ready, not run

- `wip/s10-n1/breaks.json`: 64 breaks in eight groups for `batch.py` (names in `breaks.txt`). E1 to E7 are the engine, C is 05, 06, 07 and 11.
  27 come from the lists A and B of the third reader, 37 are new, and every place was found once in the code. Whether each compiles is not known.
- `LockedRingTest` (from `s10-w1.patch`), `RingEdgeTest` (3) and one test in `CallLogEdgesTest`: written, never compiled.
- `wip/s10-n1/DyingRingTest.kt.txt` for `:sim`: the phone dies after 0.1, 9 and 17.9 seconds of a ring of 18. Never compiled.

## Two suspicions, read in the code and not seen red

1. **P64.09 / 03: a ring in the last second of an evening.** A question about a ringing phone dies with the stretch (`ClockTrack.spentAt`,
   `within`), so he has one second to pick up, although `ring = 6` promises 18 seconds. A ring without a question rings on.
   `RingEdgeTest.aRingInTheLastSecondOfAnEveningKeepsAllItsRings`; mend `mend-ring.py`. P64.03 says that a question dies with its stretch: the
   lead decides whether a ring is the exception.
2. **P64.10: two people ring one after the other**, then come the two lines that say he missed them: the list shows three calls.
   `CallLogEdgesTest.twoWhoRangInARowAreTwoCallsAndNotThree`; mend `mend-log.py`.

Neither mend is applied. Whoever applies one does not confirm that pocket.

Read, no test: after a restore in the middle of a call `cameFrom` is empty, so he lands on the home screen and not in the chat he came from.

## Next

`p.sh :engine:test --tests '*RingEdgeTest' --tests '*LockedRingTest' --tests '*CallLogEdgesTest'` without the mends, to see 1 and 2 red or wrong.
Then `:engine:test :sim:test` whole, then `batch.py docs/book3/wip/s10-n1/breaks.json E1 bash tools/book3/p.sh :engine:test :sim:test`, and so on.
