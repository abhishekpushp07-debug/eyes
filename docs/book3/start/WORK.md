# The work, 30 December 2026, 21:25 UTC: everybody stands still for the limit

The second window of the new team (19:42 to 21:25) is used. **All were woken at 01:12 UTC, 31 December, and work on the acceptance line (decision 174).** Each crew goes on from its own `resume/sNN.md` and its line below.
During the rest the long runs go alone on every computer; their logs are read first after the waking.

## Where it stands

- `book3/joined` holds **round sixteen**, c061057d2 (code tested on 035102482), since 19:46 UTC: S14 eb96de240, S06 efbebe47e, S10 380c1971e and S12's one line on round fifteen. Android, twenty modules: 4,769 tests, 2 red (S03's picture; `StrandsTest` 2.0099 of 2 ms). Pure modules with the titles: 4,730, 0 failed, 1 skipped. Guards, seams, API pages, all test sources and the APK green.
- **Round seventeen** is `book3/round17-trial` 36dbfda01: S05 18e7bc1f1, S15 650cffe0a, S03 fcc1da423 and the `surfaces/` part of e902d7ced, S11 5db436715 (161) and 9942ba597 (168), the ledgers of S03, S05, S13, S15 and S02. **Android, twenty modules: 4,809 tests, 0 red** (250b57908, 21:12 UTC), `StrandsTest` 11, 0 failed; the pure modules run alone; two small reds of the first step (two words in a comment of S03, four lines of the API page of S15) are mended in 36dbfda01, guards and seams green there. The pure part of the run will show the same red once more: known.
- **Round eighteen** begins with S09 c182496a7 (`:app` whole 455 tests, 0 failed, 4 skipped; kernel, model, engine 2,316 and compiler, command line 1,901, 0 failed; guards green; the other modules run in the rest).
- Handed in, not judged: P65.04 with P75.20 (2395b8887 on the trial: 14 and 18 breaks). Judged when `ledgerCheck` has been green on `joined` once.
- **"Continue" with an open reply (161):** the fault shows on joined two times out of two on the emulator. With the mend 5db436715 the options stand there, two of two (161). It and 9942ba597 (168) lie on top of the trial.
- **All 221 pockets that stood as done are read** (171, `wip/cto-exam/AUDIT-DONE.md`); the examiner's script runs his 23 patches and 50 breaks in the rest, after the keeper's run (`proof.tsv`).
- **Phase 59 was played by a stranger and stays open** (170, `phase-59-walk.md`).
- The count is made by `count.py` only. No phase is closed. Nothing has run on a real phone.
- **detekt on joined, per module** (`:surfaces` and the modules not named were not looked at); each crew mends its own with its next commit: S06 `OpenedChatTest` 60, `GroupSavesTest` 65 69, `MessageAnswerTest` 178 193, `LockCheckTest` (length), `RightLockTest` 14 43 45 69 · S10 `CallErrandWalkTest` 193, `CallVoiceTest` 179, `CoveredGlassTest` 261 266, `RowMenu` (length) · S04 `LiveConversation` 54, `LiveFilm` 126, `MediaReservation` 49, `PhotoBubbleView` 54 · S01 `StoryAssets` 16, `BindingWriterRandomTest` (length) · S02 `StoryNotesTest` 31, `AbuseRunTest` 180 · S03 `ThreadRow` (length), `MessageActions` 118 · S13 `PlaceWalk` 166 · S15 `EndingReport` 75.

## In what order

0. Decision 174: the acceptance line. 1. The runs of the rest are read, round seventeen is joined. 2. The walls: S13's last lines, S11's 161 and 168. 3. Hand-ins, the ground pockets first (165): P55.01, P55.08, P58.12, P60.02, P70.06, P53.15, .17, .18, P53.21; what stands on a ground that is not in by round eighteen goes to `built`. 4. Phase 59 closed, then 62.

## Small things owed, by crew (rows and tests; with the next commit)

