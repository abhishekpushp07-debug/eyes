# For Claude Code: check what ChatGPT has built

Four ChatGPT sessions are building Phases 1 to 25 of the owner's game in this repository. Phases 1 to 13 are marked as done. You check them, while the others go on building. **State on 25 December, 02:08: parts 1 to 4 are finished** (reports for the gate and for Phases 1 to 9 and 11: 35 faults, all passed on; thank you, they were exactly what was needed). **Go on with part 5.** You are the boss: you open the machines below, keep them working, and tell the owner the result. The owner does not read code: at most three short lines of simple Hinglish, no technical words.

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

## 5. The second round

Three checkers again, by part 3, with the same limits. The code is on `origin/studio/b-08-13` for Phases 10 and 13, and on `origin/studio/e-23-24` (the most complete branch) for everything that has a screen.

| Checker | Phase | Look at these first |
|---|---|---|
| 1 | 10, saves | P10.04, P10.05, P10.08, P10.09, P10.13, P10.19, P10.24 |
| 2 | 12, the kit | P12.02, P12.05, P12.09, P12.12, P12.16, P12.21, P12.22 |
| 3 | 13, shell and hub | P13.02, P13.06, P13.09, P13.10, P13.14, P13.15, P13.23 |

Your computer cannot build the Android modules. For a phase with screens two things take the place of running it, and both found real faults tonight:

**A. Is it mounted?** `git show origin/orders:mounted.py > /tmp/mounted.py && python3 -I /tmp/mounted.py origin/studio/e-23-24` names main files that no other main file names: only their own tests call them. For every file of your phase on the list, read the work order and say what it is: a part of the pocket that the player never meets (a fault, also when the pocket is marked done), an old variant beside the code that is really shown (say which), or a tool that tests drive (no fault).

**B. Look at the pictures.** The reference images are in the repository: `git ls-tree -r --name-only origin/studio/e-23-24 | grep 'src/test/snapshots/.*png'`. For each SHOT pocket you check, write its images to `/tmp` with `git show` and look at them, at the smallest size with the largest text (`w360dp-h640dp`, `1.3` or `1.5`) and in `night` first. Then read the test that records them. Three questions: does the image show what "done" in the work order names; is it the real component with the styles of the kit, or something the test draws by itself; would a player take it for a real phone (cut or overlapping text, something out of line, weak contrast, a placeholder where the order asks for the real thing)? One entry for each fault, with the name of the image. An image holds lines of the practice story: never copy them into a report.

**C. After the repairs.** Session B has repaired faults 11 to 39 (the list is `orders/archive/B-repairs.md` on the branch `orders`; all had their commits by 03:12 on 25 December). One checker repeats, for every fault of your own reports, the break that showed it: first on `origin/studio/b-08-13`, and for the faults of Phases 8 and 9 once more on `origin/studio/e-23-24` as soon as B's commits are in it (`git merge-base --is-ancestor`), because Session C holds another shape of the session and the director and brings these repairs into it by hand. `docs/checks/recheck-1.md` on the branch `check/recheck-1`: one line for each: repaired, or still open and why.

**D. The smaller model.** Since 25 December, 04:10, the builders use GPT-6.2 Sol at Extra High for the pockets of tier S (the letter in the heading of each work order) and GPT-6.3 Astra Ultra for tier U. You are the only reviewer here that is another model. So in every phase you check, break one line in at least five S pockets of your own choice as well, and say in the report which of the faults you found lie in S pockets.

Your report on Phase 10 (ten faults) went to Session B at 04:10 as repairs 40 to 49. Phases 14 to 24 come when they are marked; this file will say so. At the end again three lines for the owner, then stop.
