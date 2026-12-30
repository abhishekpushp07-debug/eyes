# The work, 30 December 2026, 17:12 UTC, the first evening of the new team at rest

Everybody stands still for the limit of the five-hour window and is woken just after 19:30 UTC. Each crew goes on from its own `resume/sNN.md`.

## Where it stands

- `book3/joined` holds **round sixteen**, c061057d2 (code tested on 035102482), since 30 December, 19:46 UTC: S14 eb96de240, S06 efbebe47e, S10 380c1971e and S12's one line on round fifteen. Android, twenty modules: 4,769 tests, 2 red (S03's picture; `StrandsTest` 2.0099 of 2 ms). Pure modules with the titles: 4,730, 0 failed, 1 skipped. Guards, seams, API pages, all test sources and the APK green. Above it, 19:53 UTC, ea570cc5a: `ktlintCheck` green, `ledgerCheck` runs and waits for two rows (S05 P60.07, S13 P69.05), the index holds 575 of 625. **Every crew merges it once.**
- **detekt on joined, per module** (`:surfaces` and the modules not named were not looked at); each crew mends its own with its next commit: S06 `OpenedChatTest` 60, `GroupSavesTest` 65 69, `MessageAnswerTest` 178 193, `LockCheckTest` (length), `RightLockTest` 14 43 45 69 · S10 `CallErrandWalkTest` 193, `CallVoiceTest` 179, `CoveredGlassTest` 261 266, `RowMenu` (length) · S04 `LiveConversation` 54, `LiveFilm` 126, `MediaReservation` 49, `PhotoBubbleView` 54 · S01 `StoryAssets` 16, `BindingWriterRandomTest` (length) · S02 `StoryNotesTest` 31, `AbuseRunTest` 180 · S03 `ThreadRow` (length), `MessageActions` 118 · S13 `PlaceWalk` 166 · S15 `EndingReport` 75.
- Round seventeen: S05 18e7bc1f1, S15 650cffe0a, then S09, S07, S12, S13 as their JOINs come.
- Of 625 pockets **228 are done** (`count.py`). No phase is closed. Nothing has run on a real phone.
- **The older save comes back** in round fifteen (`walk-older-save.md`), but "Continue" shows no options: decision 161, open.
- The examiner has read 20 of the 221 done pockets, drawn by chance: 19 hold, 1 fell (P61.14, S03 has mended it, unbroken yet). His notes, the draw and his patches: `../wip/cto-exam/`. None of the patches was compiled.
- **`ledgerCheck` has never been green on `joined`** (decision 152): it does not know `back`, and `pockets.json` holds 350 of 625 orders. The mend lies on `book3/s11`, not compiled.

## Round sixteen, the keeper's first join

The list is closed: S14 `eb96de240`, S06 `efbebe47e`, S10 `380c1971e`, S09 `cc81a3527` (decision 156), and one line of `TimelineBook.kt` from S12. It lies merged on the keeper's computer, not compiled and not pushed. S06: `:sim` whole 394 tests, 0 failed; `:app`, `:ui:phone`, `:surfaces`, files and evidence never ran on it. With the round come a fresh `pockets.json` and the first real `ledgerCheck`; its findings do not hold the push back, they go to the CTO.

## In what order after the pause

1. The keeper: the walk, then round sixteen. 2. Hand-ins that are ready, at most six pockets a crew. 3. The rejects of `verdicts.csv`: S11 P65.02, .04, .06, .08, .09, .12 to .15 and P75.01, .02, .04, .20; S03 P61.14. 4. Decision 151 (a page remembers its scroll by what it shows): S14 first. 5. One rule for every tool: an answer is taken or stays open (S08, with the phone's own list of options; the timeline is S12's `74c768b5b`). 6. A picture in two `[[art]]` blocks (S07, decision 153). 7. Phase 59 closed as the first one: S13 plays its practice title.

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

## The first line for each crew after the pause (renewed 18:25 UTC)

**Start: Thursday 31 December, 1:10 AM Indian time (30 December, 19:40 UTC), all crews at once, decision 163.** What lay only on the computers of the crews was compared with GitHub at 18:55 UTC by nine leads, tree by tree: nothing is missing, half work lies as patches in `wip/` (S01, S03 and S06 had nothing open).

Since 17:17 UTC the leads let one long run go alone, without workers: what never ran on their head. Its numbers stand on the hand pages.

