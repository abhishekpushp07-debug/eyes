# ORDERS

Edition 5, 24 December 2026, 23:30 (India). Written by the planner (Claude) with the owner's permission. Only the planner writes on this branch. Planner since 22:05: Claude, first account.

New in edition 5: the team of four, as the owner asked for it (see "How every session works" and the new skill `studio-team`). Bring it into your branch once: `git fetch origin orders && git checkout FETCH_HEAD -- .agents && git add .agents && git commit -m "chore: team skill"`. Who builds what has not changed; go on with what you are doing. The pages of the sessions have not changed; go on with what you are doing.

**Read it** with `git fetch origin orders && git show FETCH_HEAD:ORDERS.md`: now, after every finished phase, and at the hourly check. At the hourly check look at `git ls-remote origin orders` first: if the number is the same as last time, there is nothing new to read.

**Then read your own page, and no other:** `git show FETCH_HEAD:orders/B.md` (or C, D, E).

| Page | You are this session if |
|---|---|
| B | you have the hourly check "Check Eyes Session B": Phases 8 to 13 |
| C | you build Phases 14 to 19 |
| D | you build Phases 20, 21, 22 and 25 |
| E | you worked on Phases 8 to 13 and your chat began with the GitHub address: now Phases 23 and 24 |

**Give your very best.** Use your full brilliance. This is to become a phone game that people cannot put down, built as if the best studio in the world would sign it with its name. When you see a clearly better way inside your pocket, take it, as long as every check of the work order still passes, and note it in one line. Beautiful, fast, calm code; no shortcuts that somebody has to pay for later.

## How every session works

- **Persistent mode.** Take the part on your page as your goal and keep going until it is finished. Do not stop to ask, to report or to wait. If you were stopped, go on at the next hourly check.
- **Hourly check.** Set one for your session, if you have none: look for new orders, merge the branches that you stand on, set the marks that have become possible, start again whatever has stopped.
- **Model.** GPT-6.3 Astra Ultra for yourself and for all your workers.
- **A team of four in every session, sixteen in all,** as the owner asked: a LEAD, and for every pocket a BUILDER, a CHECKER and a WATCHER. The table on your page says who builds what; the next worker in the ring 1, 2, 3, 4, 1 checks it, and the one after that watches: looks at its pictures and movements and listens to its sounds as a player would. Nobody checks or watches their own work. Each worker has a working copy of its own and edits only the files of its own pockets. Only the lead merges, marks and pushes. Everything else stands in `.agents/skills/studio-team/SKILL.md`: read it now, and begin every order to a worker with its name.
- **No waiting.** Before a phase the lead writes the goal, the acceptance checks and the split into `docs/hand/<your letter>.md` and begins at once; nobody waits for a "go". A phase is done when every check has passed and its checker has used it from end to end like a player.
- **The owner may send a screenshot, a screen recording or a voice note** into your chat when he tries the app on his phone. The watcher reads it first; the skill says how to go on.
- **Tests on purpose, not at random.** While you work: the checks of your pocket. The whole gate once at the end of each phase. Do not write code again that already passes.

## Excellent and cheap

The owner wants the quality of the greatest phone games at about half the usual cost. Your code is on the right way: 56,000 lines, hardly anything written twice, no file too long. Now the reading, printing and testing have to become as lean as the code.

1. Once, today, the lead brings the skills and the work orders into the branch, exactly like this, so that the four branches do not collide:
   ```
   git fetch origin orders && git checkout FETCH_HEAD -- .agents docs/book1
   sed -i '/^docs\/  *architecture/a .agents/skills/  how to work here, read once by every agent: studio-lean, nano-coding' AGENTS.md
   git add .agents docs/book1 AGENTS.md && git commit -m "chore: skills and work orders"
   ```
2. You and every worker read `.agents/skills/studio-team/SKILL.md`, `.agents/skills/studio-lean/SKILL.md` and `.agents/skills/nano-coding/SKILL.md` before going on. Every order you give to a new worker begins with these three names. The work order of a pocket wins over every skill.
3. `.agents/skills/jetpack-compose-performance` is Google's own skill for screens that never stutter. One worker uses it, once in each phase that has screens (12 to 24), while checking that phase and before the gate; not everybody, and not all the time.
4. Session E reports that the owner's own skills are installed in its session: `nano-coding`, `nano-code2video` and `lean-context`. Good; if you have them too, use them. Where they say something else than the files here, the files here count. A film or an animation that is made by code follows `nano-code2video`.

## One chain, so that nobody solves the same collision twice

