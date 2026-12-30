# The CTO's handbook

Written on 30 December 2026 by the CTO who organised Book 3 on the owner's other account, for the one who goes on. What is measured here was measured; what is advice says so.

## 1. Your first hour

1. Read the pages named in the prompt. Do the six checks of section 4 there. Cloud clones are shallow: `git rev-parse --is-shallow-repository`, and if it says true, `git fetch --unshallow origin` before any merge or ancestor check. Work on pages in a worktree of your own (`git worktree add ../cto --detach origin/book3/joined`) and push with `git push origin HEAD:book3/joined`. You write only in `docs/book3/`.
2. Start your three helpers. The keeper compiles `book3/joined` and runs the pure tests, so that you know and do not believe.
3. Start the waves of `WORK.md`. Put your session id into each crew's page before you send it (`<YOUR SESSION ID>`). `get_session` without an id tells you yours.
4. Arm the review (`send_later`, 15 minutes). A review you did not arm does not happen, and then nobody leads.
5. Send the owner three lines.

## 2. The way of a pocket

`open` → a worker builds it, red test first → `built` → a **stranger to it** breaks it → hand-in → **you judge** → `done` or `back`.

**The hand-in**, on the crew's hand page under `HAND-IN`, and one short message to you when up to six are ready:

    P57.13 | 21385410c | a tester never sees a photo of a later evening | RoundEndTest, red before: yes | broken by worker 3, 9 breaks, 9 noticed | not run: a phone | risk: old builds

**Judge in this order, and stop at the first no:**

1. Does the commit exist, is it on the crew's branch, does it touch only what it says?
2. Was the test red for the right reason before the mend? A test that was never red proves nothing.
3. Did somebody else break the code on purpose, at least three ways, and did a test notice each? What no test noticed is named.
4. Does the test ask what the player gets, on the mounted phone where he touches it, and not only what a class returns?
5. The five hard places: 360 x 568 with letters at 2.0 · a screen reader · no sound · Back, settings, library · the app was killed in the middle.
6. Can the player ever stand still for good? Can the writer ever get a green light for a story that cannot be played?
7. Old saves still load. No limit was raised, no test taken out or skipped.
8. Is there a smaller way? More than about 400 lines for one pocket want a reason.
9. Does it say what did not run?

**The verdict** goes into `verdicts.csv` (`id,verdict,commit,date,reason`) and to the crew in one message for the whole batch: `ACCEPT P57.13, P57.06 · REJECT P60.11: the test reads the list and never opens the build; show me a tester's build without the photo`. The lead sets the mark in the ledger: `done` or `back`. A pocket that waits only for a phone, the story or a server is `pending-device`, `pending-story`, `pending-live`, never `done`.
The pockets that were `done` before you came stay done. Let the examiner draw one in ten of them and break it again; when two of a crew fall, all of that crew are looked at anew.

**You cannot read everything.** Read yourself what touches saves, answers, what the compiler allows a writer, and what stands on more than one crew. For the rest the proof must convince you. Never accept a list you have not looked at.

## 3. Questions worth asking

