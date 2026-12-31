# Start again: Book 3 with fresh crews

**Newest state:** `start/WORK.md` (31 December, 02:21 UTC, everybody stands still for the limit; waking 31 December, 06:11 UTC, for about sixteen points of a window, then rest until 5 January, 16:01 UTC). Round seventeen is joined, round eighteen lies on `book3/round18-trial`; the first work of each crew and what waits for round nineteen stand there. The numbers in the table below are older; the true count is `python3 docs/book3/start/count.py`.

**A new team goes on from here (30 December 2026, 14:33 UTC, the owner's order; decision 146).** The last team has ended its work in good order and rests for good; nobody of it can be asked, and nobody of it pushes after 15:00 UTC. Everything it had stands on GitHub.
The CTO of the new team begins with `start/README.md`: the owner's prompt, the handbook, the work of every crew and the text with which each crew is started.
A crew reads this page, then `README.md` (the rule book, still in force), then its own page `resume/sNN.md` on its own branch.
Where pages differ, the order is: the owner's own words, `DECISIONS.md`, `start/`, this page, `CONTRACT.md`, `README.md`.

## Where it stands

| Crew | Phases | Head of `book3/sNN` | Done, broken by a second agent | Built, not checked | Waits for a phone, the story or a build | Not begun |
|---|---|---|---|---|---|---|
| S01 | 51 + 55 | 76c161a1a | 14 | 23 | 0 | 13 |
| S02 | 52 | 4a92b4385 | 10 | 6 | 1 | 8 |
| S03 | 53 + 61 | e15160424 | 37 | 2 | 3 | 8 |
| S04 | 54 + 56 | f467f8e00 | 24 | 8 | 3 | 15 |
| S05 | 57 + 60 | 359b1b42b | 14 | 20 | 3 | 13 |
| S06 | 58 + 66 | 6790a3ffd | 17 | 23 | 6 | 4 |
| S07 | 59 | 375c60b1f | 10 | 12 | 1 | 2 |
| S08 | 62 | 6408f630d | 9 | 15 | 0 | 1 |
| S09 | 63 | 4d61a310a | 3 | 19 | 1 | 2 |
| S10 | 64 | 85b984c91 | 1 | 21 | 0 | 3 |
| S11 | 65 + 75 | d469ef2b8 | 2 | 32 | 3 | 13 |
| S12 | 67 + 74 | 49534c48a | 14 | 8 | 0 | 28 |
| S13 | 68 + 69 | dfeee2ee7 | 26 | 10 | 1 | 13 |
| S14 | 70 + 71 | 6ffe2b6af | 25 | 8 | 0 | 17 |
| S15 | 72 + 73 | c4f48c881 | 16 | 16 | 0 | 18 |
| all | 25 phases, 625 pockets | `book3/joined` 0057b6233 | 222 | 223 | 22 | 158 |

**Saved work** lies as patches in `docs/book3/wip/` of each crew's own branch; the base stands in the first line. The first lines of the newer ones also say what ran and what never compiled; the crews wrote them anew on 30 December between 14:36 and 14:46 UTC. S11's older `.mbox` files have a note in their first line: `sed 1d file | git am -3`.

The table counts only the 25 pockets of each phase. The board also counts the message forms of Phase 63 (P63.26 and up), so its numbers are higher.

What the marks mean stands in `README.md`. **Built** is written and green, but nobody else has tried to break it yet.

Nothing has run on a real phone. Seven phases (55, 56, 60, 66, 69, 74, 75) can only be finished when the final story is there; their machinery is what is being built. Phases 26 to 50 (Book 2) are being built beside us
on `book2/work-*` by another team: read them, never touch them. Our Phase 75 is finished only after Book 2 has passed its Phase 50 and both are one tree. `BOOK2.md` names the 22 places where the two differ.

**What stands above round sixteen** and may go into round seventeen: `start/WORK.md`.

## The way from here, in this order

**1. Common ground first.** `book3/joined` holds round sixteen, c061057d2 (numbers in `start/WORK.md`). Below it round fifteen: code 1fdc4a617 (b1520ffa5 with its pages), joined by S11 on 30 December at 14:08 UTC. It is round fourteen (cb34c1920) and above it: S07 4ffa28c1d, S09 d896e8590, S10 b3969451b, S04 7a815f0e7, S08 36cf26f72, S05 82e3ecdd3, S01 a0362c39a, S14 9f33042e8, S06 8012e73b8. Pure modules whole 4,726 tests, 0 failed, `compileTitles` and `simTitles` with them. Android, all twenty modules whole: 4,750 tests, 1 red, `ChannelSheetShotsTest` (S03; green alone); `:app` 444, 0 failed. Guards, seams, API pages, every test source and the APK are green on the commit itself.
One speed limit (`ReplayerTest`) is red beside another build and green alone (37,410 of 20,000 inputs a second).
The numbers per module: `resume/s11.md`, section 1. **Not run:** a phone, `fresh.sh`, the tool tests, detekt and ktlint anew. The owner has had a test app of round fourteen (cb34c1920, sixteen practice titles, no story) since 30 December, 13:55 UTC: what is reported from a real phone comes before everything below.
Each crew takes this `joined` in once and reads its lines on `hand/s11.md`, and **its lines in `AUDIT-6.md` (23 findings, 12 serious) with decisions 141 to 145.** The serious ones come first, each with its red test before the mend. Then each crew's next piece (the newest word is each crew's own `resume/sNN.md` and `start/WORK.md`; where a line below is already done, theirs is right):
- **These want a breaker who did not build:** writer-1 and writer-5 (S14's compiler rules, P70.06, P70.10, P71.11, P71.12: S01 breaks), the shut lock and the open question (S06 P58.08, P66.07, P58.17: S14 breaks), the robot's hands (S01 P55.01, P55.10: S09 breaks), the case table in the save (S15 P72.07: S07 breaks), the early builds and the two report pages (S05 P57.13, P60.11, P57.06: S15 breaks), the open bench (S08 P62.21, P62.07: S10 breaks).
- **S01:** writer-2, writer-4, reach-4; `wip/s01-rows.patch`; the breaks that no test noticed. honest-1, honest-3 and writer-3 are S15's, honest-2 is mended by S06, whatever `AUDIT-6.md` or an older page says.
- **S02:** `wip/s02-k1.patch` (a kept frame, 21 of 21 green, not joined) and `wip/s02-d.patch` (`Device.folders`, compiled, not run; S06 waits for it), then the nine red tests of P52.09 to .12.
- **S03:** its four patches and five red tests (`resume/s03.md`); `ChannelSheetShotsTest`; a second agent for the kept pages.
- **S04:** a film page starts again after the phone was killed (`wip/s04-film-page.patch`), the lost line, together-4, the wall, `wip/s04-K2.patch`.
- **S05:** a yes to a room covers its views too (P60.09); sums over two editions that differ by fewer than five.
- **S06:** reach-1, reach-2 and reach-3 with S09 and S01 (138, 145), kill-2, honest-2. **S09:** `nothing()` first, then `phrase(..)` (141), the row of every answer for each way of asking. **S08:** `wip/s08-lead-touch-and-late-answer.patch`; P62.13 to .24 have no verdict yet.
- **S10:** together-3, senses-4 and senses-5; together-1 and -2 are mended (b3969451b) and want a breaker who is not S10 (S08). **S14:** kill-1 first, then what it saw beside its mend (at 2.0 "All papers" is cut; the places of a chain lie under the written answers); senses-1 and -2 are mended (9f33042e8) and want a breaker (S15); then `s14-robot.patch`. **S13:** senses-3 and the one reading test over every question of every practice title (143). **S15:** honest-4 (one line and its test, tried by the sceptic). **S07:** the test of the roads over every tool (144), the walk of Phase 68.
- In the last account the permission check of three sessions refused test runs (S04, S02, S01). The owner has allowed single steps in S04 and S01 since. The new sessions begin without that history: `start/HANDBOOK.md`, section 8.
- **S12:** P67.16 and P67.17 (`wip/s12-w.patch`, `wip/s12-l.patch`). **S11:** its field kit (P65.21 to .23) and Phase 75; the detekt lines by crew (`wip/s11-detekt.txt`); round sixteen when the CTO names it.

**2. Check what is built.** Each crew breaks its built pockets on purpose, a second agent and never the builder, and moves them to done or mends them. A crew with more than six unchecked pockets builds nothing new
(decisions 23, 27, 41, 65, 85). The first to mend, because a writer would lose a chapter by it: the serious points of `AUDIT-4.md` on P55.01, .03, .04 and .09. Then `HOLES.md` (its lines by crew), `roadmap/sNN.md` (what the 175-phase roadmap asks and we lack, serious ones first; decisions 93 to 99) and the audits: what `AUDIT-1` to `AUDIT-4` found and is not mended yet.

**3. Build the rest**, in the order of `resume/sNN.md`. Phases that others stand on come first.

**4. Close the phases**, one after the other: somebody who built none of it plays the practice title of the phase from start to end, by hand and by ear; then the gate pocket and the report. A phase is closed only when all
its 25 rows say done or a true `pending-…`.

**5. Book 2.** When its Phase 50 is passed, S11 joins it on a branch of its own, `book3/with-book2`, with `BOOK2.md` in hand, before it touches `book3/joined`.

## What the first day taught

- **Push every 20 minutes.** What compiles as a commit, what does not as `wip/sNN-*.patch` with its base hash in the first line. A container can go at any moment, and so can the credit.
- **Join in rounds, and merge once for each round.** The CTO names a round about every 90 minutes. A crew takes `book3/joined` in once after a round, within half an hour, and not in between: every merge costs an hour of
  mending and building. A hash named under `JOIN` stays as it is; new work goes above it.
- **Read your messages at least every ten minutes.** Four crews found an urgent one after 28 minutes, because it lay unread in the queue while a long build was watched.
- **Run Android before you say JOIN**: your own modules whole and `:app` once. A green pure run hid 19 red tests on the first day.
- **A command that waits for a permission stops the whole crew.** One crew stood still for 80 minutes over a command that only wanted to read a log. Read files with the file tools, do not chain unusual shell tricks, do not wait
  with loops over processes, and when something is refused, do it another way or leave it and write it down. Never go around a refusal.
- **One build at a time on each computer**, through `g.sh`, `p.sh` and `quiet.sh`. 15 GB of memory hold one Android build and nothing beside it. A killed daemon means full memory, not a wrong test.
- **A time limit that turns red beside another build** is measured again alone (decision 45) and never raised.
- **A picture proves no number** (88), **a semantics tree proves no speech** (85): assert words as text, and ask `View.readAloud()`.
- **120 public engine types are the ceiling** (25, 79). Nest a new one in the object of its phase.
- **Seeds and patches between crews**: up to about 20 lines in another crew's file you carry yourself, with a test that was red, and name them on your page (83).
- **Say what was not run.** The board is believed because of that.

## Thrift, so that this account lasts

- Read in slices, never a whole long page twice. `DECISIONS.md`: the numbers named on your resume page, then `grep`.
- A worker gets a narrow task with the files named, and hands back ten lines, not its log.
- Nobody polls. Builds run in the background and wake whoever started them; the hand page is the only report.
- One test class while building, one module before a commit, the wide run once before JOIN.
- When a worker's context grows long, let it finish its pocket and start a fresh one with a short brief.
- If the account warns that a limit is near, the CTO calls the pause below at once. A pause in good order costs 20 minutes, a cut costs a day.

## The first half hour of a crew

1. `git fetch origin`, take `book3/sNN` as it lies, read `resume/sNN.md`, your `hand/sNN.md`, your row in `CREWS.md`, the last fifteen decisions.
2. `bash tools/book3/setup.sh` until it says READY. If `dl.google.com` is closed, the CTO asks the owner once for everybody; go on with pure Kotlin.
3. Compile the head and run its pure tests once, so that you know what you inherited and do not have to believe it. Write the numbers on your hand page.
4. Go through `wip/sNN-*.patch`: put in, finish, or throw away with a reason. No patch stays without an owner.
5. Start three workers with the briefs of your resume page. Push the hand page. Then step 1 of the way above.

## The CTO

- One session that writes no app code: it reads all fifteen hand pages every 15 minutes with `python3 tools/book3/board.py --ask`, answers, decides, writes decisions into `DECISIONS.md` on `book3/joined`, reads the real
  diff and test of one or two pockets, and sees that nobody stands still. It writes only in `docs/book3/` on `book3/joined`.
- A crew that has not pushed for 25 minutes gets a look; a session that waits for a permission is told to the owner in the first line of the next report, with its name.
- The next free decision is **164**; read 93 to 163 first (roadmap V2, order, cinema rows, the shared scene). Decisions are short, give the reason, and correct an older one openly.
- Independent check rounds (six readers and one sceptic, the crews with the most unchecked pockets) after each second round of the join.
- The owner is no engineer, works from a phone, and gets short reports in Hindi or Hinglish with Indian time: what changed, what is wrong, what only he can do. No jargon and no invented success.
- The owner speaks of 175 phases in seven books. The plan in this repository (branch `orders`, folder `plan/`, 26 December) has 150 in six; the longer one is on the branch `roadmap/eyes-175-v2` since
  29 December: 150 engine phases and 25 of film making. `ROADMAP-175.md` holds its 625 rows for Phases 51 to 75 against our code.
- What only the owner decides: money, accounts, anything public, the story, tests on phones and with people.

## The pause

When the owner or the account calls it: no new pocket, no new agent; ten minutes to finish; everything of all four agents to `origin`, commits or patches; `resume/sNN.md` written anew; ledger true; head compared with
`git ls-remote`; agents and builds stopped. The CTO checks all fifteen and writes this page anew.
