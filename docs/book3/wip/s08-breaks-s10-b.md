# S08 breaks S10, part b: stopped by the CTO, 52 of 115 breaks have run

30 December 2026, base 885730c5d, branch s08-break-s10. Each break ran alone, in a copy, against 89 classes of `:engine` (477 tests) and 12 of
`:sim` (28 tests); whole code first: 505 tests, 0 red. Nothing is mended and no code is changed. New tests: `s08-breaks-s10-b.patch`.

| Pocket | Ran | Noticed by the tests that stood | Only by new tests | No harm | Open | Verdict |
|---|---|---|---|---|---|---|
| 03 | 20 of 20 | 18 | 0 | 1 | 1 | **does not hold**: faults 1 and 2, and question 1 |
| 10 | 16 of 16 | 12 | 4 | 0 | 0 | **does not hold**: faults 4 and 5 |
| 02 | 16 of 16 | 15 | 0 | 0 | 1 | no fault found; no verdict while one break is open |
| 04 | 0 of 12 | | | | | not begun |
| 09, 08 | 0 of 13, 0 of 12 | | | | | no break ran; fault 3 was found on the way, so 09 and 08 do **not** hold |
| 05, 06, 07, 11 | 0 of 7, 5, 7, 7 | | | | | not begun |

The two mends of 10ca5f845 do what they say: 10 put back as it was turns `CallLogEdgesTest` red, and each part taken out of 03 `RingEdgeTest`.
Both stop short of the case beside them (faults 1 and 5).

## Faults, all red on whole code (tests in the patch)
1. **P64.03, `ClockTrack.kt:49`.** The question is the first thing on the line, the evening ends while the phone still rings: it runs out behind
   the ring. Played from a written script: it rings from second 3, at second 60 the story says "Not now." for him, and when he picks up his
   first words have been said. `last` spares only a question about the ring, not one behind it. `StillRingingTest.aQuestionBehindTheRing...`
2. **P64.03, `ClockTrack.kt:180`.** A lock screen in the middle of a call: the evening runs on behind it (`calls.line != null` is meant for a
   ring). After ten minutes the evening is gone. Rare; the compiler allows such a script. `LockInACallTest.theEveningStands...`
3. **P64.09 and 08, `CallPlayback.kt:142`.** The phone dies on that lock screen: she was on the line, and after the unlock it rings again.
   P64.08 promises the same state after a restore. `LockInACallTest.whoeverWasOnTheLineIsNotRungAgain`
4. **P64.10, `CallFold.kt:114`.** Two rings of one person and "2 missed voice calls": the list shows 1 and 2, that is three.
   `MissedTwiceTest.twoRings...`
5. **P64.10, `CallFold.kt:114`.** He refuses Ravi at 21:01, talks with Maya, misses Ravi at 23:00: the chat says so, the list has only the refused
   call and the badge stays at 0. It is the price named in `check-p64-fourth.md`, and for a refused ring it is too high. Read, not run: before
   the mend this case was right. `MissedTwiceTest.whoeverHeRefused...`

Question 1, for the lead: a ring in vain with the next row due soon rang 700 ms and not 6 seconds (`Playback.kt:274`). It was a suspicion of
the fourth reader, now it is seen. P64.09 promises two whole rings, P64.03 says that no wait pushes a row. `StillRingingTest.aRingInVain...`

## Which breaks
- **03** noticed: E4 to E7, O1 to O4 as far as they are 03 (9), and nine of my own: ring behind a page, ring after a dead phone, the fuse on the
  ringing screen, a ring seen late, every question outlives the evening, two rows of one minute, recap, real time comes back, lock screen.
  No harm: a stretch that does not divide by its minutes. A row comes early by at most as many milliseconds as the evening has minutes.
  **Open**: a ring that he has not seen yet dies with the evening (`limit.takeUnless { rings && (seen || asking) }`), no test. Mine was wrong,
  he had seen the ring already, so it is not in the patch.
- **10** noticed: E4.7, E5.6, E5.7, E6.6, E6.7, E7.6, E7.7 and five of my own. E7.7 did not compile twice; mended it ran on three classes only.
  Only by `MissedLaterTest`, each red with its break: the line goes to the first of two rings; a missed call goes into one that he took; after a
  refused and ended call the next missed one is not told; a refused ring is counted twice.
- **02** noticed: E4 to E7, O1, O2, O3, O4 (10), and five of my own: slow phone, a paper or a code in the last millisecond, looking into
  another chat, let it pass while a clock runs. **Open**: a timeout that comes too late falls on the next question (`SessionClock.kt:15`), no test.

## Not tried
All of 04, 05, 06, 07, 08, 09 and 11 by breaks. The lists are written: E4 to E7, O1 to O4 and C in `s10-n1/breaks.json`; my own lie only in the
scratch folder of this session (`b10/own.json`, `b10/make.py`, `b10/r.py`) and may be lost. The new tests are not linted and never ran in Gradle.
`DyingCallTest.kt.txt` and the clock that runs backwards (`more-tests.kt.txt`) were green once on whole code; neither ran against a break.

## For whoever goes on
`cp.init.gradle` writes jars that `testClasses` does not build: put `build/classes/kotlin/main` in their place. The copy also needs
`script/*/src/test/fixtures`, `script/compiler/build/fixtures` and `build/titles` (`p.sh compileTitles` and the two fixture tasks), otherwise 396 of
505 tests are red for a missing file.
First step: a right test for the open break of 03, then the one of 02, then the twelve of 04.
