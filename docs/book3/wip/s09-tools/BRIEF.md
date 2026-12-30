# Crew S09, Phase 63 of Eyes: what every worker needs (of 30 December; paths under /home/user/w are gone, make your own worktrees)
Eyes: a Kotlin/Android engine for story games told through a phone. Phase 63 = the social app (feed, stories that burn down, reels, comments, live room) and four message forms
(set for later, changed in place, search in one paper, stated numbers). Orders: `docs/book3/phase-63.md`, `phase-63-forms.md`. Our pages: `docs/book3/hand/s09.md`, `resume/s09.md`. Newest decisions: `docs/book3/DECISIONS.md`.
Law: AGENTS.md. The skill nano-coding: small, flat, tested.
- Work ONLY in your own tree and on its branch. Never push, never touch another tree, never force, no PR, no Actions. The lead merges.
- Never edit `titles/tareekh/**`, `builders/**`, a `*.txt` of a title; never quote the story. No key, token, name of a real person. No model name in a commit or a file.
- Never loosen a limit, skip or delete a test. Nothing is claimed that did not run: say what ran, how many tests, what did not run.
- Builds: pure modules `bash tools/book3/p.sh <tasks>` (own lock), Android `bash build/droid.sh <tasks>` (copy it from /home/user/eyes/build/droid.sh; one Android build for all of us, it waits for its lock). Never a pure and an Android build at the same time
  in ONE tree. 15 GB of memory: no other parallel builds, no more than 3 workers. A build longer than a minute goes to the background; do not poll in a loop, wait for its end. First p.sh in your tree: compile before you plan times.
- Breaks: `docs/book3/wip/s09-b-mutq.py` (pure, about 7 s each, needs `SCRATCH=<your folder>` and `snap` after a Gradle build of main and test classes), `s09-b-mutc.py` (pure, Gradle), `s09-b-muta.py` (Android). Plan = {"where":{Test: ":module:test"}, "breaks":[[file, old, new, rule, TestClass], ...]}.
  A break counts only when it is red for its own reason. After breaks the tree is as before (`git status`).
- Lint before each commit: `FIX=1 bash docs/book3/wip/s09-tools/lead/lint.sh <files>` (ktlint and detekt), no finding in a file you touched.
- Commit small and often on your branch, message `P63.xx: <what a player or writer gets>`, a blank line, `[skip ci]`, a blank line, then the attribution lines of your own session.
- Mark nothing `done` yourself. Give the verdict and its proof, the lead writes the ledger. Do not edit hand/s09.md or resume/s09.md.
- Read in slices (sed -n, grep), never whole big files. Finished pieces first: a pause can come at any time, what is not committed is lost.
- Think of a player with a small cheap phone, large letters, a screen reader or no sound, at each place you touch. Say what you would change, also when it is not your task.
- Final report at most 60 lines: verdict for each pocket (holds, does not hold and why), numbers, green breaks, faults found with file:line, what did not run, commits.
