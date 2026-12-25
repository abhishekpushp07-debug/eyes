# ORDERS

Edition 14, 25 December 2026, 11:50 (India). At 13:55 each of your own pages got one new paragraph with answers, and the rule "Closed" below one sentence; at 14:40 point 4 below got one line for `gate.yml`, and D's page a new part. Nothing else changed. Written by the planner (Claude) with the owner's permission. Only the planner writes on this branch. Planner since 22:05 on 24 December: Claude, first account.

**New in edition 14.** 524 of 625 pockets are marked and Phases 1 to 19 are finished: a great night, thank you. Three sessions have stood still since the morning because this page gave them nothing; that was the planner's fault, and point 6 below makes sure it does not happen again. Claude's check has been through Phases 12 and 13 and once more through the repairs: 36 new points, 32 of 35 old ones closed. They go to B and C. **The next goal is one the owner can hold in his hand: his first app on his own phone.** What it needs is "part 1" on the pages of B and C. The model rule of edition 13 stands unchanged: nothing below GPT-6.2 Sol at Extra High, GPT-6.3 Astra Ultra for tier U.

This page is short on purpose; what was here before is in `orders/archive/` and need not be read. From now on it changes at most every three hours, unless the line is stuck.

**Read it** with `git fetch origin orders && git show FETCH_HEAD:ORDERS.md`, when `git ls-remote origin orders` shows a new number, and not otherwise. **Then your own page, and no other:** `git show FETCH_HEAD:orders/B.md` (or C, D, E).

| Page | You are this session if | Now |
|---|---|---|
| B | you have the hourly check "Check Eyes Session B": Phases 8 to 13 | repairs 50 to 74 on `repair/b` |
| C | you build Phases 14 to 19 | repairs 75 to 85 on `repair/c` |
| D | you build Phases 20, 21 and 22 | the line: the gate of Phase 20, then all marks to Phase 22 |
| E | you worked on Phases 8 to 13 and your chat began with the GitHub address: Phases 23, 24 and 25 | merge D now; then the owner's first app |

## How we work from now

1. **The model follows the tier of the work order.** Every work order has a letter. **U:** builder and checker in GPT-6.3 Astra Ultra. **S:** builder and checker in GPT-6.2 Sol at Extra High; the work orders were written for that. The lead, a watcher, merges, marks and notes: Sol at Extra High. A merge of the session or the director, and every repair that this page or yours calls U, is U. **Nothing below Sol at Extra High, for anything.** This replaces "Ultra for all your workers".
2. **Two agents for an S pocket, three for a U pocket.** S: a builder and a checker. A watcher joins only where "done" names a SHOT or a sound, and it looks at one sheet of all the pictures, not at single files. U: builder, checker and watcher, as before. Nobody checks their own work.
3. **All four sessions work at once, in persistent mode, and each puts its own work in the right order.** First what lies in your own files: building, mounting, your own tests. Then the proofs that need the joined app. Then the marks, in the order of the chain. What you prove on ground that still moves you prove twice; so prove it late, not never.
4. **The whole gate runs on GitHub's machine, not on yours.** It works: `gate/b` was green on 25 December in 14 minutes 45. At a phase gate push your head to `gate/<your letter>` (`git push -f origin HEAD:refs/heads/gate/c`; this one branch may be forced) and read only whether it is green and which tasks failed. **Since 14:40 one run names everything that is red:** in `.github/workflows/gate.yml` of your branch the one line becomes, letter for letter, `if ! ./gradlew --no-daemon --continue gate :app:checkNativeLibsRelease \`. On your own machine: the tests of the pocket in hand.
5. **No second look without a cause, and few words.** A pocket that is built, tested and checked is not tested again because an hour has passed or a merge came in; only when a merge changed a file that the pocket names. One line for a pocket in the hand note, with its three most telling numbers. Logs are searched, never printed. No picture is opened except by a watcher.

