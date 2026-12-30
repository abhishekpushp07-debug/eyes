# Start again: Book 3 with fresh crews

Second pause, 29 December 2026, 21:12 UTC: by the owner's order everybody stops at 95 percent of the five-hour limit and starts again at **00:45 UTC (6:15 IST) on 30 December** (some resume pages still say 01:05; the CTO's message counts); the CTO wakes each crew with a message. The crews are
the same as before the pause and keep their sessions. Everything they knew stands in this repository in case a computer is gone. Read this page first, then `README.md` (the rule book, still in force), then your own page `resume/sNN.md`.
Where two pages differ, the order is: `DECISIONS.md`, this page, `CONTRACT.md`, `README.md`.

## Where it stands

| Crew | Phases | Head of `book3/sNN` | Done, broken by a second agent | Built, not checked | Waits for a phone, the story or a build | Not begun |
|---|---|---|---|---|---|---|
| S01 | 51 + 55 | 0c8490c71 | 8 | 27 | 0 | 15 |
| S02 | 52 | 7aeff2c63 | 8 | 8 | 1 | 8 |
| S03 | 53 + 61 | be809a14e | 38 | 1 | 3 | 8 |
| S04 | 54 + 56 | 953b07e4d | 24 | 6 | 4 | 16 |
| S05 | 57 + 60 | dcc9bcb22 | 15 | 16 | 3 | 16 |
| S06 | 58 + 66 | 9d86797d1 | 11 | 28 | 6 | 5 |
| S07 | 59 | c436f267c | 9 | 13 | 1 | 2 |
| S08 | 62 | d7f2da886 | 6 | 16 | 0 | 3 |
| S09 | 63 | 1c6f31b81 | 0 | 22 | 1 | 2 |
| S10 | 64 | 6cf2d2d30 | 1 | 21 | 0 | 3 |
| S11 | 65 + 75 | 3f0d0f235 | 2 | 32 | 3 | 13 |
| S12 | 67 + 74 | 332a6e5a4 | 10 | 11 | 0 | 29 |
| S13 | 68 + 69 | fa4b07842 | 24 | 9 | 1 | 16 |
| S14 | 70 + 71 | 8e237cde6 | 18 | 7 | 0 | 25 |
| S15 | 72 + 73 | 6cb0c7096 | 9 | 24 | 0 | 17 |
| all | 25 phases, 625 pockets | `book3/joined` 525ba3e02 | 183 | 241 | 23 | 178 |

**Saved work, tried by the CTO at the pause** (21:11 UTC, applied in a throwaway index, nothing compiled): every `wip/sNN-*` patch written this evening applies on its base. Four things to know. `s02-d-folders.patch` goes on `s02-d.patch` ·
`s03-page-step2.patch` on `-step1` · `s06-b-4` on `s06-b-1-tests` · S11's four `.mbox` files have a note in their first line, so `git am` calls them corrupt: `sed 1d file | git am -3`; `surface` and `season` go on 3a916e007, `lead` on the first
commit of `surface`, `reader` on the whole of `surface`.

The table counts only the 25 pockets of each phase. The board also counts the message forms of Phase 63 (P63.26 and up), so its numbers are higher.

What the marks mean stands in `README.md`. **Built** is written and green, but nobody else has tried to break it yet.

Nothing has run on a real phone. Seven phases (55, 56, 60, 66, 69, 74, 75) can only be finished when the final story is there; their machinery is what is being built. Phases 26 to 50 (Book 2) are being built beside us
on `book2/work-*` by another team: read them, never touch them. Our Phase 75 is finished only after Book 2 has passed its Phase 50 and both are one tree. `BOOK2.md` names the 22 places where the two differ.

## The way from here, in this order

**1. Green first.** The first join of this team is on `book3/joined`: 3f0d0f235 (code d02b222aa, rounds ten and eleven). Ran on it: every Android module with `:app` whole, 3,291 tests, 15 red, of which 11 are mended and green again; pure modules,
compiler, robot and the mended classes 3,353 tests, 0 failed; guards, seams, titles and 28 tool tests green; the APK builds, and the debug build opens in Robolectric (`QuietStartTest`). Red by name: `A11yAuditTest` 3 (S03, decisions 105 and 111)
and `BenchShotsTest` 1 (S08's pictures, not in the join). **Not run:** ktlint and detekt, the second system, `fresh.sh`, the time limits alone, an emulator, a phone.
Now round twelve: the newest hash of every crew. Each crew first takes this `joined` in, once, mends its own red, runs its Android modules whole and `:app` once, and writes `JOIN <hash>` on its hand page. S11 begins to merge at about 01:45 UTC.
No crew begins a new pocket before round twelve is joined. Each crew mends what its own work broke before anything else.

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
- The next free decision is **125**; read 93 to 124 first (roadmap V2, order, cinema rows, the shared scene). Decisions are short, give the reason, and correct an older one openly.
- Independent check rounds (six readers and one sceptic, the crews with the most unchecked pockets) after each second round of the join.
- The owner is no engineer, works from a phone, and gets short reports in Hindi or Hinglish with Indian time: what changed, what is wrong, what only he can do. No jargon and no invented success.
- The owner speaks of 175 phases in seven books. The plan in this repository (branch `orders`, folder `plan/`, 26 December) has 150 in six; the longer one is on the branch `roadmap/eyes-175-v2` since
  29 December: 150 engine phases and 25 of film making. `ROADMAP-175.md` holds its 625 rows for Phases 51 to 75 against our code.
- What only the owner decides: money, accounts, anything public, the story, tests on phones and with people.

## The pause

When the owner or the account calls it: no new pocket, no new agent; ten minutes to finish; everything of all four agents to `origin`, commits or patches; `resume/sNN.md` written anew; ledger true; head compared with
`git ls-remote`; agents and builds stopped. The CTO checks all fifteen and writes this page anew.
