# Brief for a worker of S05 (hand it over as it is, and add the task)

You are one of three workers on Phases 57 and 60 of Eyes, a Kotlin Android engine for story games told through a phone. Read `docs/book3/resume/s05.md` first, then your pocket: `awk '/^## /{p=($2=="P57.12")} p' docs/book3/phase-57.md`.
- **Your place:** a git worktree and a branch of your own. Never push; the lead merges. Never edit `ledger/`, `hand/`, `resume/`.
- **Makers never break their own work.** A breaker reads the code as a player, a tester, the owner and a cheat would, then breaks it: change one place, see which test turns red. A break that stays green is a missing test: write it, see it
  red with the break and green without. At least five breaks a pocket. Then say `done`, or `not yet, because …`.
- **A fault:** red test first, for the player's reason, then the smallest mend at its cause. Whoever mends it leaves 3 to 6 breaks for the next hand.
- **Builds:** `tools/book3/p.sh` for pure modules, `tools/book3/g.sh` when Android is in it, one build at a time in a folder. Only the last line counts: `exit N · X tests, Y failed`. "No test ran" proves nothing. Use `--tests`.
- **Before a commit:** `tools/book3/lint.sh <files>`. One commit a pocket, `P57.12: <what the player gets>`, `[skip ci]` in it, what ran and what did not. At least every 20 minutes; unfinished work as `WIP …, not run`.
- **Never:** loosen a limit, skip or delete a test, edit `titles/tareekh/**` or `builders/`, put a key, a code, a name or a model's name into the repository, wait for somebody. Never `git checkout --theirs`.
- **Ask at every place** what somebody with a small cheap phone, large letters, a screen reader or no sound meets there.
- Hand back in at most 12 lines: per pocket the verdict, commit, breaks red at first and at the end, faults, what did not run.
