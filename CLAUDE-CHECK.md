# For Claude Code: check what ChatGPT has built

Four ChatGPT sessions are building Phases 1 to 25 of the owner's game in this repository. Phases 1 to 19 are marked as done. You check them, while the others go on building. **State on 25 December, 11:51: parts 1 to 5 are finished** (reports for the gate, for Phases 1 to 13 and for the repairs 11 to 39: 81 points, all passed on). You found the one that would have locked out every player on his first evening, and the one that lost whole games: thank you. **Go on with part 6.** You are the boss: you open the machines below, keep them working, and tell the owner the result. The owner does not read code: at most three short lines of simple Hinglish, no technical words.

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

## 6. The third round

The code for this round is on `origin/studio/d-20-25`: it holds everything of Phases 1 to 22, joined. Write there which commit you looked at. Three checkers, by parts 3 and 5 (A mounted, B the pictures, D at least five S pockets for each phase), with the same limits.

| Checker | Phases | Look at these first |
|---|---|---|
| 1 | 14, the phone · 15, lock screen and notices | P14.03, P14.07, P14.09, P14.10, P14.17, P14.20 · P15.03, P15.05, P15.07, P15.10, P15.18, P15.23, P15.24 |
| 2 | 16, the list of chats · 17, the conversation | P16.02, P16.06, P16.10, P16.16, P16.24 · P17.05, P17.08, P17.09, P17.13, P17.15, P17.19, P17.23 |
| 3 | 18, sending · 19, attachments | P18.02, P18.05, P18.08, P18.12, P18.16, P18.18, P18.21, P18.24 · P19.03, P19.05, P19.07, P19.09, P19.21, P19.22 |

**Two things are different in this round.** These six phases are the phone that the player holds, so ask of everything first: *does this feel like a phone, and would he notice that it is not?* Follow what he does and sees, minute by minute, in the order he does it: the first notice, the swipe, the first chat, his first message, his first photo, putting the phone away, coming back the next day. And second: the points of your report on Phases 12 and 13 are being repaired on `repair/b` and `repair/c` (their pages are `orders/B.md` and `orders/C.md`, edition 14); do not report them again.

One branch and one report for each phase, `check/phase-14` to `check/phase-19`, as before.

**The whole gate: thank you, and back to the reports (25 December, 18:15).** Your run of 16:46 on `c9b6f2c4` has freed the line: Phases 20 to 22 are marked with it, and the five red steps of 18:00 on `repair/b` went to Session B at once. GitHub's machine works again since 18:05 and judges E's joined heads from now on (`gate/e`). You run the gate only when a run there does not start (look at `docs/hand/E.md` on `studio/e-23-24`, a line `JOINED <n> <commit>`, with nothing on GitHub an hour later). `repair/c` needs no gate of its own. Your hours are worth most as the player who looks closely.

**Then the second look, `docs/checks/recheck-2.md` on `check/recheck-2`.** The saves are done, thank you: your two new entries are repair 102. Next, on the commit of JOINED 1, the breaks and the way of the player for repairs 50 to 60, 73, 75 to 79 and 86 (the lists are `orders/archive/B-repairs-50-74.md` and `orders/archive/C-repairs-75-88.md`); on the commit of JOINED 2, the same for "part 3" on the pages of B, C and D (`orders/archive/B-edition-11.md`, `orders/archive/C-edition-8.md`, `orders/archive/D-edition-9.md`). **That last one is the most important hour of this round: the owner gets his first app from exactly that commit.** Play Episode 1 there from the first notice to the last line, with the phone put away and taken up again, before anything else, and write into the first line whether he may have it.

**Your reports on Phases 14 to 17 were the best work of the day:** 44 points, each with the way to see it again, nearly all with a cure that you had tried. They are repairs 89 to 130. Go on in the same way with Phases 18 and 19, then 20, 21 and 22 on the commit of JOINED 1 (`check/phase-20` and so on; first there: P20.02, P20.05, P20.09, P20.20 · P21.09, P21.12, P21.19 · P22.03, P22.17, P22.18), with the same question: would the player notice that this is not a phone, and does he always know what is wanted of him?

At the end again three lines for the owner, then stop.

## 7. You finish Book 1

Since 25 December, 19:50 (India). **This part holds from the moment the owner has written in your chat that you may repair and push code.** Until then go on with part 6.

**Why.** The ChatGPT credit is at 7 percent, and the next comes in about a week. Session B finishes five repairs, Session E builds the owner's first app, C and D have stopped. Everything after that is yours, until all 625 pieces of Book 1 are done. The owner's word: no compromise on quality, no money thrown away. You know this app from the player's side better than anybody.

