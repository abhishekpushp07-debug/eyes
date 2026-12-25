# ORDERS

Edition 16, 25 December 2026, 19:50 (India). Written by the planner (Claude) with the owner's permission. Only the planner writes on this branch.

**New in edition 16: the ChatGPT credit is at 7 percent, and the next comes in about a week.**
- **B and E work on,** for one thing: the owner's first app. Their pages are new and short; they need nothing from this page.
- **C and D stop here:** push what is finished, end the goal, cancel the hourly check. Nothing of theirs is missing for the app. Thank you both.
- **Claude finishes Book 1** from where E stops: what is left of part 4, the newest points of the check, Phase 25 (`CLAUDE-CHECK.md`, part 7: for Claude only).
- When the new credit comes, ChatGPT goes on with what the owner wants from it above all: the 3D, the pictures and the films. The owner says when.

Everything below is edition 15 and holds where the lines above do not say otherwise.

**New in edition 15.**
- **Phase 20 is green, the line is free.** Claude's computer has run the whole gate on `studio/d-20-25` at `c9b6f2c4` (16:46, 17 minutes): 2,394 tests, 0 failed, all pictures match. That is the proof for P20.25, P21.25 and P22.25.
- **One gate instead of three.** The parts of B and C that are done count as ready, without gates of their own. E joins everything now, and the whole gate runs on E's joined head only.
- **Claude's check has played Phases 14 to 17 and the repairs of the saves: 46 new points,** and it is right about them. They are repairs 89 to 130. What the owner would meet in his first hour comes first ("part 3"), then his first app, then the rest ("part 4"). So that all four sessions carry the same, some repairs lie with a session that did not build the phase; your page names the files that are yours for it.
- **The letter in brackets on your page decides about the model for a repair:** a small cure that was already tried is S, also in a U pocket.

What was here before is in `orders/archive/` and need not be read. This page changes at most every three hours, unless the line is stuck.

**Read it** with `git fetch origin orders && git show FETCH_HEAD:ORDERS.md`, when `git ls-remote origin orders` shows a new number, and not otherwise. **Then your own page, and no other:** `git show FETCH_HEAD:orders/B.md` (or C, D, E).

| Page | You are this session if | Now |
|---|---|---|
| B | you have the hourly check "Check Eyes Session B": Phases 8 to 13 | repairs 89 to 98 on `repair/b` |
| C | you build Phases 14 to 19 | repairs 99 to 117 on `repair/c` |
| D | you build Phases 20, 21 and 22 | the marks to Phase 22; repairs 118 to 130 on `repair/d` |
| E | you worked on Phases 8 to 13 and your chat began with the GitHub address: Phases 23, 24 and 25 | JOINED 1: B, C and D on one head; then the owner's first app |

## How we work from now

1. **The model follows the tier of the work order.** Every work order has a letter. **U:** builder and checker in GPT-6.3 Astra Ultra. **S:** builder and checker in GPT-6.2 Sol at Extra High; the work orders were written for that. The lead, a watcher, merges, marks and notes: Sol at Extra High. A merge of the session or the director, and every repair that this page or yours calls U, is U. **Nothing below Sol at Extra High, for anything.** This replaces "Ultra for all your workers".
2. **Two agents for an S pocket, three for a U pocket.** S: a builder and a checker. A watcher joins only where "done" names a SHOT or a sound, and it looks at one sheet of all the pictures, not at single files. U: builder, checker and watcher, as before. Nobody checks their own work.
3. **All four sessions work at once, in persistent mode, and each puts its own work in the right order.** First what lies in your own files: building, mounting, your own tests. Then the proofs that need the joined app. Then the marks, in the order of the chain. What you prove on ground that still moves you prove twice; so prove it late, not never.
4. **The whole gate runs in one place: on E's joined head.** B, C and D run the tests of the modules they changed, with ktlint, detekt and apiCheck, on their own machine, and no whole gate. E writes a new line `JOINED <n> <commit>` into its hand note and pushes that commit to `gate/e`: GitHub's machine runs the whole gate with `--continue`, so one answer names every red step, and judges the limits in milliseconds as well. If a run there does not start at all, Claude's computer runs the gate on that commit and writes the answer on top of `docs/checks/gate.md` on `check/gate`.
5. **No second look without a cause, and few words.** A pocket that is built, tested and checked is not tested again because an hour has passed or a merge came in; only when a merge changed a file that the pocket names. One line for a pocket in the hand note, with its three most telling numbers. Logs are searched, never printed. No picture is opened except by a watcher.

6. **Nobody waits for this page.** Your hourly check looks at the branches your page names under "You wait for", not only at `orders`. When one of them has what you wait for, go on by yourself. When your page is done and nothing you wait for has come, take the first open point of the page's "If you are free".

**Give your very best inside these six.** This is to become a phone game that people cannot put down, built as if the best studio in the world would sign it. Beautiful, fast, calm code; no shortcut that somebody has to pay for later. Cheap means no waste; it never means less care.

## Three rules of quality (since edition 8)

