# The work, 30 December 2026, 17:12 UTC, the first evening of the new team at rest

Everybody stands still for the limit of the five-hour window and is woken just after 19:30 UTC. Each crew goes on from its own `resume/sNN.md`.

## Where it stands

- `book3/joined` holds round fifteen, code 1fdc4a617, and pages above it. The keeper compiled all of it anew on a new computer (every module, all test sources, APK, exit 0); no test of it has run here yet.
- Of 625 pockets **224 are accepted or were done before**, see `verdicts.csv`; P65.10 and P65.11 among them wait as `built` for P65.08 (decision 154). No phase is closed. Nothing has run on a real phone.
- **The older save and "Continue":** the walk is running, the keeper alone. Until its answer is here nothing is joined.
- The examiner has read 20 of the 221 done pockets, drawn by chance: 19 hold, 1 fell (P61.14, S03 has mended it, unbroken yet). His notes, the draw and his patches: `../wip/cto-exam/`. None of the patches was compiled.
- **`ledgerCheck` has never been green on `joined`** (decision 152): it does not know `back`, and `pockets.json` holds 350 of 625 orders. The mend lies on `book3/s11`, not compiled.

## Round sixteen, the keeper's first join

The list is closed: S14 `eb96de240`, S06 `efbebe47e`, S10 `380c1971e`, S09 `d4ddb712e`, and one line of `TimelineBook.kt` from S12. It lies merged on the keeper's computer, not compiled and not pushed. S06: `:sim` whole 394 tests, 0 failed; `:app`, `:ui:phone`, `:surfaces`, files and evidence never ran on it. With the round come a fresh `pockets.json` and the first real `ledgerCheck`; its findings do not hold the push back, they go to the CTO.

## In what order after the pause

1. The keeper: the walk, then round sixteen. 2. Hand-ins that are ready, at most six pockets a crew. 3. The rejects of `verdicts.csv`: S11 P65.02, .04, .06, .08, .09, .12 to .15 and P75.01, .02, .04, .20; S03 P61.14. 4. Decision 151 (a page remembers its scroll by what it shows): S14 first. 5. One rule for every tool: an answer is taken or stays open (S08, with the phone's own list of options; the timeline is S12's `74c768b5b`). 6. A picture in two `[[art]]` blocks (S07, decision 153). 7. Phase 59 closed as the first one: S13 plays its practice title.

## The first work of each crew

The serious faults first; the numbers are lines of `../AUDIT-6.md` and decisions in `../DECISIONS.md`. The exact files and the three first tasks stand on each crew's own `resume/sNN.md`.

| Wave | Crew | Phases | First work | Built, unchecked |
|---|---|---|---|---|
| 0 | session 1 | 65, 75 | keeper: the older save, then round sixteen · builder: P65.19 to .23 and Phase 75 from `wip/s11-bundle.patch` (finishing it is allowed, because the examiner works on the unchecked ones at the same time) · examiner: the 32 built pockets of S11 | 32 |
| 1 | S01 | 51, 55 | writer-2 (serious), then writer-4, reach-4, then the 25 unchecked | 25 |
| 1 | S06 | 58, 66 | its one red class, then reach-3 and reach-2 (serious; reach-2 with S09), then kill-2 | 22 |
| 1 | S15 | 72, 73 | honest-1, honest-3, writer-3 (serious), honest-4: the mends are written, `wip/s15-audit6-mends.patch`, no test ran with them yet | 17 |
| 1 | S02 | 52 | its four patches; `Device.folders` first, S06 waits for it; the nine red tests of P52.09 to .12 | 6 |
| 2 | S07 | 59 | the test of the roads over all tools (144): written, `wip/s07-now-every.patch`, never run, needs S14's `eb96de240` | 12 |
| 2 | S09 | 63 | `nothing()` proved whole, then `phrase(..)` (141), then the fault S03 found by reading: a comment under last night's post (`hand/s03-breaks-s09.md` on `book3/s03`) | 19 |
| 2 | S14 | 70, 71 | the robot in the hearing, then its 8 unchecked, then Phase 71 into the app | 8 |
| 2 | S13 | 68, 69 | senses-3 with the reading test over every question (143): red as it should be, the mend lies in `wip/s13-answers-in-reach.patch`, never run | 10 |
| 3 | S05 | 57, 60 | the 20 unchecked, two open faults | 20 |
| 3 | S10 | 64 | senses-4, senses-5, then the 21 unchecked | 21 |
| 3 | S08 | 62 | the breaks of P62.13 to .24 | 16 |
| 4 | S04 | 54, 56 | the film page after a kill: green as a patch (`wip/s04-film-page.patch`, 44 tests), it wants a breaker and the wider run; then the lost line, the wall | 8 |
| 4 | S03 | 53, 61 | four patches, `ChannelSheetShotsTest` | 1 |
| 4 | S12 | 67, 74 | P67.16 (compiles, 17 tests green, no Android test ran), .17, then its 8 unchecked, then Phase 74 | 8 |

**Who breaks whom.** The old pockets are broken by the crew that holds them now, because nobody in it built them: a new crew begins as strangers to its own branch. For what a crew builds or mends from today on, and for the pockets named in `RESTART.md` under "These want a breaker", you send this order by message; the breaker pushes his tests as a patch on his own branch and names it to the owner of the code: S14 breaks S06 · S09 breaks S01 · S07 breaks S15 · S15 breaks S05 and S14 · S08 breaks S10 · S10 breaks S08 · S01 breaks S14's compiler rules · S13 breaks S04 · S04 breaks S13 · S03 breaks S09 · S12 breaks S07 · S05 breaks S12 · S02 breaks S03 · S06 breaks S02. The examiner breaks S11.

## After that

1. When a crew has fewer than six unchecked pockets, it builds what is not begun: S12 28, S14 17, S15 17, S04 15, S01, S05, S11 and S13 13 each, S02 and S03 8 each, S06 4, S10 3, S07 and S09 2, S08 1.
2. The first phases that can be closed, because little is missing: 59, 62, 63, 64. A stranger plays the practice title `p59`, `p62`, `p63`, `p64` from start to end, then the gate pocket and the report. Closing the first phase whole teaches more than ten half ones.
3. Seven phases can be finished only with the final story: 55, 56, 60, 66, 69, 74, 75. Their machinery can be finished now.
4. Phase 75 closes only after ChatGPT's Phase 50 is passed and both books are one tree (`../BOOK2.md`: 22 places where they differ).

## What waits for the owner

- A real Android phone for one evening: nothing of Book 3 has run on one. All rows `pending-device` hang on it.
- The final story, for the seven phases above. Two readers who speak Hindi and Hinglish from home.
- In the old account the permission check refused test runs in three sessions. The new sessions may meet the same. `HANDBOOK.md`, section 8.
