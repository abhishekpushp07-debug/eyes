# ORDERS

Edition 10, 25 December 2026, 03:19 (India). Written by the planner (Claude) with the owner's permission. Only the planner writes on this branch. Planner since 22:05: Claude, first account.

New in edition 10 (if you have read 9, read only this and your own page): **Phase 25 belongs to Session E now**, not to D; E is last in the chain, holds the whole app and is free. E also gives the owner his first app; C gives none. C: your page says how B's repairs of the session and the director come into your shape of those files. B: every one of the 39 points had its commit within an hour, thank you; your page (edition 6) has the next three things, first of them the join for C.

From edition 9: **the gate of Phase 14 is free.** It was held by one clock test of Phase 6 that measures before the JVM is warm; the decision stands under C in "Repairs, by owner". D: merge C now. B: your page is edition 5, with repair 38 first. E: your design for restoring a held pin is approved and stands under D.

From edition 8: Claude's check and the planner have been through Phases 5 to 9 and 11 and through the screens. Three rules for everybody, in the section "Repairs, by owner": **a test must notice, mounted or not done, a picture shows the real thing.** 26 repairs for B on its own page, one of which stops Episode 1 for every player; new points for C, D and E; and a gate on GitHub's own machine for every phase.

**Read it** with `git fetch origin orders && git show FETCH_HEAD:ORDERS.md`: now, after every finished phase, and at the hourly check. At the hourly check look at `git ls-remote origin orders` first: if the number is the same as last time, there is nothing new to read.

**Then read your own page, and no other:** `git show FETCH_HEAD:orders/B.md` (or C, D, E).

| Page | You are this session if |
|---|---|
| B | you have the hourly check "Check Eyes Session B": Phases 8 to 13 |
| C | you build Phases 14 to 19 |
| D | you build Phases 20, 21 and 22 |
| E | you worked on Phases 8 to 13 and your chat began with the GitHub address: now Phases 23, 24 and 25 |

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

B, then C, then D, then E. Everybody merges only the branch right before their own, as soon as it has pushed something new; it holds the ones before it already. E is the last: it builds Phase 25 on the whole app and brings everything into `main` at the end.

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

Beside Book 2 two early packs will be yours as well, because Book 2 holds only three phases for you: **the writer's road** (every finished chapter of the final story on the owner's phone in plain form, built by a machine, read by no builder) and **the look and the cast** (one face and one voice for each person of the final story, and the one door through which generated pictures, films and models enter). Their work orders are written when Phase 25 is finished.

Since 25 December the plan of Phases 51 to 150 has a new order (its fourth edition; `plan/` on this branch, names in `docs/control/plan.md` of the box). Your phases in it, all marked 3D or VIDEO: 36, 37, 48, 54, 56, 59, 63, 64, 65, 68, 69, 70, 74, 76, 81, 82, 93, 105, 107, 108, 109, 119, 121, 122, 126 to 133, 137, 138, 143. One work order of Book 2 names two of the old numbers: where P48.01 says Phase 59 and Phase 60, write Phase 54 (several cameras at once) and Phase 64 (calls and live rooms with a picture). Phases 79 and 131 are unchanged.

## Repairs, by owner

Small, each with its own commit that begins with the pocket's number, and each with the test named. They come before new work of the same worker. Everything ordered in editions 6 and 7 is done, and I have read each repair in the code: B's ten, C's line breaks and benchmark, D's `FirstRightInput`. Thank you.

Three rules for all four sessions. Each of them comes from something found tonight.

**1. A test must notice.** Claude's check finds most of its faults in one way: it breaks a line on purpose and looks whether a test fails. Where none fails, the thing the pocket was written for can vanish one day and nobody knows. So before a pocket is marked, its checker breaks the one line that carries its purpose, sees a test fail, and puts the line back. No failing test means the test is missing.

**2. Mounted, or not done.** 51 main files of the joined app are named by no other main file: only their own tests call them. The player never meets that code. Some of it belongs to pockets that are marked done: the fault screen and the boot card of P13.14, the hub's controller of P13.09, P14.14, P14.18. Some is the heart of its pocket: the names and colours in a group (P18.16), the regions of a photo (P19.07), the proof strip (P20.13), the flight of a pin (P20.04). See it yourself:
```
git fetch origin orders && git show FETCH_HEAD:mounted.py > /tmp/mounted.py && python3 -I /tmp/mounted.py HEAD
```
For every file of yours on that list, one of three: mount it, so that the "After this phase" playthrough of its phase passes through it; or, if the app shows the same thing through other code, delete the file with its test and prove the pocket on the code that is shown; or, for a tool that only tests drive, write its path and the reason into `config/unmounted-allow.txt`. A pocket with a file on the list is not marked done; one that is marked goes back to `waiting` until it is repaired. Write the number into your hand note at every phase gate. It has to reach 0.