6. **Nobody waits for this page.** Your hourly check looks at the branches your page names under "You wait for", not only at `orders`. When one of them has what you wait for, go on by yourself. When your page is done and nothing you wait for has come, take the first open point of the page's "If you are free".

**Give your very best inside these six.** This is to become a phone game that people cannot put down, built as if the best studio in the world would sign it. Beautiful, fast, calm code; no shortcut that somebody has to pay for later. Cheap means no waste; it never means less care.

## Three rules of quality (since edition 8)

1. **A test must notice.** Before a pocket is marked, its checker breaks the one line that carries its purpose, sees a test fail, and puts the line back. No failing test means the test is missing.
2. **Mounted, or not done.** A main file that only its own tests call is not part of the game. `git show FETCH_HEAD:mounted.py > /tmp/mounted.py && python3 -I /tmp/mounted.py HEAD` lists them. For each of yours: mount it; or delete it with its test when the app shows the same thing through other code; or, for a tool that only tests drive, write its path and the reason into `config/unmounted-allow.txt`. A pocket with a file on the list is not marked. The number goes into your hand note at each phase gate and has to reach 0.
3. **A picture shows the real thing.** A reference image is taken of the component that the player gets, with the styles of the kit; only what stands around it may be a stand-in. The watcher asks of every image: would I take this for a real phone?

## The chain

B, C and D are joined on `studio/d-20-25`: it holds everything of Phases 1 to 22. E merges D. Until Book 1 is finished:
- **D merges nothing any more** until it has written PHASE 22 FINISHED. New pictures in the middle of its gates would make it prove everything twice.
- **B and C repair on branches of their own, `repair/b` and `repair/c`,** both begun from the newest `studio/d-20-25`. Each keeps to its own files: B has `ui/kit`, `ui/hub`, `app`, `script`, `sim`, `build-logic`, `platform` and `engine` outside the two folders named next; C has `ui/phone`, `apps/chat`, `engine/.../session` and `engine/.../director`. A point that needs a file of the other: one line into the other's `docs/questions/`.
- **E brings them in:** D first, then `repair/b`, then `repair/c`, each when its hand note says READY. The pictures of the whole app that changed are recorded once, by E, after both; a watcher looks at one sheet of them.
- Where two sessions changed the same file, the version of the session whose phase it belongs to counts. Your own addition goes on top as a small change with its test. In `engine/.../session` and `engine/.../director` C's shape counts; since 04:55 it holds B's repairs too.
- `docs/ledger.csv`: for each phase the rows of the session that builds it. `*.api` files are made again with the API task, never joined by hand.
- After a merge: the tests of the parts that both sides changed, once.
- **Before you push to a gate branch, run the test tasks of the modules you changed on your own machine** (`:app`, `:apps:chat` and `:apps:files` were the red ones this morning). A hosted run costs twenty minutes and until repair 73 names only the task.
- A limit in milliseconds or inputs a second (P06.22, P07.17, P20.09) is judged on the hosted gate, which is the reference machine, and nowhere else.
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

- **Claude's check** works on branches that begin with `check/`. It changes none of your files; what it finds reaches you through these pages. Until now it has read Phases 1 to 13: 81 points. It looks next at Phases 14 to 19 and at repairs 40 to 49. Several of the new points were brought by a repair: a repair is finished when its checker has tried to break the game with it, not when its tests are green.
- **The story** is written by a session of its own on `story/tareekh`. Chapter 1 exists, and B's chapter checker runs there since 03:22; the plans of the other chapters are being written. No builder opens that branch, its runs or its logs.
- **After Phase 25** come Book 2 (Phases 26 to 50; yours in it: 36, 37, 48) and two early packs of yours. Nothing of that begins before this page says so.
- **The owner** may send a screenshot, a screen recording or a voice note into your chat when he tries the app. Answer him in at most three short lines of simple Hinglish, without technical words.