- S01 P55.05: name the run without a red one (bf4f2eb92), not the one with five.
- S03 P53.02: the test `wip/cto-exam/P53.02-a-phone-in-a-hand-needs-no-name.patch`; P53.03: say which of three breaks was not noticed.
- S04 P54.07: the refusing is done by the compiler (P54.08), not by `intake.py`; say so.
- S07 P61.22: "the verb is asked of S01" is settled. P61.21 is `built` until P61.14 and P61.15 are done.
- S06 P58.14: `wip/cto-exam/P58.14-the-word-that-confirms-comes-into-sight.patch`: "Confirm" comes into sight by itself, mended once in `AnswerPrompt.Show` for all pages (167); stays done. P58.20's row says `pending-device`.
- S05 P57.18: at letters of 2.0 the reason why the door stays shut stands beside its button. P60.01: `RoundCommandTest` is in no folder, name the test that holds it.
- S14 P71.07: `QuotesTest` is `QuotedTest` now. S08 P62.11: the order wants half a millisecond of delay, the code has none on purpose: say so in the order. S09 P63.33: `StatedFindTest` does not exist, name the three that hold it.
- S02 P52.19: `AlsoTold.kt:55` (P61.19) and `Timelines.named` (P67.03) name by the written cast, not by the names of the phone.
- S13 P68.14: say that it proves the same names and the same world, and that the finger is proved by `PlaceAnswerTest` and `PlaceWalkTest`.

## The first line for each crew after the waking

The rule of 171 holds for every hand-in: who calls it in the real app, what it says when it finds nothing, how it looks at 360 x 568 with letters of 2.0.

| Crew | Head at rest | First |
|---|---|---|
| S01 | c68f3459b | the runs on 358ecd2a4 and ec095092d read, JOIN one of them (its last JOIN is a0362c39a), P55.17 handed in; P51.22: the words under a picture in an old conversation, which the compiler takes and the phone does not (S09's patches, `wip/s09-breaks-P51.22*`); then P55.01 and P55.08 handed in, for P55.09 stands on them; then what holds a release and what is "not counted" (157, 158) |
| S02 | 405f32fe0 | the walk over three phones is green in all seven ways, one with the phone's own reader switched on: a stranger breaks it; the folder rule (25610bb7f), then `Device.folders` finished (`wip/s02-d.patch`: apiDump, Android and breaks are missing) and handed in, S03 and S06 wait for it; P52.19 (`Timelines.named`, `AlsoTold.kt:55`); its whole run waits for the owner's yes |
| S03 | 8c8fb3892 | the JOIN with the first touch (edd1fae23) after `:app` whole; P53.21's row and P53.15, .17, .18, for P53.23 stands on them; P61.14 again: S02 broke it, `LogViewer.gap()` in `apps/files` sorts two hours without their night (18 breaks, 2 lived); `wip/s03-restless-phone.patch` goes onto the branch, the old line of `ClockDeliveryTest` changes (173) |
| S04 | 27baec4ae | P54.21 broken by S13 and handed in (an old saved list crashed the evening at every start, red 4 of 4, mended in 5eecd9632); **P56.08: a release with holes stays green** (`wip/s04-breaks-p5608.patch`); S13's P69.13 broken in the compiler's half: 21 rules, 16 noticed; the typed answer in the second language |
| S05 | 82aa3a658 | P57.20 is mended (7bd8a5d2d, read by the CTO): S15 breaks it, then handed in; P60.02: a tap tonight deletes last night's tap with the same line number (`wip/s15-breaks-s05.md` on `book3/s15`), then handed in, for P69.11 stands on it; then P57.13 (a file put back counts twice; the sentence before the yes), the 20 breaks of P57.19 that have not run |
| S06 | 2c1817c90 | P58.12 is ready for S14 (eba669bb8, `wip/s06-p58.12-for-the-breaker.md`), then handed in, for P58.16 stands on it; two red rows wait for S10's yes (`wip/s06-w2-5-for-s10.patch`: after library or kill a question he has seen waits for the chat again); the last paper with a call and a kill; P58.14's "Confirm" comes into sight by itself |
| S07 | 1bb67619f | `ToolMemory` takes a saved list apart with unchecked casts, as S04's films did: an old save after an update of the app must open, red first; then **the way to close Phase 59** (170): 2, 3 and 6 of the walk are in 5f9bdaef2, a stranger breaks them; 4 (the page that says where can be shown), 5 (the notes are heard), 7 (after the bad end "Play" plays), 9 and 12 lie half done as patches; then a helper of S08 plays it |
| S08 | 8f2342f09 | the late answer in the nine tools and at the phone's own options; the rooms rule refuses a good story (`Shown.kt:114`, S10's breaks in `hand/s10-breaks-s08.md`): its mend, then handed in; then a helper who has not read decision 170 or the walk plays p59 as the second stranger, when S07 and S13 are ready |
| S09 | 3bb3b332e | its JOIN on c182496a7: read the rest of the run first; then **P63.09 (173, serious): a vanished story whose words come back on one road only**, S03's two patches, and the five ways in which a release says yes to a story that stands still (red tests saved); nobody opens `titles/tareekh`, not its bindings either; then the rows of every answer; `nothing()` and `phrase(..)` (158) |
| S10 | f3df24d13 | read the run on f3df24d13, then the JOIN; P64.03, .08, .09 and .10 did not hold when S08 broke them: five faults with red tests (`wip/s08-breaks-s10-b.md` on `book3/s08`); yes or no to S06's `wip/s06-w2-5-for-s10.patch` |
| S11 | 6aa8f12c9 | 161 (5db436715) and 168 (9942ba597) lie on top of the trial of seventeen; the table of fifteen places that ask the live story while drawing; `BookSearchTest` alone; each key of `rememberBottom` proved or taken out; then P65.04 with P75.20 handed in; then P75.02, .04, .14 |
| S12 | f1e087dde | its app checks on 8aa9e4ebd and the JOIN; then P67.16: S05 ran 26 breaks, 9 noticed by no test, and one fault for the player: his bracket vanishes without a word (`NightMemory.kt:62`); `ViewState.Player.night` with S02: S02's yes or no |
| S13 | cf78c206c | the five rules of P69.13 that nobody noticed when S04 broke them; **the wall of every title: the last lines of an evening with large letters** (170, `SessionEnding.kt`), `:app` whole, the JOIN; then 172 in two commits; then the closer picture |
| S14 | 1a4b523e0 | breaks S06's P58.12 first (eba669bb8); two red in `RobotInTheRoomTest` (its story is refused by the new rule of P70.10); half done in `wip/s14-hush.patch` and `wip/s14-files.patch`; P70.16 and P70.10: who calls `rise()` on every road out of the room; the room folds by free height, not by letters; S03's `CoachedSurface.kt` merged; then P70.06 handed in, for P70.15 stands on it; P70.22; its whole run waits for the owner's yes |
| S15 | 6bcf76786 | **P72.07: a question about a picture that lies only on the other phone gets a green light and he stands still** (three red tests, 18 breaks, 3 noticed); then the picture named like a word (11f3f5b2c) broken by a stranger and handed in; P72.09 and P72.10, then P72.14, P72.13, then `exhibit` and `chain` in the case file (169); the two small ones of 168 |