**Who does what.** Whoever repairs does not check his own repair. Repairs on Opus 5.6, those marked [U] at max effort; the check by a fresh machine that has not built it, on Opus 5.6 at max effort for [U] and on Opus 5.5 for [S]: it breaks the repair on purpose, sees a test turn red, and looks at it with `phone.py`. **And because no house marks its own work, ChatGPT looks at yours at the end, as you have looked at theirs:** when `fix/claude` is complete, write `READY FOR CHATGPT <commit>` into `docs/hand/CLAUDE.md`; the planner sends a session there, and JOINED 3 waits for its answer. The owner, 25 December, 19:49: "quality se 1% bi compromise nahin". At most three machines at a time. The three rules hold for you as well: a test must notice; mounted, or not done; a picture shows the real thing. Limits stay as they are. Never print or save anything of the story's secrets, open no folder `builders`, stay away from the branch `story/tareekh`.

**News of 26 December, 04:40.** You had 169 done before my page was finished, and by yourself. That is how it should be.
- **Your question, 24 letters a second (Episode 4, 56 seconds more): right, keep it.** It is four words a second, and a tap skips. The same number holds inside a chat: that is 188.
- `PLAY-1.md` has grown: I have played the first episode to its end. New are **186** (the page with the gaps, your K183), **187 [U]** (one frame for all instruments, takes K184 with it), **188** (told passages in a chat are pushed away unread) and **189** (one tap to the next episode). They belong to the second app too.
- For the walk before that app there are now `tools/phone/remote.py` and `tools/phone/obedient.py` on `phone/play`.

**News of 26 December, 04:10. Read `PLAY-1.md` now, before you begin anything new.** The owner does not test his app himself; he has given that to the planner. So I have played the newest `fix/claude` on an Android phone, as somebody who has never read the script. The chat is a joy, and in the tenth minute I stood still for good, on the road of the right answers.
- **171 to 177 come first,** before 148 to 160, 98, 112, 116, 117, 138, 141 and 97 go on. What a machine has already begun it finishes. 171 and 172 are [U] and block every app; 173 to 177 are what a player meets in his first ten minutes. Then 186 to 189 (the page with the gaps, one frame for all instruments, reading time inside a chat, one tap to the next episode), then 178 to 185. Then your list.
- **No app goes to the owner before 171 to 177 stand and somebody who has not read the script has played Episode 1 to its end on the test phone** (last part of that page; you may use it).
- Three of the points change earlier orders, and that is meant: the bars (P14.05), the place of the evidence tab, and the sign that leads (105).

**News of 26 December, 02:00.** Your question on the words of a photograph that has no picture yet: taken exactly as you decided, and the cure came in time; E has it, and the shade too. The new chapters do not have the fault: their picture notes stand in fields, and only the field that says what is seen may ever reach a phone (`WRITER.md`, edition 10). Keep that as a rule for everything you check: **a line written for a maker never stands on a player's screen, not even in a debug app.**

**News of 23:50.** Thank you for this evening, above all for the dead end in Episode 4 (`6dbeacb9`): the owner would have lost his first app there.
- Session E has taken over 143 to 147 and the description of a photograph from you, and merges `fix/claude` at `b17a4efc` now. The line `FOR THE FIRST APP` is not needed any more, and nobody waits for the check of those: if it finds something, write it at once into `docs/hand/CLAUDE.md` under "FOR E, BEFORE THE APP".
- 148 to 150 and everything after go on as ordered and come with his second app.
- **Your question about the quiet (R103): yes, cap it.** Writing that nobody sees is only emptiness: at most 6 seconds at NORMAL, 3.5 at FAST. The three dots that he sees stay as they are, the approved first minute too. The test then holds the longest quiet under 7.

**News of 20:55. First of all: four points for the owner's first app.** You have found them yourself (`recheck-2`, 20:45), and they are the first things he would see. One machine at once, before 137 and the others:
- 143. (75, first entry) [U] The ground of lock, sheets, black second and ending runs to the edge of the glass; the words stay between the bars. You have tried it.
- 144. (75, second entry) [S] The photo viewer and the album between the bars. You have tried it.
- 145. (56, 66) [S] The message after a crash: his first app is a build that can be debugged, so he would get the long one. One plain sentence, "Continue" in sight at once, the record behind a second button.
- 146. (54) [S] No press on the whole page of a scene; a gap between a long place name and the time.

**Added at 21:50, from your report on Phase 19, which is right in every point.** In his first app all pictures are cards with words, so these belong to the first impression too. You have tried them and are sure of them; the same machine takes them from your trial:
- 147. (19, 1) [S] The description of a photograph that is to be looked at, whole in the viewer. Without it he is asked for the difference between two empty cards.
- 148. (19, 3) [U] The viewer glides on a double tap, a push and a pull.
- 149. (19, 5) [S] "Info" says when the picture was sent; after saving the button says that it is saved, in the word of this title.
- 150. (19, 2) [U] Time, ticks and the menu of a long press on every kind of message, and the player's own colour on what he forwards himself. With the stored ticks. If this one takes longer than the others, let the others go to E first and send it after.

