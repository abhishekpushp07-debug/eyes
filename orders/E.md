# Session E: Phases 23 and 24, and Phase 25. Branch `studio/e-23-24`

Edition 5, 25 December 2026, 04:07 (India). What holds for everybody is in `ORDERS.md` (edition 13: read "How we work from now" first); this page holds only for you.

**Phase 25 is yours after all: go on where you stood.** The page of 04:00 that took it back is withdrawn; the owner has decided that all four sessions work at once. You are the last in the chain and your branch holds the whole app, so you build Phase 25, you bring everything into `main` at the end, and you write PHASE 25 FINISHED. D does not touch its files. Its 25 rows of the ledger are yours.

Merge `studio/d-20-25` whenever it has something new.

| Worker | Part |
|---|---|
| 1, lead | The merges; the marks of Phases 23 and 24 as they become possible; P25.01, P25.15, P25.23, P25.24, P25.25; the app file for the owner |
| 2 | Playing it: P25.02, P25.03, P25.05, P25.22 |
| 3 | Measuring and packing it: P25.06 to P25.10, P25.18, P25.19 |
| 4 | Looking at it: P25.12, P25.13, P25.14, P25.20, P25.21; then P25.04 and P25.11; the two books P25.16 and P25.17 last |

How to work in it:
- Slowly enough. Seven pockets of Phase 25 got their commit between 03:38 and 03:53, as sixteen did within one minute on 24 December. A pocket of this phase is a proof, and a proof is finished when its checker has tried to break it. Take the order of point 3 in `ORDERS.md`: now the tools and the tests of this phase, inside its own files; the runs that prove the whole app (Episode 1 with everything on, Episodes 2 to 6, killed and turned, every screen on one sheet) when C and D have marked, because they would have to be run again.
- A fault in another session's phase is not yours to repair. Write it into `docs/questions/E.md` with the file, what you saw and the smallest repair; the planner routes it. Only a missing connection is yours: one small `chore: connect ...` commit with its test.
- The three rules of quality hold here more than anywhere. In this phase the number of rule 2 is the number of the whole app: bring it to 0 together with the owners of the files.
- One line for a pocket in the hand note.

## The owner's first app

Until now he has seen pictures. The first app on his own Android phone comes from you, not from C.
1. Now: build the debug app with the hub (`:app`) once, to know that it can be built from your branch and how big it is. Keep it; give it to nobody.
2. When B's join has reached your branch through C and D (without repair 27 the one thing Episode 1 asks of the player cannot be done): build it again and give him the APK as a file in your chat, with three short lines of simple Hinglish: that this is an early look with placeholder pictures and sounds, how to install the file, and what to try first. Ask him for a screen recording of his first ten minutes.
3. What he answers goes into `docs/questions/E.md` in his own words. Your watcher looks at his recording first.

The app goes to nobody else and nowhere else, and never into the repository.

## Your other points

- Your design for restoring a held pin is approved and stands on D's page; you check it when D has built it.
- P06.22 and P07.17: B has repaired how they are measured; report both numbers from your `gate/e` run.

## The end of Book 1

When Phases 1 to 25 are all `done` or `pending-device` on your branch: merge it into `main` so that every file of `main` is yours, remove the folder `.studio` from `main`, run the whole gate there once (the push to `main` also starts it on GitHub's machine), and put the link of the green run into P01.16 and P11.21. Then write into `docs/hand/E.md`: PHASE 25 FINISHED, and where the owner finds the newest app file.