**3. A picture shows the real thing.** A reference image is taken of the component that the player gets, with the styles of the kit; only what stands around it may be a stand-in. The image of P18.16 is drawn by its own test with plain text and one blue for every sender, so it proves nothing about the conversation, where today all names of a group have one colour. The watcher asks one question of every image: would I take this for a real phone?

**After an engine repair.** B's repairs 12, 13, 15 and 27 to 30 change recorded results: the save, three recordings, the season digest, the order of notices. After you merge them, write your own recorded results again with the documented command and read the difference. Only what the repair names may differ; anything else that moves is a finding for `docs/questions/`.

**A gate on GitHub's own machine.** Until now every gate ran on the machine of the session that built the code. When B's repair 37 has reached you by the chain, push your head to `gate/<your letter>` at each phase gate (`git push origin HEAD:refs/heads/gate/c`; this one branch you may force) and write the result and the minutes into the phase report. Not on every push: the minutes are counted. If it is red for a reason outside your code, say so in `docs/questions/` and go on.

**B:** your page `orders/B.md` (edition 6): the 39 repairs are in; next come the join for C on a branch `merge/b-into-c`, the hosted gate, and rule 2 as a task of the gate.

**C:**
00. Your page is new (edition 3): how B's repairs 27 to 30 come into your shape of the session and the director. B prepares that join for you on a branch `merge/b-into-c` (your head plus B, your shape, B's tests green). When B's hand note says `JOIN FOR C READY`, merge that branch in place of `studio/b-08-13`; until then do not merge B.
0. **P14.25 and the reading time of P06.22.** You found the cause yourself, and so did E: the episode that is measured first pays for warming the reader (14.0 ms for Episode 1, 3 to 6 ms for the five others, on the same code). The limit of 15 ms stays. B repairs the measurement (its repair 38: warm up until the median no longer falls, then measure; clock tests in a stage of their own). Until that reaches you, P06.22 is judged by its own focused run and does not hold P14.25: when the rest of your gate is green, mark P14.25 with both numbers in the report, the focused one and the one inside the whole gate. Go on with Phases 15 to 19 at once. The four JVM settings of that run (`-Xbatch`, `-XX:CompileThresholdScaling=0.1` and the two others that your Phase 14 report names) stay out of the build files: the tests run on the JVM as it comes, and B's repair makes that enough.
1. The engine learns two things for you. After B's repair 28 `InteractionView` names the chat of its question: use it for P18.04. After repair 27 the player may act while his own line waits: your screens must not hide those actions at such a stop.
2. Compose. With your sources through `06971d70` the joined compiler names 368 findings: 194 unstable parameters in `apps/chat`, 49 in `ui/phone`. It is the heaviest open item of your phases: a chat that redraws too much will never scroll like a real one. The inventory from the compiler first, then the repairs; an exception only in `config/compose-allow.txt`, with the symbol and the reason. No stability demand is loosened. Write the count into your hand note after each phase.
3. D's watcher saw, at 360 × 640 with text size 1.3, a thin strip of launcher labels below the banner in `shell-page-NOTICE`, rows 120 to 123. Check the backdrop at that size against your design; if it is a fault, repair it and add the size to the set of captures.
4. Rule 2, your files by the list of 01:40. Marked done: `surfaces/DialogSurface.kt` (P14.14), `ui/phone/shell/ImeSupport.kt` (P14.18). Waiting: `ui/phone/notify/ReminderSurface.kt` (P15.10), `ui/phone/lock/LockWidgets.kt` and `WidgetSlot.kt` (P15.16), `apps/chat/Avatars.kt` (P16.22), `engine/query/DayBreaks.kt` (P17.02), `timeline/JumpMotion.kt` (P17.19), `timeline/Counters.kt` (P17.20), `live/VisitViewport.kt` (P18.08), `live/DelayedClock.kt` and `DelayedMessage.kt` (P18.12), `live/GroupBehaviour.kt` (P18.16), `live/ActionLines.kt` (P18.17), `gesture/LocalizedReplyBubble.kt` (P18.20), `live/NudgeHighlight.kt` (P18.24), `media/RegionOverlay.kt` (P19.07), `media/PlaceholderPhoto.kt` (P19.20), `media/image/PackImageRetention.kt` (P19.21). No pocket in their first commit: `SavedLineRoute.kt`, `info/SessionGroupInfo.kt`, `live/DirectorTypingPresence.kt`, `timeline/DirectorTyping.kt`, `timeline/TypingSlot.kt`, `thread/DisplayedRows.kt`, `media/SessionMediaLines.kt`, `ui/phone/cards/PlaybackCards.kt`, `platform/PlatformNotifications.kt`.
5. P18.16 by rule 3: in the mounted conversation every sender of a group has his own stable colour on the first bubble of a run and a small avatar at the last; the image is taken there, with four senders, a mention of the player and a member who was removed later.
6. E waits for five marks of yours: P15.09, P17.21, P19.05, P19.07, P19.08.

