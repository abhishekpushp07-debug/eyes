# Start again: Book 3 with fresh crews

Fourth pause, 30 December 2026, 10:20 UTC: the week's limit stands at 74 percent and the owner's line is 75. **All fifteen crews rest, no build runs, everything is on GitHub.** If the owner raises the line, work starts at once; if not, when the week is new, after **5 January 19:00 UTC (6 January 00:30 IST)**. The CTO wakes the crews with a message, **one after the other and not all at once** (fifteen at once cost 13 percent of the week in eighteen minutes).
The crews are the same and keep their sessions. Everything they knew stands in this repository in case a computer is gone. Read this page first, then `README.md` (the rule book, still in force), then your own page `resume/sNN.md`.
Where two pages differ, the order is: `DECISIONS.md`, this page, `CONTRACT.md`, `README.md`.

## Where it stands

| Crew | Phases | Head of `book3/sNN` | Done, broken by a second agent | Built, not checked | Waits for a phone, the story or a build | Not begun |
|---|---|---|---|---|---|---|
| S01 | 51 + 55 | 3587c3d8d | 12 | 25 | 0 | 13 |
| S02 | 52 | a45a792a4 | 10 | 2 | 1 | 12 |
| S03 | 53 + 61 | 4212de4da | 38 | 1 | 3 | 8 |
| S04 | 54 + 56 | 91cf4f96e | 24 | 8 | 3 | 15 |
| S05 | 57 + 60 | 491de7bc0 | 14 | 20 | 3 | 13 |
| S06 | 58 + 66 | 177b6759a | 18 | 21 | 6 | 5 |
| S07 | 59 | 0965459d2 | 9 | 13 | 1 | 2 |
| S08 | 62 | 15bd292f5 | 8 | 16 | 0 | 1 |
| S09 | 63 | bdf7ae356 | 3 | 19 | 1 | 2 |
| S10 | 64 | ae30c9cc5 | 1 | 21 | 0 | 3 |
| S11 | 65 + 75 | 5429abb16 | 2 | 32 | 3 | 13 |
| S12 | 67 + 74 | e9ac0ea6d | 14 | 8 | 0 | 28 |
| S13 | 68 + 69 | 78fce09f5 | 26 | 10 | 1 | 13 |
| S14 | 70 + 71 | d083ac748 | 25 | 6 | 0 | 19 |
| S15 | 72 + 73 | 446d7041a | 16 | 17 | 0 | 17 |
| all | 25 phases, 625 pockets | `book3/joined` 857ac4f75 | 220 | 219 | 22 | 164 |

**Saved work, tried by the CTO at the pause** (01:55 UTC, applied in a throwaway index, nothing compiled): 40 of 44 `wip/sNN-*` patches of these two evenings apply on the base they name. The other four are meant so: `s02-d-folders` goes on `s02-d` ·
`s06-b-4` on `s06-b-1` and its tests · `s06-d-recap` on a3d883e88 with `s06-d-tests` · `s14-composed-journal` on S11's trial tree. S11's older `.mbox` files have a note in their first line: `sed 1d file | git am -3`.

The table counts only the 25 pockets of each phase. The board also counts the message forms of Phase 63 (P63.26 and up), so its numbers are higher.

What the marks mean stands in `README.md`. **Built** is written and green, but nobody else has tried to break it yet.

Nothing has run on a real phone. Seven phases (55, 56, 60, 66, 69, 74, 75) can only be finished when the final story is there; their machinery is what is being built. Phases 26 to 50 (Book 2) are being built beside us
on `book2/work-*` by another team: read them, never touch them. Our Phase 75 is finished only after Book 2 has passed its Phase 50 and both are one tree. `BOOK2.md` names the 22 places where the two differ.

## The way from here, in this order