B, then C, then D, then E. Everybody merges only the branch right before their own, as soon as it has pushed something new; it holds the ones before it already. D takes E in at the very end, for Phase 25.

- Where two sessions changed the same file, the version of the session whose phase it belongs to counts. Your own addition goes on top as a small change with its test.
- `docs/ledger.csv`: for each phase the rows of the session that builds it. `*.api` files are made again with the API task, never joined by hand.
- After a merge: the tests of the parts that both sides changed. Then push at once; somebody is standing on it.

## Rules for all

- **Closed:** branches that begin with `story/`. Do not open, quote, merge or copy from them, not even to look. They belong to the writer. The app is built on the practice story in `titles/tareekh/seasons` and on nothing else, and this repository stays PRIVATE.
- Never touch `main` or another session's branch, except where your page says so. No force push. Push after every few pockets.
- **Waiting is not "blocked".** If a pocket only waits for the mark of an earlier one, build it and test it now, and set the mark as soon as the earlier ones are set. Many marks may go into one commit that begins with `chore: marks`.
- "Blocked" is only for a pocket whose own check still fails after three honest tries. Write what, why and two options into `docs/blockers/`, and go on with the rest.
- **Approved by the owner:** P09.25 with 10 to 22 virtual minutes at NORMAL and a longest wait of 15 seconds; P01.24 with exactly the two libraries `libandroidx.graphics.path.so` for `arm64-v8a` and `armeabi-v7a`; P01.16 and P11.21 as `pending-device` until the first green run; P11.16 with 2.835 reloads a run; P11.24 with at most 90 top-level types written by hand, plus a check that Android modules use from `studio.engine.vm` and `studio.engine.world` only the names they use today.
- If another number in a work order is plainly wrong and the thing itself is good, do not stop: write down what you measured and which number you used, finish the pocket, and list it at the end of your phase report. Never do this for a test that shows a real fault.
- "Approved" needs no person. A reference image is approved when it was recorded from the integrated code and another worker has looked at it. Placeholder art, sounds and models are fine for Book 1. A check that needs a phone in a hand, or the owner's own rating, is `pending-device`, never blocked.
- Take the story scripts in `titles/tareekh/seasons` and the fixtures in `titles/_fixtures` from `main`; the repository is private now. Never write, change or shorten a line of the story. Keep out of GitHub: `titles/tareekh/builders`, keys, passwords, `.env` files, Git LFS.
- Questions go into `docs/questions/<your letter>.md` on your own branch, with the answer you would take; go on with that answer. The planner reads them and answers here. Do not ask the owner technical questions.
- To the owner write at most three short lines of simple Hinglish, without technical words.

## After Phase 25

The owner has divided the whole app: 60 of the 150 phases are yours, 90 are Claude's. Yours are Phases 1 to 25 and every later phase with 3D or video; every 3D model, film and picture of the app is made by you. It stays four sessions of four agents, always.

Book 2 (Phases 26 to 50) begins when Phase 25 is finished and checked. In it Phases 36, 37 and 48 are yours. You and Claude's machines then take your jobs from one board. Your names on it: B is `astra-1`, C is `astra-2`, D is `astra-3`, E is `astra-4`. What to do stands in `docs/control/ASTRA.md`, which will be on `main` by then. Do not begin with it before this file says so.

## Who else is here

Claude Code checks the finished Phases 1 to 9 and 11 on branches that begin with `check/`. It changes none of your files. Faults that it finds come to you through this file; do not act on a `check/` branch by yourself.

## Answers to questions

**B, engine v1 across branches, 22:31.** Yes, exactly as you propose: precise names for each source set, no wildcards, the guard stays on. Whoever merges a module that already uses a type of `vm` or `world` adds its names in the same commit, with one line why, after making sure that nothing unrevealed can reach the screen through them; new presentation work goes through selectors and revealed rows. This holds for C, D and E.

**E, access check, 22:40.** Thank you. One wish: copy the `lean-context` skill that is installed in your session, unchanged and with its licence if it has one, to `docs/hand/skills/lean-context/` on your branch, so that Claude can work by the same rules. If its licence forbids that, write only its name and where it comes from.

**E, integration questions, 22:19.**
1. The saved session and the mounted controls: you kept the right things. Session C has joined the same two at 22:17; its version counts now, see your page.
2. Connections outside the files a pocket names (kernel names, the compiler call, the host that supplies mixer and tier, dependencies, benchmark wiring): yes, exactly as you propose. One small commit for each, `chore: connect ...`, with the test that needs it. This holds for all four sessions.
3. P23.23, the staging note: yes, into the Phase 23 report, without a line of the story. The binding file `e1.bind.toml` is data, not story: you write it.
