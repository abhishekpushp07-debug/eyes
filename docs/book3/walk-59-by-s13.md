# Phase 59 played by S13 (P59.24, decision 130): NOT PLAYED YET

State of 30 December 2026, 12:25 UTC, stopped a second time by the CTO's pause. Worker A of S13, branch `book3/s13-a`, on a5f9ff5b1.
**No screen of p59 was opened, no picture was taken, no question was answered, on none of the six roads.** The table is empty, and there are no worst seconds to name. P59.24 stays open.

| Road | Played |
|---|---|
| 1 by hand, 360 x 640 dp | no |
| 2 by ear | no |
| 3 every question wrong, once and more than once | no |
| 4 light, letters 1.5; letters 2.0 on 360 x 568 | no |
| 5 without sound, reduced motion | no |
| 6 killed in the middle of a paper; settings opened in the middle of a paper | no |

## What was read
- The worker of 06:10 UTC read the script, S07's walk and half of its report, so he is no stranger to the answers. The worker of 12:15 UTC opened none of them, only this page and pocket P59.24.
- Whoever plays next: play before you read the script, and leave "Where to look hardest" below for after the first straight road.

## What was run
- 12:15 to 12:21 UTC: one compile of `:app` with our terminal phone among its tests, exit 0, warnings allowed (`BROKEN=1`). It is the first time the driver compiled.
- **No test ran.** The phone was never started, so nobody knows yet whether it works. S07's `walk.sh` was read and not started: it has one size (360 x 740 dp), and no light, large letters, reader, still or kill.
- `PapersBudgetTest` (40 papers) is in the tree. S13 has not run it; the only number is S07's own (`phase-59-report.md`: 6.5 ms, limit 100).

## What is there to go on with
`docs/book3/wip/s13-a-p59.patch` (base hash in its first line) brings:
- `app/src/test/kotlin/studio/app/book3/PaperLookTest.kt`, a driver and not a test: the real app at 360 x 640 dp that obeys one order at a time. Orders: `tap x y`,
  `hold`, `drag x1 y1 x2 y2 [ms]`, `pinch`, `wait ms`, `back`, `quick` and `snap name` for a picture in the middle of a movement, and by ear `do N [action]`.
  Never commit it into the tree: started without its folder it waits for ever.
- `docs/book3/wip/s13-tools/paper-look/look.py` (starts the phone without Gradle, sends orders, prints what stands there) and `sheet.py` (pictures side by side).
- Setups, joined by commas: `turned` (light; p59 names no colour, so it is dark), `large` (letters 1.5), `huge` (letters 2.0), `small` (360 x 568 dp), `still` (no sound, no haptics, reduced motion), `ear`
  (reader on; only what `readAloud()` finds, in the order Compose gives the reader, and only the actions it has).
- The save lies on the disk of the setup's folder, so `kill` and `start` are a real death of the app in the middle of a paper.

## The exact next step
1. On this computer the two scripts and the class path lie in `/tmp/claude-0/s/092132970091/scratchpad/a/r4` = `<s>`. As long as nothing was compiled in `/home/user/wt/a` since, start at step 3 without a build.
2. Elsewhere, or after another compile: `git apply docs/book3/wip/s13-a-p59.patch`, copy `look.py` and `sheet.py` into `<s>`, then
   `mkdir -p <s>/cp; BROKEN=1 CP_OUT=<s>/cp tools/book3/g.sh -I tools/book3/shards/cp.init.gradle --no-configuration-cache :app:printTestCp` (six minutes). Take the driver out of the tree before you commit.
3. `python3 <s>/look.py hand start`, look at `<s>/hand/001.png`, then `look.py hand do "tap 180 400; wait 1000"`. One folder for each road:
   `hand`, `ear ear`, `wrong`, `light turned,large`, `big huge,small`, `still still`, `kill` (in the middle of HAND and of FIT; settings too). If it does not start within ten minutes, take `walk.sh`.
4. The straight road first, commit its pictures and the table, then the others. The table: what he sees and where he is lost, for how long, whose file, how bad, the smallest mend.

## Where to look hardest (from reading only, not findings; do not read before the first road)
- Seconds that S07's own page still calls open, or asked of another crew: the sheet of a question over a chat nobody has read (S02), the word "BARS" on each question, a pin that does
  not open its file, the yellow pin over his own words (Book 1), by ear one stop for each page and a "Keep" that says what it keeps.
- S07's phone was 740 dp high. Nobody has written down a walk at 640 dp, in light, or with letters 1.5. Two notes one above the other, the strip below and two
  buttons have to share that height in HAND; six habits have to in MACHINE.
- `resume/s07.md`: at letters 1.5 the chosen paper's name is cut off where he confirms it. The mend lies in S07's patch and never ran.
- P59.22 promises the word "Lift" under every paper in Files; the report says it waits for a patch of S06. Try it before you believe either.
- With the wrong strip in FIT nobody asks for the page any more (decision 99). Ask whether he understands there that he can lose the good end.

## What could not be tried
Everything: hand, ear, light, large letters, still, wrong answers, death of the app, and all that needs a real phone (tilt, vibration, sound, the speed of the lamp).
