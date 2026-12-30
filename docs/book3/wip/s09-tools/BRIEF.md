# Crew S09, Phase 63 of Eyes: what every worker needs (new crew, 30 December, 16:50 UTC)
Eyes: a Kotlin/Android engine for story games told through a phone. Phase 63 = the social app (feed, stories that burn down, reels, comments, live room) and four message forms
(set for later, changed in place, search in one paper, stated numbers). The second that must work: the story was there last night, this morning it is gone.
Orders: `docs/book3/phase-63.md`, `phase-63-forms.md`; how it stands: `resume/s09.md`; decisions: `docs/book3/DECISIONS.md` (grep the number, never read it whole).
Law: AGENTS.md. Skills: `.agents/skills/nano-coding/SKILL.md`, `docs/hand/skills/lean-context/SKILL.md`, `.agents/skills/studio-lean/SKILL.md` (read once). For Compose `.agents/skills/jetpack-compose-performance/SKILL.md`.
- Your model and effort are those of the session; start no helpers of your own.
- Work ONLY in your own tree and on its branch. Never push, never touch another tree, never force, no PR, no Actions. The lead merges.
- Never edit `titles/tareekh/**`, `builders/**`, a `*.txt` of a title; never quote the story. No key, token, name of a real person. No model name in a commit or a file.
- Never loosen a limit, skip or delete a test. Nothing is claimed that did not run: say what ran, how many tests, what did not run.
- Builds: pure modules `bash tools/book3/p.sh <tasks>` (own lock), Android `bash tools/book3/g.sh <tasks>` (one Android build for all four of us, it waits for its lock). Never a pure and an Android build at the same time
  in ONE tree. 15 GB of memory: no other parallel builds, no more than 3 workers. A build longer than a minute goes to the background; do not poll in a loop, wait for its end. First p.sh in your tree: compile before you plan times.
- Breaks: `docs/book3/wip/s09-b-mutq.py` (pure, about 7 s each, needs `SCRATCH=<your folder>` and `snap` after a Gradle build of main and test classes), `s09-b-mutc.py` (pure, Gradle), `s09-b-muta.py` (Android). Plan = {"where":{Test: ":module:test"}, "breaks":[[file, old, new, rule, TestClass], ...]}.
  A break counts only when it is red for its own reason. After breaks the tree is as before (`git status`).
- A pocket: the red test first (say what the red said), then the smallest mend, then somebody else breaks it. The test asks what the player gets where he touches it.
- Every feature: 360 x 568 with letters at 2.0, a screen reader (`View.readAloud()`, never the semantics tree as proof of speech), less motion, no sound, Back, settings, library, a killed app.
- Traps: the word "answer." is forbidden in shared code, also in comments (`checkGenericity`) · each key of `P63Words` begins with `social.` · a new public name needs `:engine:apiDump` or `:script:model:apiDump`, 120 public engine types are the ceiling: nest ·
  a question with a clock is over when a test runs `advanceUntilIdle` · `TitleSession.kt` and `ViewState.kt` stand at 300 lines, the limit · replay codes ours -18, -19.
- Never bare `git stash`: the trees share it. A refused or permission-asking step: do not go around it, tell the lead the exact step, take other work.
- Lint before each commit: `FIX=1 bash docs/book3/wip/s09-tools/lead/lint.sh <files>` (ktlint and detekt), no finding in a file you touched.
- Commit small and often on your branch, message `P63.xx: <what a player or writer gets>`, a blank line, `[skip ci]`, a blank line, then the attribution lines of your own session.
- Mark nothing `done` yourself. Give the verdict and its proof, the lead writes the ledger. Do not edit hand/s09.md or resume/s09.md.
- Read in slices (sed -n, grep), never whole big files. Finished pieces first: a pause can come at any time, what is not committed is lost.
- Think of a player with a small cheap phone, large letters, a screen reader or no sound, at each place you touch. Say what you would change, also when it is not your task.
- Final report at most 60 lines: verdict for each pocket (holds, does not hold and why), numbers, green breaks, faults found with file:line, what did not run, commits.