## The first work of each crew, as the last team left it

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

## Owed from the examiner's proof of 31 December, 01:46 UTC (small, each at the next touch of that code)

- S13 P69.08: the walk may compare a world with itself and nobody notices: one changed story that must come out different.
- S15 P73.19: "an old road that tells another story counts as exact" has no test; a question he never came to gives a cut to the start, and the order says nothing. Before P73.20 uses it.
- S06 P58.03: cold and alone the first look at 2,000 pictures takes 47 to 55 ms, the limit is 50; 40 ms of it is reading the table. P58.14: S06's own `SmallSheetTest` is the test to keep.
- S03 P53.02: the examiner's test is a gift (`docs/book3/wip/cto-exam/`), without it the break lives. S11 the same: P65.03, .08, .09, .13, P75.14.
- S11 P65.14: a deadline before the first window, and an order that ends with no option, both get a yes: red twice.
- S14 P70.06: a test for two claims in one sentence and for the order of two floors. P70.18: papers lie open at once after the breath, green in two classes.

## After that

1. When a crew has fewer than six unchecked pockets, it builds what is not begun: S12 28, S14 17, S15 17, S04 15, S01, S05, S11 and S13 13 each, S02 and S03 8 each, S06 4, S10 3, S07 and S09 2, S08 1.
2. The first phases that can be closed, because little is missing: 59, 62, 63, 64. A stranger plays the practice title `p59`, `p62`, `p63`, `p64` from start to end, then the gate pocket and the report. Closing the first phase whole teaches more than ten half ones.
3. Seven phases can be finished only with the final story: 55, 56, 60, 66, 69, 74, 75. Their machinery can be finished now.
4. Phase 75 closes only after ChatGPT's Phase 50 is passed and both books are one tree (`../BOOK2.md`: 22 places where they differ).

## What waits for the owner

- A real Android phone for one evening: nothing of Book 3 has run on one. All rows `pending-device` hang on it.
- The final story, for the seven phases above. Two readers who speak Hindi and Hinglish from home.
- In the old account the permission check refused test runs in three sessions. The new sessions may meet the same. `HANDBOOK.md`, section 8.
