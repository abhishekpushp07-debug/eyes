# S10 breaks the sound bench of S08 (tree of 3ce818f3f, 30 December, 19:50 to 20:38 UTC, cut short at the CTO's stop line)

## The rooms rule of the compiler (P62.07: 08dd08d3b, ac4eb55e4)
15 breaks, each in a run of its own over the 38 tests `*Sound*` of :script:compiler: S08's seven (`mend`, those on moved lines written anew) and
eight of mine. **11 noticed, 4 not.** Three new tests in `SoundRoomsTest` notice those four: red with each break, green on whole code (41 tests, 0 failed).
- `notes.all` made `any`, and one lost recording spoils an answer of two: `anAnswerOfTwoRecordingsNeedsOneThatHeCanLayBesideHis`.
- The words of other rooms counted in every form: `theWordsOfAnotherRoomSpoilOnlyTheQuestionThatShowsThem`.
- Any answer with a flag taken for one that opens his road: `anAnswerThatHasNothingToDoWithHisRoadTakesNothingFromHim`.
After the green run one long line of `SoundRoomsTest` was split; it has not been compiled since. The breaks: `wip/s10-breaks-s08/rooms-rule.json`.

**Faults, for S08, not mended.** Both are red on whole code in `wip/s10-breaks-s08/rooms-red.patch` (2 tests, 2 red).
1. `Shown.kt:114`: a good story is refused. The third recording comes under `% IF -LATE`, an answer that can set LATE follows, and the question
   stands under `% IF -LATE` too. Whoever is asked has the third one, and the writer reads "Only the right recording has surely come". An answer
   can end a road under a flag that is not set, and never open it. `carried` and `seen` ask the same rule for hours and for his recording.
2. `RoomKeys.kt:25`, small: a wrong option that names his own recording and one that comes later has no key, and nobody says so.
No fault: one target in two options is refused already (BIND_TARGET_SHARED). **Verdict: not confirmed, because of fault 1.**

## The bench on the screen (P62.14 to P62.20), on the desk
Whole code: 181 tests, 0 failed. Of S08's ten groups **one ran whole, g1: 16 breaks, 16 noticed** by 25 red tests of S08.

| Pocket | broken | noticed | verdict |
|---|---|---|---|
| P62.14 | 4 | 4 | not confirmed: g2, g3, leak1 to 3 and my own breaks did not run |
| P62.15 | 0 | 0 | not confirmed: nothing ran |
| P62.16 | 7 | 7 | not confirmed: as P62.14 |
| P62.17 | 2 | 2 | not confirmed: fewer than three ways |
| P62.18, P62.20 | 0 | 0 | not confirmed: nothing ran |
| P62.19 | 3 | 3 | not confirmed: g4 to g7 did not run |

## What did not run
- g2 was stopped at 20:38 before it had a result: it counts as not run. Nor did g3 to g7, leak1 to leak3 (85 breaks with g2). `r1` holds only breaks of the others.
- My 23 breaks for P62.14 to 16: `wip/s10-breaks-s08/bench-own.json`, groups x1 to x3. They fit the code and have never been compiled.
- `wip/s10-breaks-s08/bench-touch.patch`: nine tests for what I expect x1 to x3 to get past. **Never run on whole code.** Beside g1's breaks 8 were green
  and one red by its own fault (the window on the map); that one is rewritten and has not run. So they are not in the tree.
- No Android, no picture was looked at, no whole gate.

## For whoever goes on
`desk.sh` is not free of the Android lock: `look.sh:6` takes `/tmp/book3-gradle.lock`. The first run took 8.5 minutes after 11 of waiting, g1 six with its wait.

# 31 December: the three pieces of `s08-for-the-breaker.md`

**The practice title, 9f293f52e: confirmed.** 5 breaks, 5 noticed. Two speakers exchanged, and a name in a mark: `everyNoteBelongsToSomebodyAndTheLastNameChangesTheEnd`. The bell a minute late:
`theChatSaysTheSameLengthsAndTheSameHourAsTheBench`. No answer sets {JORY} (SEMANTIC_FLAG_NEVER_SET), another cut asked for (BIND_BENCH_INVALID): the compiler itself. Played with the words only: the fifth answer puts the
second note on the porch, Jory says he is in the mill, so the sixth can be known.

**The note under a phone call, ce4eff6a7: not confirmed yet.** 7 breaks, 3 noticed by `OneVoiceTest` (n1, n3, n6). Not noticed on that commit: a loss for good that keeps `focusHeld` (n2) and a refusal kept for ever (n4); S08 says that
its newer head has a test for each, not checked by us. Not noticed and open: `P62Wiring.kt`, twice, `comesBack == true` made `!= null` (n8): the strip under a call that was there first would stop after half a second again, and no test of `:app` sees it.

**The late answer, 5d95a7ec1: not finished.** 12 breaks written, the 3 of group La ran together: 2 tests red (`ofTwoPressesWhileItIsBusyTheLastOneCounts`, `losingTheVisibleDirectoryBetweenTapsRevokesEveryAction`), 62 tests. Probably not noticed:
`UnlockPlugin.kt`, `!frame.stillAsks(index)` made `request.interaction != frame.interaction`; to be run alone. Groups Lb, Lc and Ld did not run. The breaks: `wip/s10-breaks-s08/late.json`.