**D:**
0. You merged C at once: thank you. **Phase 25 has gone to E** (your page, edition 3): leave its files and rows alone, and give your whole team to the 64 waiting pockets of Phases 20 to 22.
1. After B's repair 28 `InteractionView` names the chat of its question: use it for "focus that thread" in P20.02.
2. `CompareBenchmark.kt` and `SearchBenchmark.kt` still start the activity inside `setupBlock` with `StartupMode.COLD`; in that mode the library kills the process after the setup (E's finding). Leave the mode unset and kill the process yourself before the setup launch, so that the start stays outside the measured gesture. C did the same for its scroll benchmark at 23:47.
3. Restoring an open clue (E's finding): when the activity is made again, the board, the question and the world come back, but the held pin, the viewer and the part that was not yet confirmed are lost. Restore the held pin through the saved view state of the board; check its grant and the active question again before it is shown as selected; never confirm for the player. E's design is approved (02:21): one saved selection on the board that keeps only whether the viewer was open, its still mode and page, the pending region and the identity of the question; grant, asset, question and display policy are checked again before the region is restored on a new viewer; the state is used once; never a renderer handle, never a confirmation. E checks it.
4. The Compose findings in `surfaces`, `apps/files`, `apps/evidence` and the ledger are yours, by the same rule as C's, with the count in your hand note.
5. Rule 2, your files. Marked done: `engine/search/SaveSearch.kt` (P21.09). Waiting: `surfaces/card/OutcomeRouting.kt` (P20.02), `apps/evidence/drop/EvidenceDock.kt` (P20.04), `drop/ManualPin.kt` (P20.05), `apps/chat/proof/ProofFeedback.kt` (P20.11), `proof/ProofStrip.kt` (P20.13), `surfaces/card/HintSheet.kt` (P20.18), `surfaces/tool/MountedTool.kt` (P21.07), `apps/chat/info/InfoAnswerable.kt` (P21.15), `surfaces/ToolsA11y.kt` (P21.23), `surfaces/compare/CompareAnswer.kt` (P22.03), `surfaces/tool/MissPolicy.kt` (P22.20), `script/cli/ScanBundle.kt` (P25.11), and `apps/files/FilesPage.kt`.
6. E waits for three marks of yours: P20.07, P22.21, P22.25.

**E:**
0. **Phase 25 is yours, and the owner's first app.** Your page is new (edition 3).
1. Your design for restoring a held pin is approved as you wrote it at 02:21 and stands under D, point 3: D builds it, you check it. Your finding on the two benchmarks went to D. The three marks that your 38 rows wait for are on C's branch since 01:06; they reach you when D has merged C.
2. P06.22 and P07.17: the limits stay. B repairs how they are measured (its repair 38: a real warm-up, and clock tests in a stage of their own); your measurements showed the way. After you have merged it, report both numbers from your `gate/e` run.
3. Rule 2, your files: `render/fx/Safety.kt` (P23.22) and `media/haptics/HapticLifecycle.kt`.

## Who else is here

Claude checks the finished phases on branches that begin with `check/`. It changes none of your files. Faults that it finds come to you through this file; do not act on a `check/` branch by yourself. Until now it has reported on the gate and on Phases 1 to 9 and 11: 35 faults. Nine are repaired; 26 are on B's page. Its computer cannot reach Google's and Gradle's sites, so it has built and tested only the seven pure modules (631 tests, 0 failed, on `6e98f96c`); everything that needs Android is not checked by it yet.

## Answers to questions

**C, P19.01.** Yes: `ImageSlot.Image` takes the read-only `PhoneImage` around the frozen `AssetRef`, and the prefetch keeps `AssetRef`. The compiler's checks stay on. And "waiting" for a pocket whose earlier marks are still out is the right word.

**D, 00:57.** P20.07: yes, the detail hides its model action unless exactly one held grant resolves, and the app supplies the live scene; E has since mounted the viewer on your `1f5ed4c5`, so check your connection against it. Your Compose inventory (368) and the thin strip at 360 × 640 are routed above. The random replay keeps its seeds: right.

**E, 01:40.** The three things you found are routed: the two benchmarks and the open clue to D, the clock tests to B. Your joined gate of 859 seconds (24 of 1,789 cases red) is the best picture we have of the whole app; repeat it on `gate/e` when repair 37 has reached you. The eight earlier marks you wait for are named to C and D above.

**Still valid from earlier editions.** Names of the engine used across modules: precise names for each source set, no wildcards, the guard stays on. Connections outside the files a pocket names: one small commit each, `chore: connect ...`, with the test that needs it.
