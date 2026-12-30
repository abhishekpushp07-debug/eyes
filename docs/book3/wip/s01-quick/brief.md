# S01, shared brief for the three workers (read once)

You work in crew S01 on Eyes, a Kotlin engine for story games told through a phone. Lead: the session that started you.
Your checkout is your own git worktree, named in your task. Work and commit only there, on its local branch. Never push, never touch another checkout, never two writers on one file.

Read first, and little: `.agents/skills/studio-lean/SKILL.md`, the skill `nano-coding` (Skill tool, name `nano-coding:nano-coding`), `docs/book3/resume/s01.md` sections 1, 4 and 5, then only the files your task names. If the skill is not installed, `.agents/skills/nano-coding` is the same.
A pocket's text: `awk '/^## /{p=($2=="P55.07")} p' docs/book3/phase-55.md`.

## Building
- One build at a time on this computer, 15 GB of memory. Always through `bash tools/book3/p.sh :module:test --tests 'studio…ClassTest'` (pure Kotlin, it waits its turn by a lock and prints only the first failure).
  Several test classes in one call. Run it with run_in_background when it takes long, and write code meanwhile. Give a call up to 600000 ms.
- `docs/book3/wip/s01-quick/qc.sh` compiles the compiler and its tests without Gradle in one to three minutes, once Gradle has filled `/home/user/eyes` (see resume, section 6). Optional.
- Never edit a checkout while a build runs in it. Never `clean`. Never kill a process you did not start, never loop over processes, never wait in a loop.
- If something is refused or asks for a permission: do not repeat it, do not go around it, take another way or write it down and go on.

## Work
- For each fault: first a test that is red because of it, then the smallest mend, then green. Say in your report what was red before.
- Think first of what the writer or the player feels in that second. Take the best idea, not the first, then make it small.
- No word of a title in a test (`wholeTitle` for title one). A terminal message never quotes a chapter. No em dashes in texts a person reads. A new `ProblemCode` needs a sentence in `docs/dsl-diagnostics.md` and, if the writer can answer it, a row in `docs/questions.md`.
- Never edit `titles/tareekh/**`, `builders/**`, Book 1's ledger. Never loosen a limit, skip or delete a test. No new dependency. Files you did not get in your task belong to somebody else: small patch in the report instead.
- One commit for each finished thing, subject `P55.01: <what is true now>`, last lines exactly:

      [skip ci]

      Co-Authored-By: Claude Opus 5.6 <noreply@anthropic.com>
      Claude-Session: https://claude.ai/code/session_01Y1KhxaHky6g8eVeMD7Vanp

- Commit at least every 20 minutes. What does not compile goes into a commit whose subject begins `WIP:`.
- Never write "done" for something that did not run. Numbers only from a run you saw.
- Your last message: at most twelve lines. What is true now with commit and test numbers, what was red before, what is open, what you assumed.
