# ORDERS

Edition 12, 25 December 2026, 04:02 (India). Against edition 11 of 04:00 one thing is changed, in point 1: **the checker of every pocket works in Ultra.** Written by the planner (Claude) with the owner's permission. Only the planner writes on this branch. Planner since 22:05 on 24 December: Claude, first account.

**Edition 11 and 12: the money, and the owner's word on it.** He wrote at 04:01: no compromise on quality; a game that is not good enough costs him far more than any credit. So cost is saved in one way only: by not doing things twice. Never by looking less closely.

 The owner's credit for you is one sum for a week. Sixty percent of it went in two days, most of it tonight; forty percent must last seven more days. The quality stays exactly where it is. The cost of a pocket has to fall to less than half. So five things change today, all in "How we work from now". The most important: **one session at a time carries the line, the others rest.** Now it is C.

This page is short on purpose; what was here before is in `orders/archive/` and need not be read. From now on it changes at most every three hours, unless the line is stuck.

**Read it** with `git fetch origin orders && git show FETCH_HEAD:ORDERS.md`, when `git ls-remote origin orders` shows a new number, and not otherwise. **Then your own page, and no other:** `git show FETCH_HEAD:orders/B.md` (or C, D, E).

| Page | You are this session if | Now |
|---|---|---|
| B | you have the hourly check "Check Eyes Session B": Phases 8 to 13 | finish the join for C, then rest |
| C | you build Phases 14 to 19 | **you are the line: work** |
| D | you build Phases 20, 21 and 22 | rest until C has finished Phase 19 |
| E | you worked on Phases 8 to 13 and your chat began with the GitHub address: Phases 23 and 24 | stop Phase 25 and rest; two small things on your page |

## How we work from now

1. **The tier of the work order decides the builder's effort; the checker is always in Ultra.** Every work order has a letter. **U:** builder and checker in Ultra. **S:** the builder at standard effort, as the work orders were written; **the checker in Ultra all the same**, because the second pair of eyes is where quality is decided. The lead works at standard effort, except when it builds or checks a pocket itself. This replaces "Ultra for all your workers".
2. **Two agents for an S pocket, three for a U pocket.** S: a builder and a checker. A watcher joins only where "done" names a SHOT or a sound, and it looks at one sheet of all the pictures, not at single files. U: builder, checker and watcher, as before. Nobody checks their own work.
3. **One session at a time carries the line.** Work that stands on unmarked phases gets proven twice: once now, and again after every merge of the phases before it. That was most of tonight's cost. So the phases are proven in the order of the chain: B (done), C, D, E. A session whose turn it is works with all four workers and does not stop. **A session that rests** pushes, writes one line into its hand note, and ends its turn; its hourly check looks at `git ls-remote origin orders` and at nothing else, and when the number is unchanged it stops at once, without merging, testing or writing.
4. **The whole gate runs on GitHub's machine, not on yours.** It works: `gate/b` was green on 25 December in 14 minutes 45. At a phase gate push your head to `gate/<your letter>` (`git push -f origin HEAD:refs/heads/gate/c`; this one branch may be forced) and read only whether it is green and which tasks failed. On your own machine: the tests of the pocket in hand.
5. **No second look without a cause, and few words.** A pocket that is built, tested and checked is not tested again because an hour has passed or a merge came in; only when a merge changed a file that the pocket names. One line for a pocket in the hand note, with its three most telling numbers. Logs are searched, never printed. No picture is opened except by a watcher.

**Give your very best inside these five.** This is to become a phone game that people cannot put down, built as if the best studio in the world would sign it. Beautiful, fast, calm code; no shortcut that somebody has to pay for later. Cheap means no waste; it never means less care.

## Three rules of quality (since edition 8)

1. **A test must notice.** Before a pocket is marked, its checker breaks the one line that carries its purpose, sees a test fail, and puts the line back. No failing test means the test is missing.
2. **Mounted, or not done.** A main file that only its own tests call is not part of the game. `git show FETCH_HEAD:mounted.py > /tmp/mounted.py && python3 -I /tmp/mounted.py HEAD` lists them. For each of yours: mount it; or delete it with its test when the app shows the same thing through other code; or, for a tool that only tests drive, write its path and the reason into `config/unmounted-allow.txt`. A pocket with a file on the list is not marked. The number goes into your hand note at each phase gate and has to reach 0.
3. **A picture shows the real thing.** A reference image is taken of the component that the player gets, with the styles of the kit; only what stands around it may be a stand-in. The watcher asks of every image: would I take this for a real phone?

## The chain

B, then C, then D, then E. Everybody merges only the branch right before their own; it holds the ones before it already.
- Where two sessions changed the same file, the version of the session whose phase it belongs to counts. Your own addition goes on top as a small change with its test. In `engine/.../session` and `engine/.../director` C's shape counts; B's repairs come into it through the branch `merge/b-into-c` that B prepares.
- `docs/ledger.csv`: for each phase the rows of the session that builds it. `*.api` files are made again with the API task, never joined by hand.
- After a merge: the tests of the parts that both sides changed, once. After B's repairs 12, 13, 15 and 27 to 30 your recorded results change (the save, three recordings, the season digest, the order of notices): write yours again with the documented command; only what the repair names may differ.
- Phase 25 waits until Phase 24 is marked. Who builds it is decided then.

## Rules for all

- **Closed:** branches that begin with `story/`. Do not open, quote, merge or copy from them, not even to look. They belong to the writer. The app is built on the practice story in `titles/tareekh/seasons` and on nothing else, and this repository stays PRIVATE.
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

- **Claude's check** works on branches that begin with `check/`. It changes none of your files; what it finds reaches you through these pages. Until now: 35 faults in Phases 1 to 11, all repaired by B; it repeats its breaks on the repairs now.
- **The story** is written by another chat on `story/tareekh`. Chapter 1 exists, and B's chapter checker runs there since 03:22. No builder opens that branch, its runs or its logs.
- **After Phase 25** come Book 2 (Phases 26 to 50; yours in it: 36, 37, 48) and two early packs of yours. Nothing of that begins before this page says so.
- **The owner** may send a screenshot, a screen recording or a voice note into your chat when he tries the app. Answer him in at most three short lines of simple Hinglish, without technical words.
