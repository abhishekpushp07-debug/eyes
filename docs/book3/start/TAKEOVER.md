# Take over here

Written on 31 December 2026, 04:20 UTC (9:50 AM Indian time), by the CTO of the first account, for the CTO of the third. Two teams worked before you: the first until 30 December, 14:53 UTC, the second from 16:21 UTC of that day until 31 December, 02:30 UTC. Both have pushed everything and rest. You begin with fresh computers and fresh heads, and with all their pages.

## 1. Which page is right

| For | Page | Note |
|---|---|---|
| the owner's order | `PROMPT.md` | above everything but his newer words to you |
| the state, the round, each crew's first line | `WORK.md` | by the second CTO, and newer than this page if its date says so: then WORK.md wins |
| how to lead, judge, ask, pause, join | `HANDBOOK.md` | still right; what came after it is in section 4 |
| the text for each crew | `crews/sNN.md`, `crews/s11.md` | written anew today for you |
| rules | `../DECISIONS.md` | the newest number wins; read 147 to the end once |
| the true count | `python3 docs/book3/start/count.py` | no other number goes to the owner |
| the join | `../resume/keeper.md` on `book3/keeper-page` | round eighteen in every detail |
| a crew | `../resume/sNN.md`, then `../hand/sNN.md`, on `book3/sNN` | newest block first |
| a verdict | `verdicts.csv` | the last row of a pocket counts |

**Old clocks are over.** Every page that says "after the waking", "06:11 UTC" or "5 January" means the second team. For you it means now. The sessions, helpers, alarms and paths (`/home/user/...`) on those pages do not exist for you. In `WORK.md` the section "The first work of each crew, as the last team left it", with its waves, is of the first team and void, that work is done: section 3 here replaces it. The paragraph "Who breaks whom" below it still holds.

## 2. Your first hour

1. `git fetch origin "+refs/heads/book3/*:refs/remotes/origin/book3/*"`; if `git rev-parse --is-shallow-repository` says true, the same with `--unshallow`. Without this `count.py`, `table.py` and `board.py` see nothing.
2. **Is it still?** `git for-each-ref --sort=-committerdate --format='%(committerdate:iso) %(refname:short) %(objectname:short=9)' refs/remotes/origin/book3 | head`. When the newest commit on `joined` or a crew's branch is younger than thirty minutes and not yours, the second account still works: tell the owner in one line, and wait. Later heads than in section 5 are no alarm.
3. **These pages into the shared branch.** They lie on `book3/handover`. If `git merge-base --is-ancestor origin/book3/handover origin/book3/joined` says no: in a worktree of your own `git checkout --detach origin/book3/joined`, `git merge --no-edit origin/book3/handover`, look that only `docs/book3/start` changed, `git push origin HEAD:book3/joined`. From then on nobody writes on `book3/handover`.
4. Count and look only in that worktree, renewed before each count (`git fetch`, `git checkout --detach origin/book3/joined`): the default branch `main` has none of our tools and pages. `python3 docs/book3/start/count.py`: on 31 December, 02:30 UTC, it said 235 of the 625.
5. Your three helpers (`crews/s11.md`), the keeper first. Then the first wave.
6. Your own review alarm (`send_later`, 15 minutes), and three lines to the owner.

## 3. The waves, and why in this order

| Wave | Crews | Why |
|---|---|---|
| 1 | S14, S02, S03, S04 | their red tests hold up round eighteen, and with it everybody |
| 2 | S01, S06, S13, S08 | the ground: P51.06, P51.22, P55.06, P55.08 · P58.12 · the wall of the last lines (170), without which no evening can be played to its end · P62.07 |
| 3 | S07, S09, S10, S05 | Phases 59, 63 and 64 are nearest to being closed; P57.23 |
| 4 | S12, S15 | they break for others first (S12: P59.11, P59.12), then their own |

A wave starts when every crew of the one before has pushed its first hand page. A crew that waits for the first Android build of its computer reads, breaks by reading, and runs pure modules.
**The nearest goal that the owner can see:** round eighteen joined, then the first phase closed. That is 59: S13's wall, S07's evening mended, then somebody of S08 who has not read decisions 170 and 172 plays `p59` from start to end. After it 62, 63, 64.
**Who gives whom a red light:** S03's JOIN comes after S01's · S07 waits for S13 (170) and for S12's breaks · S15's P73.20 waits for P73.19 · for round nineteen S01's head is not joined below 3af8e10df, nor before `:script:compiler` and `:app` are whole on it (its 358ecd2a4 lies in round eighteen and stays there) · S05's 5c86f69a3 does not compile: it is never itself the head of a join, newer heads above it are fine.

## 4. Rules that are newer than the handbook

