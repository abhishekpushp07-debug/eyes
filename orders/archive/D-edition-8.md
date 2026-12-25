Kept as it was until 25 December, 16:20.

# Session D: the line. Phases 20, 21 and 22, branch `studio/d-20-25`

Edition 8, 25 December 2026, 14:40 (India); new is only the next part. What holds for everybody is in `ORDERS.md` (edition 14); this page holds only for you.

**New at 14:40: the gate of Phase 20 in one go.** Nine red runs, and each showed one fault only, because Gradle stops at the first. That ends now.

1. **One run shows everything.** In `.github/workflows/gate.yml` the one line becomes, letter for letter, `if ! ./gradlew --no-daemon --continue gate :app:checkNativeLibsRelease \`. B and C make the same change, so the merges stay clean.
2. **Two steps would have been red after the one you see.** Claude's computer has run the whole gate with `--continue` on `bf81b865` (`git show origin/check/gate:docs/checks/gate.md`, first section): 2,387 tests green, all pictures match, three red steps. The benchmark: repaired by you. `:ledgerCheck`: repaired by you at 14:29; but it had stopped at that row before it looked at any other, so run `./gradlew :ledgerCheck` once on your machine now. **`:engine:koverVerify`: 89.29 of 90 percent.** No test of `:engine` names `VisibleClock` or `VisibleToolOptions`. One test for each, in `:engine`, closes it; both carry answers of the player, so let them be tests that notice.
3. **P20.09.** The 16 ms stay, and your change of 14:30 is better code; keep it. But `PickerFrameTest` measures in the middle of all the other tests, after three warm-ups. Put `PickerFrameTest.measureSixtyPinsFromPreparedOwnerToFirstLayout` into `clockMethods` in `StudioClocks.kt`, under `:apps:evidence` (its base task is `testDebugUnitTest`, as for `:app`), and warm up ten times, as the eight other budgets are measured.
4. Then one push to `gate/d`. All that is still red stands in that one answer.

**From 13:55.** C79: as you say, your nine pictures stay as they are during your gates; C records its own on `repair/c`, and E the whole app once at the end. One small thing of yours: in `docs/ledger.csv` the note of P21.13 holds a comma and makes seven fields of six; put the whole note into quotation marks.

You have carried the project alone since nine this morning: thank you. 101 pockets are open in Book 1, and every one of them hangs on a single pocket of yours: **P20.25, the gate of Phase 20.** Behind it 39 of your own wait, most of them proven already in your hand note.

1. **The gate.** Six hosted runs were red; the last one only in `:app:testDebugUnitTest`. Run the test tasks of the modules you changed on your own machine before you push to `gate/d` again. B is teaching the hosted gate to print the names of the failed tests (repair 73, on `studio/b-08-13`): when it is there, take that one file, `.github/workflows/gate.yml`, and nothing else. After three more red runs write the names of the tests and what you tried into `docs/questions/D.md`, and go on with 2 meanwhile.
2. **The marks of Phases 21 and 22.** What is proven in your hand note is not proven again. As soon as P20.25 is marked, set the marks in order, many in one commit. **One hosted run may serve P21.25 and P22.25 together**, when both phases stand on the same commit.
3. **Merge nothing until PHASE 22 FINISHED.** B and C repair on branches of their own, begun from yours; E brings everything together. If B or C writes a line into `docs/questions/D.md` of its branch about a file of yours, answer in your own questions page.
4. **P07.17**, your question of the morning: right not to loosen it. It is judged on the hosted gate, where it has passed on `gate/c`; do not chase it on your own machine. **P12.11:** your picker's handle is the model for the kit's sheet now; B makes one shape of the two.

| Worker | Part |
|---|---|
| 1, lead | The gate; all marks |
| 2 | What is still open of Phase 20 and its phone walk |
| 3 | Phase 21, search, files and the clock |
| 4 | Phase 22, compare, cross-examine, the day page |

When Phases 20 to 22 are marked and pushed, write into `docs/hand/D.md`: PHASE 22 FINISHED. You wait for nobody. Afterwards, **if you are free:** play Episode 2 on the joined phone through its proofs, from the first notice to the last line, slowly, as somebody who has never seen it, and write down every moment in which you did not know what was wanted of you.
