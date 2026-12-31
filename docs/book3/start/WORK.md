# The work, 31 December 2026, 07:50 UTC: everybody rests until 5 January, 16:01 UTC

The week of the account is used to 99 percent, and there the owner wants everybody still. Nothing runs, everything is pushed. It is new on **5 January 2027, 16:00 UTC (9:30 PM Indian time)**. A minute later the CTO's alarm goes and he wakes all fourteen crews. Then the hand-ins come first, and nothing new begins before round nineteen is joined.

## Where it stands

- **255 of the 625 are done (40.8 percent).** The count is made by `count.py` only. No phase is closed. Nothing has run on a real phone.
- `book3/joined` holds **round eighteen** (2b1fc4540; decision 180 has the proof: 7,897 tests, 0 failed, and `ledgerCheck` green whole for the first time).
- **Round nineteen, what waits for it:**
  - **The first half lies on `book3/round19-trial`, e007dfe9d**: S12 4ec8ae836, S07 f3933e26a, S06 c5ac16e09, S01 f90f64e0c, and the pages. Guards, seams, API, all test sources and the APK: exit 0. StrandsTest 11, 0 failed. **The whole run was stopped at 07:46 UTC for the limit, in the middle of `:app`: no module has a result, so nothing of it is joined.** First step of the keeper on 5 January: this run again, from its beginning, on this head; then S13, S10 and the rest.
  - S01 **f90f64e0c**, a JOIN: every module whole, `:app` with it, ktlint, detekt, 0 failed.
  - S06 c5ac16e09 (c2c581051 with nine modules whole, two red, both known; `:engine`, `:sim`, `:apps:photos` again on c5ac16e09, 0 failed), S12 4ec8ae836, S15 e8adf2bf0 (`:engine`, `:script:compiler`, `:surfaces`, `:sim`, `:apps:chat`, `:script:cli`, `:script:model` whole; not `:app`, not `:ui:phone`; never 12b42c1fc or ec33e8e69, they do not compile).
  - S14 0125d9625 and S02's branch: their sessions may not start a whole run without the owner's word. The ordinary proof of the round brings what is missing (P70.22 with P71.04 and P71.07; P52.18 with P52.19).
  - S02's `BIND_PHONE_ALIKE` is a patch on `book3/s02` (40f0970f2). S05 50f65b5cf when `:app` has run whole on it. S03 7fc958ce6, S08 07b069ce3.
  - S07 f3933e26a, a JOIN (`:app` 467, 0 failed; `:surfaces` 1,477, 1 red, mended in it). S13 3ac593a84, a JOIN with the wall (`:engine`, `:app`, `:ui:phone`, `:apps:chat`, `:sim` whole; not `:surfaces`, not `:script:*`; detekt red in eight files, its hand page has the list). S10 06078843a, a JOIN (`:app` 466, seven modules, 0 failed). S09 when its own whole run is there.
  The keeper takes it in this order: S01, S06, S07, S10, S12, S15, S08, S03, S14, S05, S02, then the rest. A crew whose red is not mended an hour after it was told is taken out and comes with twenty.
- **Mends go to the keeper as a patch on the crew's own branch.** The crews may push nowhere else, and that is right so.
- **detekt on joined, per module** was not run in round eighteen. Each crew runs it on the modules it touched before its JOIN. S02 `HandOverVoiceTest.kt` is longer than 300 lines.

## In what order

1 The hand-ins that lie there, the ground first. 2 Round nineteen. 3 Phase 59 closed: the wall of S13 (170), then S07's rest, then somebody of S08 plays `p59` from start to end; then 67 and 62. 4 The strangers' round (`AUDIT-7.md`). 5 What is not begun.

**How a crew works since this morning (180):** the whole run starts first and everybody thinks while it runs; the turn ends while the computer works; a message is a hand-in, a fault or a question and nothing else; a helper gets one task, one hash, no history.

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
- From the verdicts of 31 December: S08 P61.20, hours at letters of 2.0 break as "22:0 / 0". S03 P53.16 with P53.23, a sign that more ways lie below and no line cut in half. S01 P51.06, `SocialRules.kt:67` and `FieldCheck.kt:199` find an answer by how it begins. S05 P57.23, a test that the sounds reach the desk.

## The first line for each crew after the waking

The rule of 171 holds for every hand-in: who calls it in the real app, what it says when it finds nothing, how it looks at 360 x 568 with letters of 2.0. And 179: the whole module of every changed main file first. One pocket, one block, one line to the CTO.

