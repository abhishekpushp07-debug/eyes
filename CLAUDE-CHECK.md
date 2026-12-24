# For Claude Code: check what ChatGPT has built

Four ChatGPT sessions are building Phases 1 to 25 of the owner's game in this repository. Phases 1 to 9 and 11 are marked as done. You check them now, while the others go on building. You are the boss: you open the machines below, keep them working, and tell the owner the result. The owner does not read code: at most three short lines of simple Hinglish, no technical words.

**Limits.** Change no code, no test, no ledger row, and no branch but your own `check/...`. No pull requests. Do not open `titles/tareekh/builders/`, nor any branch that begins with `story/`. Never copy a line of the story into a report. Check exactly what is listed here, not more: the owner wants the highest quality at half the usual cost. How to read and print little stands in `.agents/skills/studio-lean/SKILL.md` on the branch `orders`; it holds for you and for every machine.

**Somebody may have begun before you**, perhaps from another account. Look first: `git ls-remote --heads origin 'check/*'`. A phase that has a finished report on its branch `check/phase-NN` is done; go on with what is missing. Push every report as soon as it is written, so that the next one can go on where you stop.

## 1. One machine first: can a Claude computer build this app?

A machine is a thread of its own. If you cannot start threads, use agents of your own, one after the other.

1. In the repository: `git fetch origin orders main studio/b-08-13`, then `git checkout --detach origin/studio/b-08-13`. For the tests, and never to be committed: `git checkout origin/main -- titles/tareekh/seasons titles/_fixtures`.
2. `git show origin/orders:machine.sh > /tmp/machine.sh && bash /tmp/machine.sh`. Its last line decides:
   - `machine: READY`: go on.
   - `machine: BLOCKED <sites>`: this computer may not reach those sites. Propose a change of the cloud environment: add the sites to the allowed domains by their exact names, leave the package managers on, and use the text of `machine.sh` as the setup script. The owner only presses accept on the card. Then the same task again in a new thread.
   - `machine: FAILED ...`: find the cause, repair it, run it again.
3. `./gradlew :kernel:test`, then once `./gradlew gate --continue`. One build at a time, `--max-workers=2` if memory runs out.
4. Known and being repaired by Session B: the length of Episode 1 (P09.25), the number of native libraries (P01.24), and gates that wait for these. Everything else that is red goes into the report `docs/checks/gate.md` on the branch `check/gate`: the task, the first message, the cause.

## 2. Then three checkers at the same time

| Checker | Phases | Look at these first; most later work stands on them |
|---|---|---|
| 1 | 1 to 4 | P01.15, P01.04, P02.01, P02.02, P03.09, P03.05, P04.02, P04.12 |
| 2 | 5 to 7 | P05.04, P05.13, P05.18, P06.01, P06.07, P06.20, P07.02, P07.15 |
| 3 | 8, 9 and 11 | P08.01, P08.09, P08.21, P09.04, P09.08, P09.24, P11.05, P11.14 |

Give each this task: "You are checker N. Follow part 3 of CLAUDE-CHECK.md on the branch orders of this repository." Give each the owner's permission too.

## 3. What a checker does

The work orders of all 25 phases are on the branch `orders`: `git checkout origin/orders -- docs/book1` (never commit them). Read one pocket, not the whole phase: `awk '/^## /{p=($2=="P08.21")} p' docs/book1/phase-08.md`. The code is on `origin/studio/b-08-13`; prepare your copy as in part 1. For every phase take five pockets: those named above, the gate pocket, and one or two of your own choice.

1. Read the work order, then the code. Does it do what is asked, also at the edges: empty, very long, twice, out of order, killed in the middle?
2. Break it on purpose: change one line of the code so that it is wrong, run the tests of that pocket, and put the line back with `git checkout`. If the tests stay green, the test is a fault.
3. Look for work that only looks done: tests that assert nothing, are switched off or skipped; limits looser than the work order's; code that knows the test's input; a mark whose numbers no test gives.
4. Look at it as a good engineer: something slow on a path that runs for every message, something that cannot be understood, two versions of one thing.

Write `docs/checks/phase-NN.md` and push it on the branch `check/phase-NN`. First line: `GO` or `FAULTS: <number>`. Then one entry for each fault: pocket, file and line, what is wrong, how you saw it, the smallest repair. Only what you have seen yourself. No praise, no style remarks.

## 4. At the end

When all reports are pushed, tell the owner in three lines: how many phases were checked, how many faults were found, and that the planner passes them on to ChatGPT. Then stop.
