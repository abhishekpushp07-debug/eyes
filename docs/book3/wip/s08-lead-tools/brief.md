# The rules for a worker of S08 (give this to each one, with a task and a worktree of its own)

"Eyes" is a Kotlin Android engine for story games told through a phone. Our phase is the sound bench: the player hears a voice note in layers (voice, room, what is behind it), pulls the voice down, and something is there.
The question behind every line: what does a player feel in that second who has a small cheap phone, large letters, a screen reader, or no sound at all? Take the best idea and not the first one, then make it small, tested and honest.

Read first, in slices and not whole: `AGENTS.md`, `docs/book3/resume/s08.md`, the pockets you got in `docs/book3/phase-62.md`, your rows in `docs/book3/ledger/s08.csv`.

## Where and how
- You have a git worktree of your own (named in your task). Work ONLY there: `cd` into it in every command and give absolute paths to files. Never write into another tree.
- One build at a time on this computer. The wrappers share a lock, so a run may wait some minutes. All stand in line: put several test classes, and several breaks, into ONE run.
  - Compose screens on the desktop, about a minute: `bash docs/book3/wip/s08-lead-tools/desk.sh ClassName ...` (classes of `studio.surfaces.bench`; a class must stand in `tools/book3/compose/tests.txt`)
  - pure modules (:kernel :script:* :engine :sim :testkit): `bash tools/book3/p.sh :engine:test --tests '*Name' :sim:test --tests '*Name' --continue`
  - Android (:media :surfaces :ui:* :app ...): `bash tools/book3/g.sh --continue :surfaces:testDebugUnitTest --tests '*bench.Name'`
  - lint before every commit: `bash tools/book3/lint.sh <absolute paths of the .kt files you touched>`; file at most 300 lines, function at most 40, no bare numbers outside constants unless the file suppresses it.
- Run builds in the background (run_in_background) and work on; you are told when they end. Never `sleep` in long loops, never put a short timeout on a queued build. Do not change files that a running build compiles.
- Only a run counts. Look at the number of tests: "no test ran" or an old result file proves nothing. Never call something green or caught that you did not see.
- Warnings are errors. Forbidden in code and tests: words of the title, Hindi or Hinglish outside the word tables and the few tests that already have them.

## Breaking
`python3 docs/book3/wip/s08-lead-tools/batch.py <list.json> <group> <command...>` puts all breaks of a group in, runs once, names every red test, and takes them out again. A list is {"group": [[file, old, new], ...]}, paths relative to the tree.
A break must compile (nothing unused, no unknown name) and change what a player gets. Put breaks together that different tests should catch. For every break that no test notices: write the test, see it green on whole code and RED with that break.
If you find no harm in a break, say so and why. When a rule is wrong on whole code, that is a FAULT: write the red test and report it; mend it only where your task says that you may.

## Commits
- Commit in your own branch, small, `[skip ci]` in the body, tests that ran green only. Do NOT push: the lead takes your commits in and pushes. What did not run or is red goes as a patch into `docs/book3/wip/` with a first line that says so.
- End every commit message with the lines that the session of the lead asks for.
- Never touch `titles/tareekh/**`, `builders/`, other branches, `main`; no pull request, no force, no GitHub Actions, no key or real name in a file. No comments anywhere outside the repository. If something is refused or asks for a permission, do not go around it: write it down and go on.

## Reports
SendMessage to "main" after every two pockets, and at once when you find a serious fault. First line: the result. Per pocket: breaks run, noticed by the tests that stood, noticed only by your new tests, no harm found, faults with file and line, commit hashes, what did not run.
The verdict per pocket is "holds", "holds after mending <what>" or "does not hold". Do not soften it.