| Crew | Head at rest | First, after the start |
|---|---|---|
| S01 | 76c161a1a | the reds of its whole run (one pure test, checkGenericity, ktlint, 13 detekt; `hand/s01.md`), then P55.17 handed in and a JOIN; then one list of what holds a release and "not counted" (decisions 157, 158, serious). P55.13 is accepted and waits for P51.22, which nobody else has broken yet: S09 breaks it, then hand it in; the merge check of P51.03 noted in its row |
| S02 | 4a92b4385 | the walk over three phones: 3 of 6 red, not understood; `Device.folders` is NOT ready, S03 and S06 wait for it; the folder that no phone names (158) goes with it. Its rest run was refused, it waits for the owner's yes |
| S03 | e15160424 | **a first touch on a tool may be lost** (13 of 444 red in `:app`, twelve at one place). `joined` does not have it: `:app` ran whole and green on S05 (446) and S06 (444), both with round fifteen in them. So it is S03's own, and its guess fits, the coach of 56b887585. Look there first, no JOIN before it. `ChannelSheetShotsTest` is green on S03's head and red for S06 and S08 until S03 is joined. Then P61.14: its last 3 breaks and a breaker who did not build it; then decision 155; P53.08 came back (157), S01 builds the mend, S03 reads it |
| S04 | f467f8e00 | whole run without its patches: 3,173 tests, only the known picture red, so the ground is good; now the patches on it: the film page after a killed phone: 1 red in `FilmChatTest`; the wall: 4 picture tests red; the row of P56.16 says "one frame", its test allows 1.5; **a film that nobody made does not stop a release, and a moving picture stays empty even with its file** (P56.08 came back, 159, serious) |
| S05 | 530225536 | **JOIN 18e7bc1f1 goes into round seventeen** (5,376 tests, 0 failed, guards green); then P57.13 can still give a player away: its mend first; then the 38 breaks that never ran; the small thing of P57.15 (159) |
| S06 | 6790a3ffd | **opening the settings takes the last paper and the stranger's phone away from him:** red, the mend never compiled |
| S07 | 030940f3e | whole run on 375c60b1f: about 4,580 tests, `:app` 450 and `:ui:phone` 707 without a red; red are the known picture and one test of time (`BookSearchTest`, run it alone once). For its JOIN: `apiCheck` (`pinFile`), `composeReportCheck` (reason unknown), detekt has no result; the lamp on the cheap phone (148), 1 red; then what is missing to close Phase 59; then the picture in two `[[art]]` blocks; the order of P59.03 reworded (159); two unfair questions of p59, before the phase closes (160) |
| S08 | 47c532b6e | P62.08, .09 and .10 are accepted; the new red `BenchDrawnTest.aPlateIsFilledAsFarAsItsLayerIsLoud`; a stranger on 08dd08d3b; then the late answer in the nine tools and at the phone's own options; who speaks in the three notes of p62 (160) |
| S09 | 4d61a310a | **`A11yAuditTest.doubleText` red in `:app`** (long run on cc81a3527: 3,115 tests, 2 red, the other is S03's known picture): **it is S09's own** (the keeper: green on round fifteen, red with cc81a3527 on it), so S09 is not in round sixteen. By reading: from letters of 1.5 on `WithItsButton()` in `ConversationSearch.kt` sets the "use" button under the line, and the test's hand (`SliceTools.kt:112`) looks only beside it. So it is likely the hand and no wall, but show it: at 2.0 the button is on the screen and a finger reaches it, as a test of its own; then mend the hand. `:app` whole, then a new JOIN for round seventeen. Then `phrase(..)`, and with it the one table of answers without a hand (158, serious: an action that takes no hand stands still for good); the stream counts in another language (P63.10), the row of P63.27; the till roll and the brass key of p63 (160) |
| S10 | 885730c5d | 380c1971e is good for round sixteen (`:app` 447, 0 failed; `:surfaces` 1,358, only the known picture); `RealCallWalkTest` red 3 of 3, cause unknown: a real call on his line; then the two red ones of the open call; a "missed call" for one who picked up, and the key of p64 (160) |
| S11 | d469ef2b8 | **who comes back after a kill finds no options in the chat** (161, serious, keeper: red test, builder: mend); everything written since 16:30 UTC compiled once, then P65.04, then P65.08; the watch that ends too soon and the raid over 20,000 (158); the epilogue reader of P75.14, patch in `wip/cto-exam` |
| S12 | 49534c48a | the reds of its whole run (6,755 tests, 3 failed): `EngineApiTest` (its list lacks two new names), `PrivatePagesTest` (the page lost "What cannot both be true", cause unknown, look first), a word in `NightBoard.kt:20`; `:ui:phone` whole never ran; then break P67.16, hand it in; the killed-app test of `wip/s12-phone` |
| S13 | b2060013b | whole run, 7,229 tests: pure 4,597, 1 red (`ReplayerTest`, a budget of time, run it alone once); Android 2,188, only the known picture red; `:app` 444 without a red; `ktlintCheck` red only in two files of others; the compiler's half of P69.13 broken; the closer picture (8 of 142 red); P69.03 is `built` until a second agent has broken its last four commits |
| S14 | 6ffe2b6af | **the page of the statement does not open in the real app** (`P71WiringTest` 4 of 4 red); the merged head compiled once; its whole run was refused, it waits for the owner's yes; kill-3: the same cause as 161? |
| S15 | 650cffe0a | **JOIN 650cffe0a goes into round seventeen** (whole run on c4f48c881 below it: 8,129 tests, 2 red, neither its own; above it only the API page and six findings of style, 189 tests green); the serious red one: a picture named like a word in the bindings (`Shows.kt`); then P72.07 handed in |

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

## After that

1. When a crew has fewer than six unchecked pockets, it builds what is not begun: S12 28, S14 17, S15 17, S04 15, S01, S05, S11 and S13 13 each, S02 and S03 8 each, S06 4, S10 3, S07 and S09 2, S08 1.
2. The first phases that can be closed, because little is missing: 59, 62, 63, 64. A stranger plays the practice title `p59`, `p62`, `p63`, `p64` from start to end, then the gate pocket and the report. Closing the first phase whole teaches more than ten half ones.
3. Seven phases can be finished only with the final story: 55, 56, 60, 66, 69, 74, 75. Their machinery can be finished now.
4. Phase 75 closes only after ChatGPT's Phase 50 is passed and both books are one tree (`../BOOK2.md`: 22 places where they differ).

## What waits for the owner

- A real Android phone for one evening: nothing of Book 3 has run on one. All rows `pending-device` hang on it.
- The final story, for the seven phases above. Two readers who speak Hindi and Hinglish from home.
- In the old account the permission check refused test runs in three sessions. The new sessions may meet the same. `HANDBOOK.md`, section 8.