1. **A test must notice.** Before a pocket is marked, its checker breaks the one line that carries its purpose, sees a test fail, and puts the line back. No failing test means the test is missing.
2. **Mounted, or not done.** A main file that only its own tests call is not part of the game. `git show FETCH_HEAD:mounted.py > /tmp/mounted.py && python3 -I /tmp/mounted.py HEAD` lists them. For each of yours: mount it; or delete it with its test when the app shows the same thing through other code; or, for a tool that only tests drive, write its path and the reason into `config/unmounted-allow.txt`. A pocket with a file on the list is not marked. The number goes into your hand note at each phase gate and has to reach 0.
3. **A picture shows the real thing.** A reference image is taken of the component that the player gets, with the styles of the kit; only what stands around it may be a stand-in. The watcher asks of every image: would I take this for a real phone?

## The chain

**`studio/e-23-24` is the head of the project from now on.** Until Book 1 is finished:
- **D** sets the marks of Phases 20 to 22 on `studio/d-20-25`; after PHASE 22 FINISHED that branch rests.
- **B, C and D repair on branches of their own: `repair/b`, `repair/c`, `repair/d`.** For part 3 each stays where it stands (D begins with C's head merged in, see its page). Before part 4 each merges E's joined head once (JOINED 1), so that the rest is built on the whole app. Nobody else merges anything.
- **Whose files.** B: `ui/kit`, `ui/hub`, `ui/settings`, `app`, `script`, `sim`, `build-logic`, `platform`, `engine` outside the two folders named next, and for now `ui/phone/.../lock`. C: the rest of `ui/phone`, `engine/.../session`, `engine/.../director`. D: `apps/chat`, `apps/files`, `apps/evidence`, `surfaces`. Exceptions stand on the pages. A point that needs a file of another session: one line into its `docs/questions/`.
- **E joins:** JOINED 1 now, JOINED 2 after part 3 of all three (then the owner's first app), JOINED 3 after part 4. The pictures of the whole app that changed are recorded at each join, once, by E; a watcher looks at one sheet of them.
- Where two sessions changed the same file, the version of the session whose phase it belongs to counts. Your own addition goes on top as a small change with its test. In `engine/.../session` and `engine/.../director` C's shape counts; since 04:55 it holds B's repairs too.
- `docs/ledger.csv`: for each phase the rows of the session that builds it. `*.api` files are made again with the API task, never joined by hand.
- After a merge: the tests of the parts that both sides changed, once.
- E, the last in the chain, builds Phase 25 on the whole app and brings everything into `main` at the end.

## Rules for all

- **Closed:** branches that begin with `story/`. Do not open, quote, merge or copy from them, not even to look. They belong to the writer. The writer is a session of its own (GPT-6.3 Astra, since 13:31 today); if you see its folder `tareekh-story` or its chat, leave them shut. The app is built on the practice story in `titles/tareekh/seasons` and on nothing else, and this repository stays PRIVATE.
- Never touch `main` or another session's branch, except where your page says so. No force push. Push after every few pockets.
- **Waiting is not "blocked".** A pocket that only waits for the mark of an earlier one is `waiting`; its mark is set as soon as the earlier ones are set. Many marks may go into one commit that begins with `chore: marks`.
- "Blocked" is only for a pocket whose own check still fails after three honest tries. Write what, why and two options into `docs/blockers/`, and go on with the rest.
- **Approved by the owner:** P09.25 with 10 to 22 virtual minutes at NORMAL and a longest wait of 15 seconds; P01.24 with exactly the two libraries `libandroidx.graphics.path.so` for `arm64-v8a` and `armeabi-v7a`; P01.16 and P11.21 as `pending-device` until the first green run; P11.16 with 2.835 reloads a run; P11.24 with at most 90 top-level types written by hand, plus a check that Android modules use from `studio.engine.vm` and `studio.engine.world` only the names they use today.
- If another number in a work order is plainly wrong and the thing itself is good, do not stop: write down what you measured and which number you used, finish the pocket, and list it at the end of your phase report. Never do this for a test that shows a real fault.
- "Approved" needs no person. A reference image is approved when it was recorded from the integrated code and another worker has looked at it. Placeholder art, sounds and models are fine for Book 1. A check that needs a phone in a hand, or the owner's own rating, is `pending-device`, never blocked.
- Take the story scripts in `titles/tareekh/seasons` and the fixtures in `titles/_fixtures` from `main`; the repository is private now. Never write, change or shorten a line of the story. Keep out of GitHub: `titles/tareekh/builders`, keys, passwords, `.env` files, Git LFS.
- Questions go into `docs/questions/<your letter>.md` on your own branch, with the answer you would take; go on with that answer. The planner reads them and answers here. Do not ask the owner technical questions.
- To the owner write at most three short lines of simple Hinglish, without technical words.

## Around you

- **Claude's check** works on branches that begin with `check/`. It changes none of your files; what it finds reaches you through these pages. Until now it has read Phases 1 to 17: 127 points. It looks next at Phases 18 and 19 and at repairs 50 to 60, 73, 75 to 79 and 86. Several of the new points were brought by a repair: a repair is finished when its checker has tried to break the game with it, not when its tests are green.
- **The story** is written by a session of its own on `story/tareekh`. Chapter 1 exists; the plan of the whole season is being written and judged. No builder opens that branch, its runs or its logs.
- **After Phase 25** come Book 2 (Phases 26 to 50; yours in it: 36, 37, 48) and two early packs of yours. Nothing of that begins before this page says so.
- **The owner** may send a screenshot, a screen recording or a voice note into your chat when he tries the app. Answer him in at most three short lines of simple Hinglish, without technical words.
