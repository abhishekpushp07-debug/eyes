# The work, 30 December 2026

Everything of the last team is on GitHub. Nobody of it works any more.

## Where it stands

- `book3/joined` holds round fifteen, code 1fdc4a617. It is green: the pure modules 4,726 tests, 0 failed; all twenty Android modules 4,750 tests, 1 red (`ChannelSheetShotsTest`, S03, green alone); `:app` 444, 0 failed; guards, seams, API pages, APK.
- An earlier APK (round fourteen) was opened on an emulator with Android 11: installs, the library opens, a practice title starts, an answer moves the story on, "Continue" is there after the app was killed, no crash. **Never on a real phone.**
- Of 625 pockets **222 are done, 225 built and not accepted (four of them sent back with red tests: P52.09 to .12), 21 wait for a phone, the story or a build, 157 not begun.** The table by crew: `../RESTART.md`, where `built` includes `back`. No phase is closed yet.
- So the largest pile is not missing code but **unchecked** code. That is the first campaign: 225 built pockets broken by strangers, judged by you, in batches of six.

## Round sixteen, the keeper's first join

**Before the round, one question about round fifteen:** its APK starts a new story, is killed and goes on without a crash. But over an **older save** "Continue" is not proved: the conversation had not come after three and a half minutes, on a computer that ran tests beside it; round fourteen went through. The keeper walks this first and alone. If it is a fault, it is the most serious one we have, because a player would lose his evening by an update.

What stands above round fifteen on the branches, by the word of the crews (14:52 UTC):

| Take | What it is | What ran | What must run before it is joined |
|---|---|---|---|
| S14 `eb96de240` | the board of cross-examination keeps what he laid (kill-1, serious) | `:surfaces` whole 1,361 tests, 1 red, the known one; 26 walks in the app; guards | `:app` whole, apiCheck |
| S06 `a5c2748d9` | an action that names a text message or an unknown number can be answered (reach-1, serious); a list of apps must hold everything the title uses (honest-2, 145) | compiler 1,572, command line 319, panel 133, chat 849, the robot 394 with **4 red** (`WaitPolicyTest`: its sample title lists no evidence app) | the mend of one line, `wip/s06-m-written-title.patch`, then `:sim`, `:app`, `:ui:phone`, `:surfaces`, files, evidence, guards |
| S10 `380c1971e` | a call has the voice again after another app took it (together-3); five tests for the sound bench | the mend red before and green after; three guards, narrow classes, 0 failed | `:surfaces`, `:app` and the calls whole |
| S09 `d4ddb712e` | silence is an answer (`nothing()`, 141) | five walks and `:ui:phone` whole, 750 tests, one commit earlier | everything: guards, apiCheck and tests on the hash itself |

Your first verdict can be P62.07: S10 has broken it (34 breaks on S08's bench, five new tests, no fault left) and calls it done; S08's ledger still says `built`.

Nothing else is ready. What lies on the branches of S02, S12, S13 and S15 above round fifteen has had only narrow runs and no `JOIN`; S02's `023b8e2e1` was a slip and is taken out again by `2058d11be`.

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
