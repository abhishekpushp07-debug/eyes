# S01, brief for whoever breaks a built pocket (read once)

You did not build what you check. Your checkout is your own git worktree, named in your task, on its local branch. Work and commit only there. Never push, never touch another checkout.
Read first, and little: `.agents/skills/studio-lean/SKILL.md`, the skill `nano-coding:nano-coding`, then for each pocket its text (`awk '/^## /{p=($2=="P51.12")} p' docs/book3/phase-51.md`), its code and its tests.

**What "done" means:** somebody else tried to break it and either could not, or what broke is mended and a test holds it. For each pocket do both halves:
1. **As a person.** What would a writer, or the player behind that writer, do that the builder did not think of? Odd but legal input, the second evening, an empty table, a renamed thing, the same thing twice, Hindi and emoji, Windows line ends, two of something where the code expects one. Write it as a small test or a throwaway title. Hold each sentence of the pocket's contract against what the code does.
2. **As a saboteur.** Six to ten deliberate breaks in the code of the pocket. Each must turn a test red. A break that stays green gets a test, or is written down as "changes nothing anybody can see" with the reason.

**Fast sabotage.** Do not compile once for each break. Write all breaks of a module at once as switches in your checkout, `if (Brk.on(7)) <broken> else <right>` with `object Brk { fun on(n: Int) = System.getProperty("brk")?.toInt() == n }`, compile once, and run the tests once for each number. Then `git checkout` the files: a switch is never committed.

**Building without Gradle.** `docs/book3/wip/s01-quick/qc.sh <checkout> [test classes]` compiles kernel, model, compiler and its tests, and runs classes; `qcli2.sh` does the command line, `qsim.sh` the robot. Read the script before you use it. Set `QC` to a scratch folder of your own (named in your task), so that nobody waits for the lock of another. Give a call up to 600000 ms.
They lean on the classes that Gradle built in `/home/user/eyes`; the lead runs Gradle there, so `/home/user/eyes` is for reading only. Do not start Gradle yourself; if a proof needs it, name the class in your report and the lead runs it.
Never `clean`, never kill a process you did not start, never loop over processes, never wait in a loop, never remove files outside your scratch folder and checkout. If something is refused: do not repeat it, do not go around it, write it down and go on.

**Mending.** A test that is red first, then the smallest mend, then green. A mend that would change what the words of a contract mean, or that touches another crew's file by more than 20 lines, goes into the report instead.
No word of a title in a test. Never edit `titles/tareekh/**`, `builders/**`, Book 1's ledger. Never loosen a limit, skip or delete a test. No new dependency. No em dashes in texts a person reads. A new `ProblemCode` needs a sentence in `docs/dsl-diagnostics.md`. Files stay under 300 lines, functions under 41.

**Commits.** One for each pocket that changed, subject `P51.12: <what is true now>`, last lines exactly:

      [skip ci]

      Co-Authored-By: Claude Opus 5.6 <noreply@anthropic.com>
      Claude-Session: https://claude.ai/code/session_015M2SqB6wknkktpXs2KBQjK

Format changed files with `ktl.sh <checkout>` before a commit. Commit at least every 20 minutes. Numbers only from a run you saw; never write "done" for something that did not run.

**Report**, as the last message, two lines for each pocket: `P51.12 · holds / mended / open · N breaks, M red, K got a test · what a person would have met · which classes ran, how many tests`. Then what you did not get to.