**1. Common ground first.** `book3/joined` holds round fourteen: code cb34c1920 (615039ca9 with its pages), joined by S11 on 30 December at 09:31 UTC. It is round thirteen (b163cd44d, all fourteen crews) and four hashes above it: S10 843082774, S09 521ef9721, S01 b66fd52f4, S06 e21698dc4. Pure modules whole 4,553 tests, 0 failed.
Android: the eight modules that round fourteen touches 3,788 tests, 1 red, `ChannelSheetShotsTest` in a whole run of `:surfaces` (S03; green alone), `:app` 435, 0 failed; the other twelve ran whole on round thirteen (4,642 tests in all, the same one red). Guards, seams, API pages, every test source and the APK are green on the commit itself;
on an emulator with Android 11 the app of round thirteen went on with an evening that the old version had saved. The numbers per module: `resume/s11.md`, section 1. **Not run:** a phone, the emulator on round fourteen, `fresh.sh`, the tool tests, detekt and ktlint over the merged tree.
After the wake each crew takes this `joined` in once and reads its lines on `hand/s11.md`. **Because it is the second join after `AUDIT-5.md`, six independent readers and one sceptic break the joined tree first of all.** Then each crew's first piece, in the order in which the CTO wakes them:
- **These want a breaker who did not build:** writer-1 and writer-5 (S14's compiler rules: S01 breaks), the shut lock with two ways (S06 e21698dc4: S14 breaks), the robot's hands (S01 b66fd52f4: S09 breaks), the case table in the save (kill-2, S15: S07 breaks). Broken already: S06's three rules (S14), the calls of S10 (S08), the memory of the tools (S02), writer-4 and kill-5 of S09 (S01), the hands for a post and a comment of S09 and the page of S10 that sleeps under a call (S15 446d7041a, 46 tests in `wip/s15-breaks-s09-s10.patch`, one red on purpose), the film in a conversation of S04 (S13 78fce09f5, 13 tests in `wip/s13-breaks-s04.patch`, not yet run against the broken rules).
- **S01:** `wip/s01-desk.patch`; the 27 breaks that no test noticed; reach-4; it reads the rows of decision 138.
- **S02:** the nine red tests of P52.09 to .12, then P52.14 with `Device.folders`, for which S06 waits; S04's `wip/s04-K2.patch` before format 3 closes: a kept frame is weighed again by a new cut, so an answer already given can change.
- **S03:** `ChannelSheetShotsTest`; names of tests in 22 rows (honest-5); a second agent for the kept pages, the arrow and the audit at rest.
- **S04:** a film page starts again after the phone was killed: `ToolMemory` around it (`wip/s04-film-killed.patch`), and with it together-6; a page that uses `Covered` without a window wants `GlassPage` too. From S13: when she writes while he watches, Back may not bring him to his line (`wip/s13-breaks-s04-open.txt`, app or test, not known); the lock must not close the film, it waits under it as every page does (134, 139); a film that failed gets its own button to try again.
- **S05:** two suspicions, read and not tested: a photo of a later episode in a testers' build (`Placeholders.kt` meets `TitleCut`), two report pages that can give a tester away (`PanelBasis.kt`).
- **S06:** the question that vanishes while the story is busy (P66.07, `s06-g-2`). **S07:** the walk of Phase 68 to its summary, honest-4. **S08:** the bench is gone when he turns the phone while it rings (`BenchDoor.opened` into `ToolMemory.Page`, S15's red test); the faults of P62.07, 141 breaks that wait. **S09:** S15's tests; two tests for P63.29 (`hand/s01.md`), the rows of every answer (138; the search over the 37 forms is in `resume/s09.md`), a batch of breaks that opens P63.02.
- **S12:** P67.16 opens its timeline (`wip/s12-w.patch`). **S13:** the walk of Phase 59 (130), a kept length that outlives the app (`wip/s13-c-kept-length.txt`), the reading tests of all crews again (128); before that the three tests it still owes S04. **S14:** P71.22 under decision 137, read and not run. **S10:** S15's tests. **S15:** P72.07 wants one more test in the shell.
- **S11:** ktlint is red in ten files of the joined tree (`PlayingTitle.kt`, `TimelineBook.kt`, `LockCheck.kt`, `FilmPages.kt` and others); the bundle of P65.21 to .23 and Phase 75; the detekt lines by crew (`wip/s11-detekt.txt`); round fifteen when the CTO names it.

**2. Check what is built.** Each crew breaks its built pockets on purpose, a second agent and never the builder, and moves them to done or mends them. A crew with more than six unchecked pockets builds nothing new
(decisions 23, 27, 41, 65, 85). The first to mend, because a writer would lose a chapter by it: the serious points of `AUDIT-4.md` on P55.01, .03, .04 and .09. Then `HOLES.md` (its lines by crew), `roadmap/sNN.md` (what the 175-phase roadmap asks and we lack, serious ones first; decisions 93 to 99) and the audits: what `AUDIT-1` to `AUDIT-4` found and is not mended yet.

**3. Build the rest**, in the order of `resume/sNN.md`. Phases that others stand on come first.

**4. Close the phases**, one after the other: somebody who built none of it plays the practice title of the phase from start to end, by hand and by ear; then the gate pocket and the report. A phase is closed only when all
its 25 rows say done or a true `pending-…`.

**5. Book 2.** When its Phase 50 is passed, S11 joins it on a branch of its own, `book3/with-book2`, with `BOOK2.md` in hand, before it touches `book3/joined`.

## What the first day taught

- **Push every 20 minutes.** What compiles as a commit, what does not as `wip/sNN-*.patch` with its base hash in the first line. A container can go at any moment, and so can the credit.
- **Join in rounds, and merge once for each round.** S11 names a round about every 90 minutes. A crew takes `book3/joined` in once after a round, within half an hour, and not in between: every merge costs an hour of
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
- The next free decision is **140**; read 93 to 139 first (roadmap V2, order, cinema rows, the shared scene). Decisions are short, give the reason, and correct an older one openly.
- Independent check rounds (six readers and one sceptic, the crews with the most unchecked pockets) after each second round of the join.
- The owner is no engineer, works from a phone, and gets short reports in Hindi or Hinglish with Indian time: what changed, what is wrong, what only he can do. No jargon and no invented success.
- The owner speaks of 175 phases in seven books. The plan in this repository (branch `orders`, folder `plan/`, 26 December) has 150 in six; the longer one is on the branch `roadmap/eyes-175-v2` since
  29 December: 150 engine phases and 25 of film making. `ROADMAP-175.md` holds its 625 rows for Phases 51 to 75 against our code.
- What only the owner decides: money, accounts, anything public, the story, tests on phones and with people.

## The pause

When the owner or the account calls it: no new pocket, no new agent; ten minutes to finish; everything of all four agents to `origin`, commits or patches; `resume/sNN.md` written anew; ledger true; head compared with
`git ls-remote`; agents and builds stopped. The CTO checks all fifteen and writes this page anew.
