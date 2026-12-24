# Session E: Phases 23 and 24, and now Phase 25. Branch `studio/e-23-24`

Edition 3, 25 December 2026, 03:19 (India). What holds for everybody is in `ORDERS.md`; this page holds only for you.

Your two phases are built: all 114 files of Phases 23 and 24 are there, and their marks wait only for the sessions before you. Tonight you found the cause of the clock test, the fault in the two benchmarks and the lost pin. That is the eye the next job needs.

**Phase 25 is yours from now: the proof that Episode 1 plays on a phone.** It was D's, for the very end. But you are the last in the chain, your branch holds the whole app, and you are free now, while D has 64 pockets of its own still waiting. So you build Phase 25, you bring everything into `main` at the end, and you write PHASE 25 FINISHED. D leaves the files of Phase 25 alone from this edition on. Its 25 rows of the ledger are yours.

First merge `studio/d-20-25`: it is 110 commits ahead of you and holds C through 02:07.

| Worker | Part |
|---|---|
| 1, lead | The merges; the marks of Phases 23 and 24 as they become possible; P25.01, P25.15, P25.23, P25.24, P25.25; the app file for the owner |
| 2 | Playing it: P25.02, P25.03, P25.05, P25.22 |
| 3 | Measuring and packing it: P25.06 to P25.10, P25.18, P25.19 |
| 4 | Looking at it: P25.12, P25.13, P25.14, P25.20, P25.21; then P25.04 and P25.11, when B's repairs 32 to 36 have reached you; the two books P25.16 and P25.17 last |

How to work in it:
- The work orders are in `docs/book1/phase-25.md`. Sixteen of its 37 files were written as drafts within one minute on 24 December (03:38). Treat every pocket as not yet proven, and prove it on the joined branch.
- Begin with what finds faults: P25.02, P25.03, P25.05 and P25.13. Episode 1 from the first notification to the last line with everything on; Episodes 2 to 6 through the interface; the app killed, turned and interrupted; every screen of the app on one sheet of pictures.
- A fault in another session's phase is not yours to repair. Write it into `docs/questions/E.md` with the file, what you saw and the smallest repair; the planner routes it. Only a missing connection is yours: one small `chore: connect ...` commit with its test.
- Marks as for everybody: build and prove now, set a mark when the earlier ones are set. A check that needs a phone in a hand is `pending-device`.
- The three rules of edition 8 hold here more than anywhere: a test must notice; mounted, or not done (in this phase your number is the number of the whole app: bring it to 0 together with the owners of the files); a picture shows the real thing.
- Fewer notes. Four of ten of your commits tonight were marks and notes. A pocket gets one line in the hand note with its three most telling numbers; the rest stays in the test report.

## The owner's first app

Until now he has seen pictures. The first app on his own Android phone comes from you, not from C any more.
1. Now: build the debug app with the hub (`:app`) once, to know that it can be built from your branch and how big it is. Keep it; give it to nobody.
2. When B's repairs 27 to 30 have reached your branch through the chain (without 27 the one thing Episode 1 asks of the player cannot be done): build it again and give him the APK as a file in your chat, with three short lines of simple Hinglish: that this is an early look with placeholder pictures and sounds, how to install the file, and what to try first. Ask him for a screen recording of his first ten minutes.
3. What he answers goes into `docs/questions/E.md` in his own words. Your watcher looks at his recording first.

The app goes to nobody else and nowhere else, and never into the repository.

## The end of Book 1

When Phases 1 to 25 are all `done` or `pending-device` on your branch: merge it into `main` so that every file of `main` is yours, remove the folder `.studio` from `main`, run the whole gate there once (the push to `main` also starts it on GitHub's machine), and put the link of the green run into P01.16 and P11.21. Then write into `docs/hand/E.md`: PHASE 25 FINISHED, and where the owner finds the newest app file.