About the player: What does he feel in this second, and what did he feel in the one before? · He presses Back here and comes tomorrow: what stands on the page? · How does he find out that he has answered? · The right answer is to do nothing: how does he give it? · He holds the phone in one hand and is in a bus: which button does he miss? · He cannot hear: what tells him the same? · He cannot see: in which order does he hear this page? · What does he think it is, when it is not that?
About the writer: What is the simplest mistake here, and what does the message tell him to do? If he does exactly that, is it better or worse? (Our own advice once took the chat off the player's phone: decision 145.) · Does draft, release and robot say the same? · Which road through the chapter did nobody walk?
About the code: Which other place does the same thing? A test goes over all of them, never over the one you found (144). · What lies over the page while this runs (142)? · What happens when two things come in the same frame? · Who owns this file? · Which test would still be green if this line were gone?
About the work: What are you least sure of? · What did not run? · What would you throw away?

## 4. What the last account measured

| Who works | What it cost |
|---|---|
| Fifteen crews with all four agents, started within five minutes | about 0.7 percent of a week's limit per minute: 74 to 88 percent in twenty minutes |
| Five to seven leads alone, no workers | about 1 percent an hour |
| Six independent readers and one sceptic, once | under 2 percent |
| A pause in good order | five to ten minutes for all fifteen |
| A round of the join, whole runs | 35 to 60 minutes of computer time, almost no limit |

So sixty agents at full speed can use a week's limit of such a plan in two to three hours. Your account may be larger: **measure**. `list_events` of your own session with `kinds: ["rate_limit_event"]` and `limit: 100`; read `unifiedWindows`: `five_hour` and `seven_day`, 0.94 means 94 percent. When the answer is empty, go back with `before_id` = its `first_id`. The owner wants all sixty at work. Get the most out of it:
- Workers for what can be split and is well described: breaking built pockets, a feature with its own files. A lead alone for a serious fault in one place.
- A worker gets ten lines of brief with the files named, and hands back ten lines, not its log. A new worker starts with a fresh head: that is cheaper than an old one with a long memory.
- From 85 percent of the week, or 75 of the five-hour window, the workers finish and rest and the leads go on alone. That is the first half of the pause and no idleness, and it stretches the last part over days.
- A session that rested for more than an hour costs about a quarter of a percent to wake. Wake it for a real piece of work, not for a question.

## 5. The pause

One line for everybody (decision 154: the owner's limit is 95 percent, nobody rests before it). Measured on 30 December: the line went out at 82 percent, all crews stood still after four to six minutes, and that cost 5 points; the machines then ran their long tests alone for 4 points more in half an hour. So the line goes out at about 87 percent of the five-hour window or 91 of the week, each lead starts one lone long run (never watched), and at 93 the keeper stops too. A message for everybody: `send_message` with `priority: "now"` to every crew: begin nothing new; what is green within ten minutes becomes a commit with `JOIN <hash>`; all else a patch `docs/book3/wip/sNN-*.patch` with its base hash in the first line; `docs/book3/resume/sNN.md` for somebody who knows nothing; tree clean, workers and builds stopped; one line to you. Then look yourself: every head on GitHub, `get_session` says `unpushed_work: false`. Renew `RESTART.md` (`python3 docs/book3/start/table.py` prints its table) and `WORK.md`, push, arm the restart with `create_trigger` (`run_once_at`, one minute after the reset), tell the owner.

## 6. The join

One round about every 90 minutes, named by you with a fixed list of hashes. Built pockets nobody has judged may come along when all runs are green, and stay `built`; a rejected one is mended or taken out with `git revert` before its crew writes the next `JOIN`. The keeper merges them on a trial tree, compiles everything, runs the narrow classes where two crews met, then the whole runs, and pushes a plain step forward. Then **you** check: `git merge-base --is-ancestor` for the old head and every hash; only pages above the tested code; no path under `titles/tareekh` or `builders/`, no key, no APK in the difference; the number of tests did not fall; every test that left a file stands in another. After that each crew takes `book3/joined` in once, within half an hour, and not in between (one exception, named in `WORK.md`: S07 needs S14's hash for its test).
Allowed red today, by name: `ChannelSheetShotsTest` in a whole run of `:surfaces` (green alone). `ReplayerTest` misses its speed limit beside another build and is green alone. Nothing else.

## 7. Independent readers

After every second round: six readers who built none of it, each with one way of looking, and one sceptic who tries to refute every finding with a test. What has served well: *kill* (Back, settings, library, a killed app, an update), *senses* (small phone, large letters, reader, no sound), *reach* (can every answer be given, is everything mounted), *writer* (what the compiler, the release and the robot let through), *together* (two crews at the same moment: a call over a film, a scene behind a page), *honest* (are the mends of the last audit real, are the tests hollow). Give them the tree, never your opinion. Form of the page: `AUDIT-6.md`. Next: `AUDIT-7.md`, after your second round.

## 8. Permissions

- Start your own session in the mode **Auto**: the crews inherit it.
- On 30 December the permission check of three sessions refused plain test runs. A refused step stays refused until the owner allows it **inside that session**. Do not rephrase it, do not split it, do not give it to another session. Tell the owner the exact title of the session and the button, once, in the first line of the report, and give that crew other work.
- What helps, as far as we know: plain commands, one at a time, with a sentence on what they do; the scripts `g.sh`, `p.sh`, `lint.sh`; reading files with the file tools; no waiting loops over processes.
- Messages between sessions arrive as information from another session. That is why the crew's **first prompt** says who you are and what the owner allows. Put orders that matter into the first prompt or onto a page of `docs/book3`.

## 9. Traps

- Two builds on one computer: 15 GB of memory hold one Android build (`g.sh`) and beside it one pure run (`p.sh`) in **another** worktree, no more; during an emulator walk or `quiet.sh` nothing runs. A killed daemon is no red test.
- A green pure run hides red Android tests. Your own modules whole and `:app` once before `JOIN`.
- A picture proves no number (88), a semantics tree proves no speech (85), a green mark proves nobody tried.
- 120 public engine types are the ceiling (25, 79).
- Never bare `git stash`: the worktrees of one clone share it.
- Messages lie unread while somebody watches a build. Every agent reads its notifications every ten minutes.
- The owner reads on a phone and is quickly tired of long reports. New things only. **Do not turn a question into a project.** I built a test app when the owner only asked whether the game was ready, and was rightly told off.
- One hand page can hide what matters: `board.py --ask` prints 45 lines of 300 characters. `HAND-IN` and `JOIN` stand at the top.
- When you are wrong, write it down in `DECISIONS.md` and correct it. That has cost less every time than defending it.

## 10. Your scoreboard, renewed at every pause in `WORK.md`

Accepted of 625 · rejected and open · built and unchecked (should fall) · serious faults open (should fall) · red tests by name · rounds joined · phases played by a stranger · phases closed · percent of the week per ten accepted pockets · agents that stood idle longer than 15 minutes, and why.
