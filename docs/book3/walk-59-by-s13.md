# Phase 59 played by S13 (P59.24, decision 130): NOT PLAYED YET

State of 30 December 2026, 06:10 UTC, stopped by the CTO's order (the week's limit). Worker A of S13, branch `book3/s13-a`.
**No screen of p59 was opened, no picture was taken, no question was answered.** So this page has no table of lost seconds. P59.24 stays open.

## What was read
- `phase-59.md` (goal, exit gate, pockets .01, .02, .09 to .12, .14 to .16, .21, .22, .24), `phase-59-walk.md`, the first half of `phase-59-report.md`, the first 60 lines of `resume/s07.md`.
- The whole script of the title: `titles/_fixtures/p59` (`e1.story`, `e1.bind.toml`, `files.toml`, `title.toml`, `cast.toml`).
- The walks to copy: `PlaceWalk.kt`, `PlaceWalkTest.kt`, `WalkSheet.kt`, S07's terminal phone `tools/book3/desk/walk`, and `GreyParcelTest` in `wip/s07-now-lead.patch`.
- Whoever plays next is no stranger to the answers any more if he reads these first. Play before you read the script.

## What was run
- Two compiles of `:app` with our terminal phone among its tests, both red, both for our own file: first a `copy` of the pack that is closed to the tests, then one
  deprecated word (`isChecked`) that the project treats as an error. Both are mended in the patch. The third compile was still waiting for the lock when it was stopped.
- **No test ran.** Neither the driver nor its two scripts have ever run.

## What is there to go on with
`docs/book3/wip/s13-a-p59.patch` (base hash in its first line) brings:
- `app/src/test/kotlin/studio/app/book3/PaperLookTest.kt`, a driver and not a test: the real app at 360 x 640 dp that obeys one order at a time. Orders: `tap x y`,
  `hold`, `drag x1 y1 x2 y2 [ms]`, `pinch`, `wait ms`, `back`, `quick` and `snap name` for a picture in the middle of a movement, and by ear `do N [action]`.
  Never commit it into the tree: started without its folder it waits for ever.
- `docs/book3/wip/s13-tools/paper-look/look.py` (starts the phone without Gradle, sends orders, prints what stands there) and `sheet.py` (pictures side by side).
- Setups, joined by commas: `turned` (light; p59 names no colour, so it is dark), `large` (letters 1.5), `still` (no sound, no haptics, reduced motion), `ear`
  (reader on; only what `readAloud()` finds, in the order Compose gives the reader, and only the actions it has).
- The save lies on the disk of the setup's folder, so `kill` and `start` are a real death of the app in the middle of a paper.

## The exact next step
1. `git apply docs/book3/wip/s13-a-p59.patch` in a worktree of its own, copy the two scripts into a scratch folder `<s>`.
2. `mkdir -p <s>/cp; BROKEN=1 CP_OUT=<s>/cp tools/book3/g.sh -I tools/book3/shards/cp.init.gradle --no-configuration-cache :app:printTestCp` (it writes `<s>/cp/app.json`).
3. `python3 <s>/look.py hand start`, look at `<s>/hand/001.png`, then `look.py hand do "tap 180 400; wait 1000"`. One folder for each road:
   `hand`, `light turned`, `big large`, `ear ear`, `still still`, `wrong` (each question wrong once), `kill` (in the middle of HAND and of FIT).
4. The straight road first, commit its pictures and the table, then the others. The table: what he sees and where he is lost, whose file, how bad, the smallest mend.

## Where to look hardest (from reading only, not findings)
- Seconds that S07's own page still calls open, or asked of another crew: the sheet of a question over a chat nobody has read (S02), the word "BARS" on each question, a pin that does
  not open its file, the yellow pin over his own words (Book 1), by ear one stop for each page and a "Keep" that says what it keeps.
- S07's phone was 740 dp high. Nobody has written down a walk at 640 dp, in light, or with letters 1.5. Two notes one above the other, the strip below and two
  buttons have to share that height in HAND; six habits have to in MACHINE.
- `resume/s07.md`: at letters 1.5 the chosen paper's name is cut off where he confirms it. The mend lies in S07's patch and never ran.
- P59.22 promises the word "Lift" under every paper in Files; the report says it waits for a patch of S06. Try it before you believe either.
- With the wrong strip in FIT nobody asks for the page any more (decision 99). Ask whether he understands there that he can lose the good end.

## What could not be tried
Everything: hand, ear, light, large letters, still, wrong answers, death of the app, and all that needs a real phone (tilt, vibration, sound, the speed of the lamp).