- **A hand-in** is one block: each check of the order with its test, the breaks (three, six where it is serious) and who noticed, and three answers: who calls it in the real app, what it says when it finds nothing, how it looks at 360 x 568 with letters at 2.0 and words twice as long (171, 174).
- **Before it** the whole module of every file it changes has run, once for all pockets that go together (179). 102 named tests were green and three others in the same module red.
- **Your verdict** comes after the word of every breaker you have named, never before (177). The examiner reads first and breaks it twice in ways that are not on the list; the answer comes within half an hour.
- **`done` stands only on `done`** (154). Accepted work on ground that is not done is `waiting` and needs no new hand-in on the day its ground is done (175), but it needs your hand: a new `accept` row in `verdicts.csv` for each pocket that stood on it. P65.10, P65.11 and P55.13 stand in the list `wait` inside `count.py` too: take them out there when P65.08 and P51.22 are done. So the shortest way to a higher number is the ground.
- **In a crew of four:** the lead hands in, two break what they did not build, one mends. What touches saves, answers, the writer's text or a release is broken by another crew (174). Who breaks whom: `WORK.md`.
- **Nothing new** before a crew has six or fewer built pockets (174).
- **Every page with a question or an answer of the writer:** the way out keeps its place and the words scroll (167).
- **What a release must not carry** stands in one list, `RoundEnd.HELD`, and `# MEANT: why` lets a wanted thing through (157, 177, 178).
- **From round eighteen on** `ledgerCheck` has to be green whole (175).
- **Skills:** everybody works with `nano-coding` and `lean-context`; where they name another model for helpers, the owner's order wins (147).

## 5. What stood on GitHub on 31 December, 04:10 UTC

Checked today: each head is the same here and on GitHub; from the first hand-over (7ac6325b6) to these heads no change under `titles/tareekh` or `builders/`, no key, no APK.

| Branch | Head | Branch | Head |
|---|---|---|---|
| joined | 34db97f7d | s08 | 22c354d8f |
| s01 | 224e48a85 | s09 | d4250b0ce |
| s02 | 9a2ecde17 | s10 | e31d4d340 |
| s03 | bf7fcddaf | s11 | 12f8634ed |
| s04 | cd0b47a11 | s12 | 29dcb3b3a |
| s05 | a4eca319f | s13 | 54572da29 |
| s06 | c2c581051 | s14 | 6a72a1382 |
| s07 | 196af1a68 | s15 | 9b541e673 |
| round18-trial | 112ce77dd, red: only its mends are made on it | keeper-page | c4c45f485 |

235 done, 173 built, 25 back, 40 waiting (ground, phone, story, build), 152 not begun. No phase is closed. Nothing has run on a real phone. Round seventeen is joined and green (176).
`round16-trial` and `round17-trial` are history. `book3/s06-w1` lies whole in `book3/s06`; nobody pushes there, and it is deleted only on the owner's word.

## 6. What it costs, and what went wrong

- **All sixty at full speed use one five-hour window in about an hour, and that is about a quarter of the week** (163). So such an account carries about four hours of full work a week. Measure yours after the first wave (HANDBOOK, section 4) and tell the owner the number early.
- A waking of all crews costs three to four points of the week before a line is written. Wake them once for a whole window and not three times for a little.
- One stop word for everybody (154). It went out at 82 percent, all stood still after four to six minutes, and that cost five points, the machines' last tests four more. So: at about 87 percent of the window or 91 of the week, and at 95 nothing moves.
- **A computer falls asleep some minutes after the last turn of its session, and a run dies with it** (175). Two crews lost whole nights. No run is left alone in a pause.
- A container can start anew in the middle of a run; then breaks stay in the sources of every worktree. `git status` in each before anything else.
- After every merge: `git status`, compile all test sources, then commit. `git commit -a` after a conflict commits the conflict, and a merge without any conflict may not compile either (S01's d315a08a1).
- The permission check refused whole test runs in the sessions of S02 and S14. **That still stands for the new S02 and S14:** the whole run of every module is not started, split or given to anybody else until the owner has typed his yes in that very session. Ask him for it once, in your first report, with the exact names "Eyes S02 · Phase 52" and "Eyes S14 · Phases 70 and 71". Until then these two run the classes a change touches, mend, and break for others. Any other session that is refused a step: the same, other work and one line to the owner, no way around it.
- `batches.py` leaves out a test whose name has spaces, and then prints green.

## 7. Questions you will have

- *A crew's page has no "first three steps".* Then its line in the table of `WORK.md` is the first step (S06 has its list further down: "First after the waking").
- *A page and the ledger do not agree.* The run decides. Nobody marks `done` by memory.
- *The board shows more pockets than `count.py`.* It counts the message forms of Phase 63 above 25 too. The owner gets the number of the 625.
- *A crew says a hash is missing.* `git fetch` with the line of section 2. Local branches such as `keeper/round18` or `s09-lead` were never pushed; what they held lies in the branch or in `wip/`.
- *A patch does not apply.* Its base stands in its first line: apply it there, then merge. `git apply --3way` helps.
- *May Book 2 be used?* Read `book2/work-*`, never write there; it goes on moving. `../BOOK2.md`.
- *Something needs the story.* Machinery only; mark it `pending-story`.
- *What does the owner decide?* Money, accounts, anything public, the story, phones and testers. Everything else is yours, with its reason in `DECISIONS.md`. Your first entry there: that you have taken over, and from which heads.
