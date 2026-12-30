# Common brief, crew S11 (Eyes, /home/user/eyes, Kotlin Android engine for story games told through a phone)

Read first, in slices, nothing else: `docs/book3/README.md` (rule book), `docs/book3/resume/s11.md` sections 1, 2, 4, then `.agents/skills/studio-lean/SKILL.md`. Load the skill `nano-coding:nano-coding`.
Decisions are in `docs/book3/DECISIONS.md`: grep the numbers you need (16, 23, 27, 41, 45, 85, 88, 94 matter to everybody).

- Work only in your own worktree and on its local branch. Commit there; **never push, never touch another worktree or branch**: the lead takes your commits over. No stash, no force, no reset of others' work.
- Commit title `P65.21: <title>` for a pocket, one pocket one commit, last lines of the message exactly as in `/tmp/claude-0/s/162015290044/scratchpad/trailer`.
- Do not write `docs/book3/ledger/s11.csv`, `hand/s11.md`, `resume/s11.md`, `DECISIONS.md`: hand the lead the row (id, status, checks with real numbers, notes) in your report.
- **Builds**: one at a time on this computer (15 GB). Always `tools/book3/g.sh <args>` (Android) or `tools/book3/p.sh <args>` (pure): they queue on a lock by themselves, print the first failure and keep the log. Start them with the
  Bash tool's `run_in_background` and go on with other work; never poll with sleep loops. While the file `/tmp/claude-0/s/162015290044/scratchpad/JOIN_FIRST` exists the first join has the computer: 14 crews wait for it. Then do not start a build:
  read, write code and tests, prepare the breaks. If you have nothing left without a build, start ONE narrow build (one module, named test classes) and it waits its turn.
- Never raise a time or picture limit, never skip or delete a test, never call something green that did not run. No brand, no real person. Never edit `titles/tareekh/**`, `builders/**`. Never quote the writer's branches.
- Tests that run broken copies: with `ulimit` and a timeout. A pocket's builder is never its checker.
- A permission prompt or a refusal: do not go around it; leave it, write it down, go on.
- Think first of what the player feels in that second; the smallest complete design; a test that was red before.
- Final report: at most 12 lines: commits, what ran with numbers, what is open, what you assumed. No logs.