| Crew | Head at rest | First |
|---|---|---|
| S01 | c40fd0bf4 | P51.13 and P55.07: the CTO has read both, sixteen breaks lie ready (`wip/cto-exam/p51-13-p55-07-breaks.py`), the numbers in their blocks; they free P55.08 and P66.18; P55.15, for which the accepted P55.17 waits; decision 178, written, not compiled; the examiner's P55.01 (a chapter that vanished) and P55.02 (`Bound.kt`); then P55.07, which holds P66.18 |
| S02 | 40f0970f2 | the two breaks of P52.22 (`hour`, `stays`), P52.14; P52.18 and P52.19 from the proof of the round; `Device.folders` when S12 asks |
| S03 | 30bb38c1d | P53.19, P53.20 with their breaks (the accepted P53.23 waits for them); a sign that more ways lie below, no line cut in half (P53.16), P61.18 (it calls `pastCustody`), the question about the stopped composer, P53.24 with air under the second "online"; `ChannelSheetShotsTest.twoWaysAndFourOnANarrowPhone`: red in one run, green in the next, find out why |
| S04 | cd0b47a11 | `FilmChatTest.aTouchOnItsPictureRunsTheFilmAndBackIsTheSameLine` ("frame 4") was red in the whole runs of S06 and S12 and green alone: it measures the computer and not the film, let it wait for the picture and not for the time; P56.08 with .09 (breaks on the final text), P54.17 (P54.19) and P54.18, P54.15, then .16, .20, .22, the breaks of P54.23; P54.21 with S13's four faults; a decoder that never brings its first picture gives its permit back; a JOIN |
| S05 | a69da3b37 | `:app` whole on 50f65b5cf, then P57.20 (P57.23 waits for it) and P57.12, P57.13; what the player is told when the phone could not keep his key: at once and not at the next start; then a JOIN |
| S06 | c5ac16e09 | P58.17: a conversation as the last page while she rings, is it the test or the phone; it frees P58.18; a test that his own phone gets no visit while he holds hers; then what is left of 58 and 66 |
| S07 | see its page; JOIN f3933e26a | P59.13: a test in `:app` that notices when no typed page reaches a table (`p59` has no such question yet); with it the accepted P59.17 is done; P59.19 broken by S15 (`wip/s07-stop/scripts/b19.py`), then P59.20; P59.18, .19, .21 to .23 (`wip/s07-stop/b2-open.patch`: names under a black bar, an empty page that says nothing) |
| S08 | 22c354d8f | P62.14 to .20 with the breaks of S10, P62.22 to .24, P62.21 with its two patches; what the bench loses at a kill (144); a helper plays `p59` when S13's wall is joined |
| S09 | d4250b0ce | (first the owner's yes in its session, see below) P63.13, P63.18 (P63.19, then P63.11); the Android modules, then its JOIN |
| S10 | 06078843a | P64.12 with the one break that nobody noticed; P64.08 broken by S08 again (P64.16 stands on it), P64.04 too; P64.07 (P64.11 waits), P64.02 (P64.03), the road on which no phone rings |
| S11 | 12f8634ed | P65.14 (a sentence that contradicts itself, two false yes; a deadline before the first window; an order that ends with no option); P75.02 and P75.04 as commits of their own with their blocks; then P65.08, .09, .12, .13 with their breaks |
| S12 | 870e60c3c | P67.15, then .18, .20, .17; S07's P59.11 and .12 broken; then the machinery of 74 |
| S13 | 3ac593a84 | the detekt findings of its JOIN; a test for the lock in `endingWindow()`; then P69.15 with the real screen, `TwoRoomsTest` (is it the game?), P68.23, .22, .20, .19, P69.05, P69.03 with P69.13 |
| S14 | cb6cba4ce | P70.22 from the proof of the round, then P71.04, P71.07; P70.16; then what is not begun |
| S15 | e8adf2bf0 | the three new red tests (`wip/s15-red-in-the-run.patch`): is a certain answer called a doubt (P72.09), does a picture in a chat of no phone lie on every one (P72.07), does a paper of an update keep its place (P72.13); then the breaks in `wip/s15-tools/`; P73.06, .07 |

## Who breaks whom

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

- **S09 reads no message since 06:30 UTC on 31 December:** its question whether it may read the notifications was declined in its session, so it stands still and asks for his yes ("Read the message"). Nothing of it is lost. Until he presses it, no order reaches S09, also not on 5 January, and nobody goes around that.
- "Haan, ye test run chala do", typed in the sessions of S02 and S14: they may not start a whole run by themselves.
- A real Android phone for one evening: nothing of Book 3 has run on one. All rows `pending-device` hang on it.
- The final story, for the seven phases above. Two readers who speak Hindi and Hinglish from home.
- In the old account the permission check refused test runs in three sessions. The new sessions may meet the same. `HANDBOOK.md`, section 8.
