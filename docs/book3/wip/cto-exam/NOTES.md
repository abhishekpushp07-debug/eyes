# Notes of the examiner (agent 4). Written 30 December 2026, about 17:05 UTC. Not in the repository.

## Where everything lies
- Worktree /home/user/examiner, detached at 4ecaa34b6, clean. /home/user/examiner-out/run/tree is a second git worktree of mine: remove at the very end with
  `git worktree remove --force /home/user/examiner-out/run/tree`.
- tables/*.py: break tables, mended. match.py for checking that every entry matches: /tmp/claude-0/s/504804402993/scratchpad/match.py.
- *.patch: tests of mine, all against 4ecaa34b6, NONE compiled or run. The builder takes them first, I break afterwards.
- The daemons (pid 1812, 2793) are not mine. Never bare `git stash`. Nothing is pushed by me.

## Judged by the CTO
accept P65.10 .11 | reject P65.02 .04 .06 .08 .09 .12 .13 .14 .15 | stay built until breaks have run P65.01 .05 .07 | P65.03: take the one gap (03_noLine), let four go |
P65.17-19 go to the builder with my lines before hand-in | decisions 150 (corrected), 151 (scrolls), 152 (marks and index).

## Sent and not judged yet: batch 4 (P75)
falls .01 (no clip, no place, though both compile on joined), .02+.04 (`seen` is held against zero only, half a look pays all debts), .20 (`back` unknown, handoff.py:122 untested);
.05 red on S11 (objection, plea, photos, calls); holds by reading .03 .07 .13 .16 .17 .18 .19 .21.

## Runs that wait for "the walk is over" (only pure runs, compiler table first)
1. cd /home/user/examiner; python3 docs/book3/wip/s11-breaks/several.py /home/user/examiner-out/run /home/user/examiner-out/tables/compiler.py   (CLEAN must be green; the first run was void)
2. sim, still open: CLEAN 16_onlyFirstWindow 16_onlyUnderstood 16_alwaysRight 75.03_notCleared _stuckUnsaid _signedSeed _stuckZero _firstOfTwo _wrongSeed (names as in tables/sim.py)
3. data.py with tables/simdata.py
4. logicrun.py with tables/logic.py, its own out folder (P65.01 .04 .05 .06, P75.03 .18)
5. patches P65.03, P65.02, P65.04, P65.06, P75.04 one after the other; P65.17-19, P65.02 and P71.16 need an Android build, only when the lock is free.

## Then
One in ten of the done pockets (saves, answers, the compiler's yes first): P52.06 P52.02 P52.13 P51.03 P53.10 P53.13 P53.07 P54.06 P54.10 P56.08 P57.05 P57.08 P58.04 P59.03 P60.16
P61.13 P61.08 P62.06 P63.10 P63.27 P64.01 P66.18 P67.14 P67.05 P68.10 P69.03 P70.09 P71.05 P71.10 P72.02 P72.09 P73.04 P73.05 P75.14. After that play p59, p62, p63, p64.

## Lap 1 of the draw (draw.py, seed 20261230), read at joined 154d4bfa1, about 17:30 UTC. Nothing run.
hold by reading: P58.04 P66.18 P53.10 P71.10 P67.05 P58.21 P53.22 (and P70.09, read before the draw was fixed)
fall: P61.14 (ClockBinding.kt contains(): a stretch that stands twice in a register of several nights is accepted; patch P61.14-the-same-hours-on-two-nights),
P68.10 (PlaceBinding.kt labels = associate: two rows for one thing, the first label and what it opens are lost silently; patch P68.10-a-thing-has-one-name)
hold with a point: P61.08 (FairLeak.answers(): `right.all` is true of no right option; a COMMIT question about his own messages with every answer wrong gets a green light; RETRY is caught by IrVerifier.kt:19)
Read a little and not judged: P52.06 P61.13. Next: lap 2 = P60.16 P62.06 P53.13 P71.05 P52.13 P54.06 P57.05 | P67.11 P58.15 P73.01
Batch 4 judged: P75.01 .02 .04 .20 rejected.

### CORRECTION (lap 1): P68.10 HOLDS
StoryReader.kt:96-105 `list()` refuses two rows with one `id` in every story table (test ClauseBindingTest.kt:269); `places` passes it (StoryTables.kt:117, StoryData.kt:93).
PlaceBindingTest goes round it by its helper bindRows (line 200). The patch is withdrawn (WITHDRAWN-P68.10.patch.txt), main was told. Lesson: follow the road in front of the class before a verdict.

### Roads followed again (joined 4ed476425, about 17:55 UTC), by reading, nothing run
P61.08 HOLDS: my hole was described wrongly (OptionParser.kt:39-46 needs a mark on every option; a right one marked [x] is refused by `wrong.none` in FairLeak.answers). Left: COMMIT, all [x], none is the message. No fault.
P65.04 stands (ledgerRows `require(status in marks)` throws at the first `back`). P75.02 stands, small (season_gate.whole is right, only the hand-run command says yes). P75.04 stands, small (heals after the next compile, wrong history stays).
P61.14 stands through three stations: ClockArtifact.contains (neighbours.any), CustodyCheck.shows (any), GapAnswer.stretches (both nights the same Target.Time). Patch not run.
RULE of the CTO: a fault that was only read counts when the road writer's file -> player's page was followed, or a test is red.

### Two rows with one key (task of the CTO, decision 153), where it stands
General rule: StoryReader.kt:96-105, every list whose rows have `id`, for all tables of StoryTables.kt.
Refused today, the refusing line read: choice.option `at` (InteractionBinding.kt options, `index in result`); choice, pin, art, stage, model blocks (Binder.kt entries); doc, log, info in ONE episode (Binder.kt readDocuments);
statements `at` (ClauseCheck.kt:66); field `at` (FieldCheck.kt:89); edit `at` (EditRules.kt:17); social `at` and `who` (SocialRules.kt:98,118); seal `at` (SealRules.kt:48); suspects by name (Nights.kt check); regions of a picture (Geometry.validate; NOT seen who calls it for [[art]]).
Falls: only a register's rows (P61.14).
STILL TO FOLLOW, no verdict: [[bench]] by `note` (SoundRules, SoundQuestions), excerpts by `file`, ledger [[paper]] by `file` and [[leak]] by `at` (LedgerRows), watch repeats by `at`, one picture in two [[art]] blocks (ArtBinding.kt:78, CompareBinding.kt:119: last one wins),
one log id in two episodes (LedgerRows.kt:55-60 associateBy, last one wins; ClockBinding.file uses singleOrNull), timeline ways and clocks (TimelineBook.kt roads: the shorter way wins, on purpose).

### Lap 2 of the draw, where it stands
P62.06 holds by reading (BenchSidecar.kt; the lengthMs its row leaves open is mended and tested, aRecordingIsAsLongAsItWasMeasured).
P53.13 read, NOT judged: ChannelAnswer.reaches() asks if a conversation is writable and not if it lies on the phone he holds; the order says "on a phone the player holds". Follow cast.threads of the held phone and check/ChannelReading.kt first.
P52.13 read half (MeanwhileTest strong; HandOverStopTest not read: "a restore in the middle gives the same frame"). P71.05 not read. P60.16 P54.06 P57.05 P67.11 P58.15 P73.01 not begun.

### When woken
1. If "the walk is over": pure runs, compiler table first (see the list above in this file). 2. Else: the tables STILL TO FOLLOW, then lap 2, then lap 3.
Pushed: nothing. Own programs running: none.

### Two rows with one key: FINISHED by reading (joined d860a22cc, evening), nothing run
Refused, the line read: bench by note (BenchRows.kt init, distinctBy); excerpts by file (FindRules.kt `twice`); timeline lanes, names, roads, clocks (BookNames.kt:123-154, TimelineReader.kt:48,85); call record id (CallRecordBook.kt:60);
one log or document id in two episodes (FilesBinding.kt record: singleOrNull); regions inside one [[art]] (ArtBinding.read calls Geometry.validate); ledger [[paper]]: two rows for one file are wanted (`given`), CustodyCheck groups them.
FALLS: one picture in two [[art]] blocks of one episode, asked in compare/overlay. CompareBinding.kt:109-119 (associateBy, last block of the FILE) against ArgumentView.kt comparisonImages (last pc of the PACK) -> ComparisonFrame.spots.
  Player: touches the right place, misses three times, then the list opens; the reader names no place. Not stuck for good. The other order (places in the block the check does not take) is refused with "Check comparison: MISSING_REGION" and no word why.
  Patch T-one-picture-two-art-blocks.patch (assumes nothing about the order; not run). No practice title has such a picture.
SMALL, only the writer against himself: watch [[quote]] twice with one `at` (WatcherQuoteCheck.kt:28-33 toMap, last wins: a second row without `of` silences the check of the first); ledger [[leak]] twice with one `at` (LeakAnswer.kt rows.find, first wins; each row is checked for itself, so the player always gets a fair one).

### Lap 2, verdicts by reading (joined d860a22cc), nothing run
HOLD: P62.06; P53.13 (phone in hand: PhoneReach.kt for every right way; a written way needs a line in its branch, ChannelReading.line, and PhoneCheck holds that line to the phone); P52.13 (restore test HandOverStopTest:109 over every mode and row);
P71.05 (500 seeds through save, load, history; lost sentence; page judged once); P60.16 (three kinds, once, two starts; the crash sentence is searched in every file. Its check "a file of Phase 57 is still read" has no test of its own, only everyKindIsWrittenAndReadBack: small).
P54.06 read, open point: a wall that has not come gives no page AND no list (FilmQueryTest last case): does the compiler refuse such a question on every road?
Left: P57.05 P67.11 P58.15 P73.01.
LAP 2 CLOSED: all ten hold by reading. P54.06's open point is answered: FilmArrival.kt refuses a film or wall question that comes too soon on any road (FilmArrivalTest:99,104). P57.05: SealFault has five and not six kinds (BROKEN_FILE became a null of read()), no harm. P73.01 P67.11 P58.15 hold.
Five of the ten (P60.16 P62.06 P71.05 P52.13 P57.05) are not in pockets.json, so ledgerCheck has never held them against their orders.
Next: lap 3 = P70.09 (read, holds) P69.03 P57.08 P54.10 P72.02 P61.13 P67.14 | P61.05 P69.04 P53.08

### Lap 3 (joined d860a22cc), by reading
P69.03 code holds; MARK is open: its own row ends "a second agent is owed" (the part of 30 December: a release asks the gate itself, the warning from 80 percent, media --json). Checked and NOT a fault: a draft over the limit hears no gate warning, but AssetLimits.kt refuses it with an error already.
P72.02 P61.13 P67.14 hold by reading (P72.02: 63 subsets against a second rule written from the order; P61.13: every place of a new tool; P67.14: forgotten clock, two things on one minute).

STOP LINE (CTO, limit). Lap 3 is NOT closed and NOT reported to main.
- By reading, on joined d860a22cc: P70.09 P72.02 P61.13 P67.14 hold; P69.03 code holds, its mark is open (see above).
- P53.08 P57.08 P69.04 P61.05 P54.10: code and tests were printed and read once, NOT yet compared with order and ledger row, no verdict.
- To look at first: P57.08 row says no real APK has been scanned (is that an open DEV behind a `done`?); of the P54.10, P61.05 and P61.13 tests only names and asserts were read in part.
- Nothing was run, no break was tried in lap 3.
Next: finish these five, report the ten to main in one message, then lap 4 from draw.txt. Runs only after "the walk is over", compiler table first.

## LAP 3 CLOSED (joined db991b615), by reading only, nothing run, no break tried
Holds: P70.09 P57.08 P54.10 P72.02 P61.13 P67.14 P61.05 P69.04. All rows' commits are on joined.
FALLS: P53.08. Order: STORY_WATCH_UNFAIR is "a warning, an error in a release". The switch was never built.
  Road: book/watch.toml + a `channel` question -> FairWatch.kt:176 (WARNING) -> Emitter.prepare -> RoundEnd.judged
  (HELD = BIND_CLIP_INVALID, STORY_ANSWER_CHANGED) -> FairPlay.kt heldFor (STORY_ANSWER_ABSENT only) -> pack is written, Commands.diagnostics SUCCESS.
  KnownFindingsTest:45 looks like proof and is none: it calls known.held() by hand; no release gives it this code.
  Mend: heldFor takes STORY_WATCH_UNFAIR too (FairPlay.kt, S01; asked for in hand/s03-asks.md:103). Test: P53.08-a-release-waits-for-a-fair-watch.patch
  (against JOINED, not 4ecaa34b6; git apply --check ok; not compiled, not run).
  NOT a fault: "four seconds" is held by the screen (decision 70), not by the compiler.
MARK: P69.03 -> built. Code since 7be0dbc4b (7be0dbc4b, 2b757dc2f, edb92602b, bc9b02ae7) broken by its builder only. My reading found no fault; breaks are owed.
Small, no verdict: P57.08 no APK scanned (its order asks for none). P69.04 "the gate has named it" is proven in MediaGateTest:249 on a sample, not on p68;
  the robot has its own copy of the rule and counts a stand without pictures as shown, the gate (EpisodeMedia.kt row()) does not.
  Worlds.kt LIMIT 20,000: over it a fair watch counts as noticed and nothing is said; FairPlay says "Not checked" there.
All 221 done rows searched for words of their own that name something open: besides P53.08 and P69.03 only P67.05 (clock from a camera, G47: no breaks) and
  P70.02 (order within one minute has no test, two breaks not run) are left. The search is by words, so it finds only what a row admits.
Score: 30 of 221 drawn and read, P61.14 and P53.08 fall, P69.03 loses its mark, 27 hold. Next: lap 4 from draw.txt; runs only after "the walk is over".
