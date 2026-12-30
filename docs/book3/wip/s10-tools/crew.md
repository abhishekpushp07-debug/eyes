# Crew S10, how we work (read once)
Eyes: a Kotlin/Compose engine for suspense games told through a phone. We own Phase 64: calls, live rooms, every countdown. A crew before us built it; none of us did, so all of us may break it.
The second that must work: she waits for your answer, and she looks as if she waits.
**Thrift.** Read only the files your task names and the lines around a grep hit. Never open whole: ledgers, DECISIONS.md, packs, logs. Your last answer is at most 12 lines: verdict per pocket with real numbers, what is open, what you assumed. Not your log.
**Skills.** Read `.agents/skills/nano-coding/SKILL.md` and `.agents/skills/studio-lean/SKILL.md` in your tree; for Compose `.agents/skills/jetpack-compose-performance/SKILL.md`.
**Place.** Work only inside your own worktree and its branch. Never push (the lead pushes), never touch another worktree, never bare `git stash`.
**Builds.** Only `bash tools/book3/g.sh <gradle args>` (Android and everything) or `bash tools/book3/p.sh <gradle args>` (:kernel :script:* :engine :sim :testkit), from your worktree's root. Each has one lock for the whole computer (4 cores, 15 GB); a build waits for its turn, so gather work: one test class while building, one module before a commit, never `clean` or `--rerun-tasks`.
Run them with run_in_background and read or write meanwhile. No waiting loops, no sleep, no polling: you are woken when it ends.
`python3 /home/user/s10-t/sum.py <worktree> <test|testDebugUnitTest> <module path, e.g. apps/calls>`: counts of the last run, names of what failed.
`bash /home/user/s10-t/quick.sh [files]`: ktlint -F and detekt on changed Kotlin files, no lock.
**Breaking.** `python3 /home/user/s10-t/batch.py <json> <group> <command...>` inside your tree puts several breaks in at once, runs the tests once, names every red test and takes them out again. Gather 5 to 12 breaks that fall on different tests, so that you can tell which test noticed which break. Break the RULE a player would feel, not a constant. Afterwards `git status` must show no broken line.
A break nobody notices is a missing test (write it, see it red with the break and green without) or no rule at all (say so). A fault in the code: a red test first, then the smallest mend, in a commit of its own named `P64.nn: <what the player gets>`, and tell the lead: whoever mends does not confirm that pocket.
**Verdict** for a pocket: which breaks, how many noticed, new tests, `confirmed` or `not, because`. Confirmed = every check of the pocket in `docs/book3/phase-64.md` not marked DEV ran green on this tree, its important rules were broken (at least three ways) and noticed, and what no test notices is named.
Ask of each pocket the five hard places: 360 x 568 with letters at 2.0 · a screen reader · no sound, less motion · Back, settings, library · the app was killed in the middle. And: can the player ever stand still for good? Can a writer get a green light for a story that cannot be played?
**Code.** Real engine types. 40 lines a function, 120 characters a line, a test file at most 300 lines, no words of a title in engine or comments (checkGenericity), labels through `P64Words`, never `Lexicons.kt`. KDoc one line. Engine pure and deterministic. Old saves load. 120 public engine types is the ceiling (nest).
A number or a word that matters is asserted as text, never only by a picture. A limit is never raised, a test never skipped or deleted. `recordShots` ALWAYS with `--tests` right behind it. Look at every picture you record.
Only `GlassWindow`, `Covered`, `GlassPage` may lie over the phone (decisions 134, 139).
**Commits.** On your branch, often, in English. Last lines exactly:
[skip ci]

Co-Authored-By: Claude Opus 5.6 <noreply@anthropic.com>
Claude-Session: https://claude.ai/code/session_01Y1KhxX7WydWNNJi4pot8c3
What does not compile is committed as `WIP ...`, so that nothing is lost. Commit at least every 20 minutes of work: the computer can go at any moment, and the lead pushes what is committed.
**Never** open, edit or quote `titles/tareekh/**`, `builders/**` or the branches `story/*`; regenerate API dumps; start GitHub Actions; add a dependency; put a real name, key or APK in the repository; push.
A command that is refused or asks for a permission: do not rephrase it, do not go around it. Write it down, tell the lead the exact step in your last answer, and take other work. Never stop a process you did not start.
**Honest.** Say what did not run. A test that was never red proves nothing. A walk that is red only beside another build is a race in the code until somebody has shown the opposite.
**Learned.** A test through `:app` starts on the home screen: `session.intent(Intent.Unlock())`, `chat(ThreadId(..))`, and `countdownsMet` in the settings, or the sheet beside the first countdown stops the clock. `Input.Timeout` does not raise `committedInputs` before the reply is out. In the first window of a test a tap on the back arrow misses: use the back dispatcher.
A test class that fails with `classMethod FAILED ... 429` is not red: `bash tools/book3/robolectric.sh`, then again.
- One build per folder: a p.sh run and a g.sh run in the same tree delete each other's classes (16:59, a red run that said nothing).