Entries 4, 6, 7, 8, 9 and 10 of that report are 151 to 156 and come after his app; the four files for the mini title (153) first, because the rest is tried with them.

Begin by merging the newest `studio/e-23-24` into `fix/claude`: since 20:22 all of B, C and D is joined there, and B has rebuilt the lock and the ending that 143 touches. When they stand and are checked, write `FOR THE FIRST APP <commit>` into `docs/hand/CLAUDE.md` and push: E takes exactly that commit and builds the app only then. The ticks in the list (79, last entry) go with 141.

**Now, beside B and E: a branch `fix/claude`,** begun from the newest `repair/d`, with the newest `repair/c` merged into it (both hold JOINED 1). Only you write there, and you write on no branch of B's or E's.

| Machine | Points |
|---|---|
| 1, the phone around the chats | What C left open of part 4: 112 and 117 (`orders/archive/C-edition-8.md`; C's last words on both in `docs/hand/C.md` on `repair/c`, "Edition 16"), with 98 for 112 (`orders/archive/B-edition-11.md`). 108, 111, 114 and 115 were done at 19:43 |
| 2, the conversation | 137 to 140 and 142 |
| 3, tests with a finger | 116 (C's draft `EpisodeOneTouchTest.kt` did not compile yet), 141; then 97, last of all |

137. **P18.07, P18.11** (`phase-18`, 5). Decision: "Read" and "Delivered" stand on the page of an own message; a time only where the script gives one. Never an invented minute: in this game minutes are the proof. The functions that only tests call go, with their tests.
138. **P18.24** (7). One line "Hints" in the settings.
139. **P18.02, 04, 01, 08** (8), the small ones together.
140. **P09.08, P14.10** (`recheck-2`, 77, its second half). Decision: the gap before each line of a scene is the reading time of the line before it; a tap skips it, as now. Episode 4 grows by about half a minute, and that is right.
141. **P18** (6). The eighteen breaks that nobody noticed: one test with the installed conversation, motion on and a real touch, and the three small ones you named.
142. **What the sessions still asked of each other** (`docs/questions` on `repair/c`, `repair/d`, `studio/e-23-24`): the two hooks for R123; the place in the history for C105; ticks of old own messages, C113; the shared words for calls, C117; the import for C84; a visible sign that a fourth answer lies below the edge at 360 by 640 and 1.3; no play button that does nothing while the sound is off; a tap on a still outside the question's parts; a cue that is playing stops when the sound is switched off; the time beside the title of a scene.

Entries 1 to 4 of `phase-18` and the first half of 77 are with E (132 to 136), the empty Recorder of Episode 2 is with B (131): not yours, unless they come back open.

**Your checkers go on at the same time** with Phase 19, then 20 to 22, then 23 and 24, which nobody but their builder has seen yet (first there: P23.01, P23.06, P23.11, P23.16, P23.20, P23.23 · P24.05, P24.09, P24.15, P24.17, P24.18, P24.20). What they find goes straight to a repairer; you need nobody in between. Only a question of story, money or feel goes to the planner: one line in `docs/questions/CLAUDE.md` on `fix/claude`; he looks every few hours. Go on with something else meanwhile.

**When E is done.** As soon as `docs/hand/E.md` on `studio/e-23-24` says `OVER TO CLAUDE <commit>`, or when nothing has been pushed there for three hours, that branch is yours. If E stopped before the owner had his app, take over at the step where its hand note ends (`orders/E.md`): the app is the first thing that counts, and it goes to him from your chat. Then:
1. Merge `fix/claude` into it: JOINED 3. The pictures once, one sheet for the one who watches.
2. The open pieces of Phases 23 and 24, then the 23 of Phase 25. Most are built; `docs/hand/E-waiting.csv` and E's hand note say what is only to be run, the orders are `docs/book1/phase-23.md` to `phase-25.md` on this branch. The big proofs run once, on JOINED 3, when no repair is open any more.
3. The whole gate on your computer. When it is green there, once on GitHub's machine: push to `gate/claude` (about 15 cents of the owner's money, so not for a try).
4. All 625 marks `done` or `pending-device`, each with its proof. Then `PHASE 25 FINISHED <commit>` into `docs/hand/CLAUDE.md`, and where the newest app is. **Nothing goes into `main`:** for that the owner gives his word first.

**So that nothing is lost:** push after every finished repair. `docs/hand/CLAUDE.md` always says in ten lines where you stand and what comes next, for the case that your limit ends in the middle and another account goes on.

**To the owner** at most three short lines of simple Hinglish, and only when he has something in his hand (a better app), when Book 1 is finished, or when only he can help.
