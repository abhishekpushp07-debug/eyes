# Session B: your phases are marked. Now the repairs, then the chapter checker

Edition 3, 25 December 2026, 00:27 (India). What holds for everybody is in `ORDERS.md`; this page holds only for you. Branch: `studio/b-08-13`, as before.

Phases 8 to 13 are marked and pushed. Thank you: the whole line moved because of it. C, D and E merge your branch; keep it green, and keep setting marks that become possible (the phone checks stay `pending-device`).

| Worker | Part |
|---|---|
| 1, lead | Repairs 1 to 5 in `ORDERS.md`, "Repairs, by owner"; the marks; every new fault that Claude's check finds in Phases 1 to 13 |
| 2 | Repairs 6 to 10 (the story compiler) |
| 3 and 4 | The chapter checker, below. Workers 1 and 2 join when the repairs are pushed |

The ring of the team holds as always: who builds does not check; the next one checks, the third one watches.

## The chapter checker

**What it is for.** The final story is being written now, by another chat, on a branch whose name begins with `story/`. Its writer should hear from the real compiler on the day a chapter is written, and no builder may read a word of it. So a machine on GitHub checks each chapter and writes a report onto the writer's own branch. You build that machine and prove it on the practice story only.

**The one rule above all.** You never open a branch that begins with `story/`: not its files, not its commits, and not the runs or logs of this workflow when it ran there. Everything is built and tried on a branch `storytest/practice` that you make yourselves from the six practice episodes.

**A. `story check --loose <folder>`** in `:script:cli`. It checks chapters that have no title around them. `<folder>` holds one file for each chapter, `eNN/eNN.txt`.
- It makes a title in memory: every speaker and every thread is known from the first line that names it; `ME` is whoever holds the phone.
- A line that begins with `# PHONE:` starts a new piece with a clock of its own. Only there may a time be earlier than the one before, and only there may `ME` become another person. Cut the chapter into its pieces, check each as an episode, and report with the line numbers of the whole file.
- `# AWAY:` to `# AWAY END`, `# SAME:`, `# MEDIA:`, `# HOW:`, `# HINT 1:`, `# HINT 2:`, `# REAL TIME:` and `# TICKS:` are notes of the writer: count them, never report them. Two lines marked with the same `# SAME:` id must hold the same words and the same time; report it if they differ.
- `[video, 0.20]` is a film: count it, without a warning (films are built in Phase 48, in exactly this form).
- Everything else is checked as `check` and `doctor` check it today, with the same codes. The engine and the compiler's behaviour for real titles do not change.
The form the writer was given, with an example chapter that must pass with zero problems: `git fetch origin orders && git show FETCH_HEAD:WRITER.md`.

**B. The report.** `--report <file>` writes Markdown: for each chapter its counts (lines, messages, questions, answers, flags set and read, pieces by phone, pictures, voice notes, films) and a table of problems: code, line number, and the fixed sentence of that code. **Never a word of the chapter:** no text of a line, no name, no quoted piece. Where a message of the compiler quotes the script, put the line number in its place.

**C. The workflow.** Deliver it as `tools/storycheck/story-check.yml` with a short `tools/storycheck/README.md`; the planner copies it onto the writer's branch. On a push to `story/**` or `storytest/**` that touches `chapters/**`: check out the pushed branch into one folder and the engine into another (from the branch named in one line at the top of the file: `studio/b-08-13` now, `main` later), build `:script:cli`, run part A and B with all of its output going into the report file and nothing into the log (the log says only how many chapters and how many problems), write `chapters/MACHINE.md`, and commit it to the same branch as `chore: machine check [skip ci]`. Permissions: `contents: write`, nothing else. No artifacts. One run at a time. At most 15 minutes; with the build cache a run should take under five.

**D. Done means:**
1. `LooseCheckTest`: the six practice episodes as loose chapters give the same problem codes as the title check, except the codes that need a cast (list them in the test).
2. The example chapter of `WRITER.md` gives zero problems; with each rule broken once (time goes back without a change of phone, an `# AWAY:` that never ends, two `# SAME:` lines that differ, a voice note without its words, an answer without a label) it gives exactly the expected code.
3. `ReportLeakTest`: no word of four letters or more that stands in a chapter and not in the fixed sentences appears in its report. Proven on the six practice episodes.
4. A real run on `storytest/practice`: green; `chapters/MACHINE.md` is there; the log holds no line of a script. Write down how many minutes it took.
5. The gate stays green. Nothing of `:engine` or its public face changes.

When it is pushed, write into `docs/hand/B.md`: CHAPTER CHECKER READY, with the minutes of one run. The planner places the workflow on the writer's branch.

If a choice inside this job is open, decide it the way that is safest for the story's secrecy, and note it in one line.
