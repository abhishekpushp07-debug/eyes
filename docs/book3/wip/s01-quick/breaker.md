# S01, brief for whoever breaks a built pocket (read once)

You did not build what you check. Your checkout is your own git worktree, named in your task, on its local branch. Work and commit only there. Never push, never touch another checkout.
**Aim high.** Do not only fulfil the row. Ask what a player with a small cheap phone, large letters, a screen reader or no sound would feel at that place, and what a writer who is no programmer needs there: a message must say in plain words what is wrong, where, and what to write instead. Make it as good as the best of its kind, then make it small.

Read first, and little: `.agents/skills/studio-lean/SKILL.md`, the skill `nano-coding:nano-coding`, then for each pocket its text (`awk '/^## /{p=($2=="P51.12")} p' docs/book3/phase-51.md`), its code and its tests.

**What "done" means:** somebody else tried to break it and either could not, or what broke is mended and a test holds it. For each pocket do both halves:
1. **As a person.** What would a writer, or the player behind that writer, do that the builder did not think of? Odd but legal input, the second evening, an empty table, a renamed thing, the same thing twice, Hindi and emoji, Windows line ends, two of something where the code expects one. Write it as a small test or a throwaway title. Hold each sentence of the pocket's contract against what the code does.
2. **As a saboteur.** Six to ten deliberate breaks in the code of the pocket. Each must turn a test red. A break that stays green gets a test, or is written down as "changes nothing anybody can see" with the reason.

**Fast sabotage.** Do not compile once for each break. Write all breaks of a module at once as switches in your checkout, `if (studio.kernel.Brk.on(7)) <broken> else <right>`, with this in `kernel/src/main/kotlin/studio/kernel/Brk.kt`:
`public object Brk { private val n = System.getenv("BRK"); public fun on(i: Int): Boolean = n == "$i" }`. Compile once, run the untouched code first (it has to be green, else no number counts), then once for each number:
`for n in $(seq 1 30); do BRK=$n bash docs/book3/wip/s01-quick/run.sh <checkout> script/compiler <classes>; done` takes seconds each. A break that its own class does not catch is run against the neighbouring classes before you call it unnoticed.
Then `git checkout` the files and delete `Brk.kt`: a switch is never committed. `docs/book3/wip/s01-breaks/s09/w4.py` is an example of a script that puts them in.

**Building.** One Gradle build at a time on this computer, by a lock: `bash tools/book3/p.sh :script:compiler:testClasses :sim:testClasses` in your own checkout waits its turn, takes from the build cache what another checkout compiled, and prints the first failure. Compile seldom and much at once. Run tests with `run.sh` (above), without Gradle and without the lock;
`V=6` prints the first lines of each failure. A module whole (`p.sh :script:compiler:test`) once before you hand in. `/home/user/eyes` is the lead's checkout: read only.
Never `clean`, never kill a process you did not start, never loop over processes, never wait in a loop, never remove files outside your scratch folder and checkout. If something is refused: do not repeat it, do not go around it, write it down and go on.

**Mending.** A test that is red first, then the smallest mend, then green. A mend that would change what the words of a contract mean, or that touches another crew's file by more than 20 lines, goes into the report instead.
No word of a title in a test. Never edit `titles/tareekh/**`, `builders/**`, Book 1's ledger. Never loosen a limit, skip or delete a test. No new dependency. No em dashes in texts a person reads. A new `ProblemCode` needs a sentence in `docs/dsl-diagnostics.md`. Files stay under 300 lines, functions under 41.

**Commits.** One for each pocket that changed, subject `P51.12: <what is true now>`, last lines exactly:

      [skip ci]

      Co-Authored-By: Claude Opus 5.6 <noreply@anthropic.com>
      Claude-Session: https://claude.ai/code/session_01Y1KhxaHky6g8eVeMD7Vanp

Format changed files with `ktl.sh <checkout>` before a commit. Commit at least every 20 minutes. Numbers only from a run you saw; never write "done" for something that did not run.

**The block for the hand-in (decision 174).** For each pocket, as soon as it is ready and not at the end of all, one block of at most eight lines into `docs/book3/hand/s01/<id>.md` in the commit of the pocket:
`P51.12 | commit | what the writer or the player gets` · each check of the order ("Done when") with its test by name and its number of tests, run on that commit · the breaks: at least three, six where a save, an answer, the writer's text or a release is touched: what was changed, which test noticed · who calls it in the real app or tool (file:line) ·
what it says when it finds nothing · how it looks at 360 x 568 with letters of 2.0 and words twice as long, or "no screen" · what did not run. A check that did not run is no hand-in.
**The computer** has four processors for all of us: every compile and every row of breaks goes through `bash docs/book3/wip/s01-quick/slot.sh <command>`, two at a time.

**Report**, as the last message, two lines for each pocket: `P51.12 · holds / mended / open · N breaks, M red, K got a test · what a person would have met · which classes ran, how many tests`. Then what you did not get to.
