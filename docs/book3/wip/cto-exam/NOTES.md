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

## LIST FOR S01: WHAT MUST HOLD A RELEASE (joined 3a4c4241a, by reading only, nothing compiled or run)
Paths under script/compiler/src/main/kotlin/studio/script/compiler/ unless said otherwise. Crew branches s01 s02 s06 s09 s11 were searched too.

PROMISED AND NOT THERE
1. STORY_WATCH_UNFAIR (order P53.08, decision 157). check/FairWatch.kt:176 WARNING, not in emit/RoundEnd.kt:143 HELD nor in check/FairPlay.kt:72 heldFor.
2. Answers without a hand (decisions 138, 141; 149 for file(..)/pin(..) in an action or a search). bind/TargetHeads.kt:46,48,51 take phrase, nothing, control without a word; no branch refuses file/pin there.
   Also: check/ActionCheck.kt isThing shuts out only Text and Time, so an ACTION whose one answer is control(..), nothing() or phrase(..) passes in a release. An action never opens a list
   (engine query/VisibleToolOptions.kt:61 asks for TOOL), so with resolve = retry he stands still for good.
   TWO half mends exist, take one:
   S09 docs/book3/wip/s09-b-rows.patch (branch s09): all 37 forms, code STORY_ANSWER_WAITS in HELD, isThing by the table. S09 calls it NOT ready: some rows say "ready" and were only read. Does not apply to joined as it is
   (needs s09's SilenceCheck.kt). S06 docs/book3/wip/s06-w1-compiler.patch (branch s06): check/NoHand.kt, 8 pairs, only file, pin, details; S06: 1,578 tests, 1 failed, mended and not run again; not control, nothing, phrase.
   They disagree: a photo by file(..) in an ACTION (S06: heard, when files.toml names it like its picture; S09: waits) and details(..) of a paper in an ACTION (S06: no hand; S09: ready).
   Best: S09's table, with S06's difference between photo and paper.
3. A watch whose clock ends before its picture comes (decision 149, S11): "is an error". check/FieldCheck.kt:117-125 looks at `deadline` only for a walk. deadline = 20 with a window that opens at second 60 compiles;
   the time is over before there is anything to see. Not on the head of s11 either, but WRITTEN in s11 docs/book3/wip/s11-above.patch ("Write deadline = 21 or more", FieldBindingTest), never compiled.
4. A raid with more than 20,000 orders (decision 150). check/FieldCheck.kt:136 WARNING, code BIND_FIELD_INVALID, in no list. WRITTEN in the same patch of S11: an error with the number (177147 orders), in a draft too, so it needs no place in the list. Never compiled.
5. In a title with several phones each folder names its phone (decision 149, S02). No code on joined, s01, s02. WRITTEN by S02 with its test: branch s02, docs/book3/wip/s02-d-rule/FolderPhones.kt.draft
   and FolderPhonesTest.kt.draft, wiring in s02-d.md; it needs s02-d.patch. Until then PhoneCast.holding() of that patch lays a folder that no phone names on the first phone without a word.
6. "Not counted" in a release (decision 157). Said, but only as a WARNING:
   check/CaseRules.kt:158  check/LastThings.kt:90  check/SealRules.kt:128  check/SocialFairPlay.kt:72 (PictureRules.kt:41 uses it)  paper/PaperRoads.kt:43  book/TimelineAnswerCheck.kt:80  (STORY_RULE_FAILED)
   check/QuotedBackCheck.kt:193 (BIND_CLAUSE_INVALID)  check/FairPlay.kt:61 and check/MoveRules.kt:133 (STORY_ANSWER_UNCHECKED)
   Not said at all:
   check/Worlds.kt:102 (S01 has it). Its callers, heaviest first: film/FilmArrival.kt:88 (a film or wall that has not come gives neither page nor list: P54.06), FairWatch.kt:67, KnowledgeCheck.kt:21, FairLeak.kt:57,70,
   QuotedBackCheck.kt:219, WatcherQuoteCheck.kt:60,189, LedgerLines.kt:67, Readable.kt:92,101,114. No test names this limit.
   check/ShutLocks.kt:73 (on purpose; "every way is shut and nobody gets on" is then never said). check/SealLeaks.kt:146. check/LastScenes.kt:90: its comment says the proof of the endings has told it,
   but it watches more facts than that proof (table.watched() + every block), so it can be too many here and not there.
   Fine as they are: EndingProof, Nights, CustodyCheck (errors already), PhoneMinutes.kt:95, SealLeaks.canHold (accuse when in doubt).

TRAPS FOR THE ONE LIST
a. STORY_RULE_FAILED must not go into it: the rule "hook" (check/StructureChecks.kt:49) and an end off screen (resolve/CallResolver.kt:280) are warnings with the same code, a short logline would stop a release.
   "Not proven" needs a code of its own (Roads.kt:110 is the one place). The same for BIND_CLAUSE_INVALID. BIND_FIELD_INVALID needs no place (S11's patch).
b. 157 ("in a release that is an error") stands against: docs/bindings/sittings.md:100 ("A release does not wait for it"), hand/s14.md:5, and FairPlayTest.kt:122, which asserts WARNING for UNCHECKED in a release.
   Decision 99 only says "said, never passed over". The CTO has to say which holds. If 157: # MEANT is the way out where the rule reads it (FairPlay, MoveRules, Continuity, SocialFairPlay not in a feed); the others have none.
c. KnownFindingsTest:45 is green without any release giving the code. The test has to go through compile --release.

PROMISED AND THERE: files named in tables, films without words, open needs, sealed packs, fixtures by folder, media gate and large films, names of the makers, changed answers, gallery and app kinds, clip in an answer,
   STORY_ANSWER_ABSENT and the sitting that is lost, action with only words or a time, clip over 90 s, words of a fact.
SMALL: a release with endings and credits.toml of nothing but ours = ["*"] names nobody and is green (bind/CreditsReader.kt); decision 122 can be read either way.
TOOLS: the release check knows development classes by a list of names (build-logic CheckReleaseContentsTask.kt:217-232). P51.18 (studio.app.DeskJournal) and P75.09 (studio.app.book3.PlainMode) are not built yet;
   as ordered, their [BUILD] checks "finds no trace" would be green with the class inside. FeedScrollActivity, KillTestRunner, EffectsWorkload are not known to it today (they are kept out by the source set).
   Decision 89: nobody runs `studioc diff` against the version that is out (S11).
What ran in the patches of S02, S06, S09 and S11 is their own word. I compiled nothing.

## LAP 4 CLOSED (joined 3a4c4241a, by reading only; nothing run, no break tried)
All ten hold: P63.27 P53.07 P64.01 P75.14 P63.10 P52.06 P52.02 | P68.03 P56.16 P52.15. All their commits are on joined. 40 of 221 read, 37 hold; P61.14 and P53.08 fall, P69.03 back to built.
- P75.14: one gap, open since AUDIT-4:96. Nobody tests a player who read the epilogue too; `behind >= last.episode` -> `==` in panel SeasonReach.kt road() stays green by reading.
  Patch P75.14-who-read-the-epilogue-has-ended.patch (against joined, apply --check ok, not compiled).
- P63.10: "an effect outside the set refused" has no test of its own; the road is safe: StoryReader.scalar refuses any word outside a closed set, StoryTablesTest:193 holds that. No patch.
  Small: the counts of a stream use StreamWords() in English, a title in another language gets no counts, and nobody tells the writer.
- P52.06: the names he gave to kept lines do not cross into the next evening (ViewState.starting). No fault: VisibleRows.visiblePins shows only pins of the running evening, so he sees no line that lost its name.
  Whoever ever shows pins of an earlier evening has to carry the names first. SaveSlot of the order is Loader.Slot; no app opens Replay today; SessionLeaseTest holds the lease.
- P53.07: two options on one way beside a third: refused by TargetBinding.kt:58 (BIND_TARGET_SHARED, TargetBindingTest:37). Comment "No bind file knows the word contact yet" in ChannelsTest is stale (titles/_fixtures/p53 uses it).
- P56.16: row says "right to one frame"; its test allows 1.5 frames at t10/t50/t90 and 2 for the start after skipped pictures. Reword the row.
- P52.15: 1,000 seasons in the test, 10,000 run once by hand (row says so). P63.27: its row says "2nd: B" and "second agent still to come" at once: strike the second.
Breaks to run after the walk: only P75.14 (`==`), with the patch.

## LAP 5 CLOSED, THE DRAW IS FINISHED (joined 3a4c4241a, by reading only; nothing compiled, run or broken)
Seven hold: P51.03 P53.04 P57.15 P59.03 P70.02 P73.04 P73.05. P56.08 FALLS. 48 of 221 read: 44 hold, 3 fall (P61.14, P53.08, P56.08), P69.03 back to built.

P56.08 (what is still missing). A film or a moving picture that nobody made gets a green release. The road:
  script `[video, 0.20] The gate.` or `[video loop] The sea.` without [[art]] -> lower/LoweringMedia.kt:60,61 Body.Media with no assets -> emit/Placeholders.kt:122-125: only voice, photo, screenshot, scan get a
  name and an AssetRef, `else -> return` -> emit/Missing.kt: neither header.assetRefs nor cards know the line, so it is not in the list and `stops` is empty -> check/WaitsFor.kt:262 Need.open: FILM video and
  PICTURE video.loop are "ready" and never open -> green.
  The player: the film is a grey box "Video 0:20 / unavailable" (chat LiveAttachment.kt genericAttachment); the moving picture is an empty box, nothing is drawn (SessionLoops.kt:69 `?: return`).
  Worse for the moving picture: WITH its [[art]] and its file it stays empty too. The same `else -> return` gives no AssetRef, SessionPhotos.pages() filters by the op and finds none, loopAsset is null. The list of needs
  says "ready" (abilities.tsv:81), Missing says "ready". Known in survey/media-render.md:141 and in a comment of MediaShotsTest, in no pocket, page of a crew or patch. LoopSessionTest builds its AssetRef by hand.
  Mend: in Placeholders.kt "video.loop" -> "image"; "video" without art -> a need of kind clip with a name like a photo's. A film WITH art comes over its [[film]] row and must not be asked for twice.
  Test: P56.08-a-film-nobody-made-stops-a-release.patch (RoundEndTest, two tests, applies to joined, not compiled). An animated WebP passes AssetHeaders as an image (VP8X).
  Small beside it: a film with [[art]] and its file but without [[film]] is told "has no file: image yard" (cards() asks for an image): it should say that the [[film]] row is missing.
P51.03: its [DOC] check "two branches merge without a conflict, noted in the ledger" is not in its row. `guarded` lets an Error through (a StackOverflowError would end the compiler without a name).
P59.03: "both orders of a and b work" is not so: the second name has to be the later paper, else the writer is told "other papers than its question" with the line. docs/bindings/papers.md says it right; the order should.
P57.15: after `leave` a page that the owner kept under another name (`panel-page (1).html`) still holds his words and is not named by unsure(). Trap for S11: SaidOfEnding.file writes said-of-endings/ without marks, no
  command calls it yet; the day one does, PanelFolder.forget has to delete that folder like the page, or his words stay until the next count.
P70.02: the gap its row admits is closed: ForwardedVoicesTest.ofTwoFirstWritersInOneMinuteItIsTheOneWhoStandsEarlier (8c2681551) goes red without `seq`. The two breaks of its row still have not run.
P73.05: nothing in the app asks `afterwards` or sets creditsSeen yet, so its place on the phone belongs to the later pockets of Phase 73.

P56.08, asked by the CTO: film/RowlessFilms.kt does not close the hole. Films.kt questions() calls faults(options) only for the options of an Op.Ask, and it looks for films an answer aims into (moment, stretch, thing). A film line
that no question speaks of is never seen; and `sent` is filled from body.assets, which is empty without [[art]].

## THE FOUR PRACTICE TITLES, STOPPED IN THE MIDDLE (joined 3a4c4241a). READ, NOT PLAYED: story and bind files only, no picture, no sound, no phone. Still to be played.
Read whole: the four stories, the bind files of p59, p63, p64, README and papers a, b, c of p59, porch and attic of p62. NOT read yet: p62 e1.bind.toml, README, stair.toml, cast; what a miss does in p59.
Not looked up: whether the makers know any of this already.

p59 Six Sheets
- LAYERS, unfair: "What shows through the day list?" Both answers are true, the water mark shows through as well, and he is told no. Ask for what somebody wrote.
- LIGHT, unfair: the wrong mark is "at 18:30". The night page says later "taken by hand, half past six", so the time belongs to the grey parcel too. Nobody ever joins the two, and that would be the best find of the evening.
- 22:54, lost: after BARS Wren has said "All right, it was me". Then he asks "Show me one page that says where the parcel went", as if nothing had been said. The tension is gone before the last question. Put BARS last.
- FIT, bored: the other strip says "Bread, milk, stamps". The words give it away, nobody has to look at the edges.
- Bored from question 1 to 6: ONEHAND TWOTYPED PRESSED THROUGH NAMED are set and never read in the story. Five of seven answers change one line. note-b, the one strange hand, is in no question.
p62 Three Notes
- 17:03 to 17:05, lost: "everybody says they were somewhere else", but all three notes are sent by Una, unmarked and without a name. He cannot know who speaks, and the last question ("The one who was never in the mill") has nobody behind it.
- Bored at the end: no answer sets a flag, the evening ends the same for everybody.
- To look at when played: the question about the side (left, right) on a cheap phone with one speaker, and without sound.
p63 The Hook, The Empty Ring
- e2 08:00 and 08:09, lost: the till roll is taken as proof that Rasmus was in the shop, and nine minutes later the same roll is refused with "No name on it". It had none the first time either.
- e1 23:31, lost: Pia holds up a brass key and the lamp goes out. It is the strongest second of the evening and nobody ever speaks of it again; in the morning Rasmus has the keys.
- Good: the last sale at 18.50 after "Shop is shut" at 18:20, and the changed comment.
p64 The Porch
- 00:54, lost: "He has my spare key since the flood", says Orla. Why does Orla's key open Lin's door? One word is missing.
- 00:57, lost: he says "It's Lin from number nine", Wim says "The one with the bicycle" and then "Who says I have a key?" On this road nobody has said a word about a key.
- 00:59 to 01:01, let down: blue pot, green pot, "the green one is a trap", and the next line is "Saw your light go on". He never chooses a pot and never opens the door. The best second is told and not played.
- 01:12, lost: who picked up and talked to Wim still gets "Missed voice call · Wim" as the last thing of the evening.
Nowhere stuck for good, as far as reading shows: every question has a right answer from something that he holds without keeping anything.
NEXT: see order.txt from the first pocket that draw.txt does not name; runs only after "the walk is over": "Then" and "When woken" above, and the 19 patches.

### p62, read whole now (30 December, evening; joined 4724514f6). Read, not played.
- CORRECTION: the last question has somebody behind it. Notes one and two are one voice (118 Hz), both made on the porch; in the second he says that he stands on the stairs of the mill. So he lied. That is a good find.
  What stays: nobody ever says who he is. The blurb and the cast know two people, Ori and Una, and Una sends all three notes unmarked, so a player thinks that Una lies to him. One word mends it: "[forwarded]" and a name.
- After question 1, lost: Una says "So there is a road", but the rumble has "an even knock in it" and two low tones before it. That is a train.
- Fair: the bell at 9.5 s makes 16.11; the cut at 6.4 of 14.3 s is close to the middle; the bench tells the side in words, so one speaker or no sound is enough.
- The evening ends with "One more voice note is waiting", and there is none. Nothing that he answered changes it.

### Lap 6 (25 pockets, order.txt = the reading order of the 173 that were left; show.sh Pxx.yy prints order and row). Joined 4724514f6 and f531ea60f, by reading, nothing run
FALLS
- P70.22 (S14 with S06): "the record can be opened from the files at any time". Nothing outside engine/paper/WrittenPapers.kt reads WrittenPapers (git grep on joined; config/unmounted-allow.txt has it; hand/s14.md:30 "no patch yet"; map.csv "partial, no screen lists or opens one"). The row's "S06 shows it in the files app" is not true. Player: the record and what he signed are nowhere. Engine half is good.
- P57.20 (S05): the card with the writer's answer (ui/settings/panel/Reply.kt:52) does not scroll. Its only way out is the button under the text. 360 x 568, letters 2.0: about 95 signs of answer and the button has no height left. Nothing limits the text: PageStyle.kt textarea, Remarks.replies, SealedReplies, PanelHost.kt:222, PanelSteps, PanelStepScreen.kt:49. Back finds no handler, puts the app away and the same card is there again until the app is killed (then it counts as read). Shot test uses 38 signs at 1.5. Patch P57.20-a-long-reply-can-be-put-away. Door and three questions scroll, only this card does not.
TO MEND
- P58.16 (S06): ClipPage.kt clipFoot, rememberScrollState() without key: the words of the second film begin where the first was scrolled to. Patch P58.16-the-words-of-the-next-film. This is the one real hit of decision 161's rule.
- P57.20 also: endingInSight is always false (PanelHost.kt:138), so "never while the ending is on the screen" tests a value nobody sets; the real guard is SoloRoot. Typed words are lost with a killed app.
- P73.19: Cut.kt:36 gives an inexact cut for a question he never came to, order says nothing. No caller yet (P73.20).
- P52.19: Phones.nameOf has no caller; case file, board, previously and "sent by" show the written cast (CaseFiles.kt:41, Previously.kt:98, CaseBoard.kt:212, RevealedSound.kt:36, Voices.kt:123): on a phone with `names` one man has two names. Judge at P72.13.
ONLY A NUMBER
- P53.23: the [SHOT] sheet of all screens in three languages is not in the row; stands on P53.15/.17/.18 pending-build and .21 without a row.
- P61.09: 20,000 items measured by hand, no test.
HOLD: P57.21 P69.11 P54.19 P58.13 P55.09 P70.15 P54.09 P69.16 P68.15 P61.12 P71.02 P52.07 P53.09 P58.05 P58.07 P69.08 P71.04 P61.16.

### Decision 161, the whole sweep (remembered.py, 313 places on joined), judged by reading
Only ClipPage.kt:116 is real. The surfaces that keep their question under (session, question) are safe: the phone is not composed before the first whole frame (PlayPhone.kt:131, BOOTING shows the preview), and the question is a data class, so a new one is a new key. The rest are constants (lexicon), states or stable owners.
Scroll states without key: also seen Envelope, PlaceChooser, casefile Page (key(leaf) above it), StatementPage: right.

### Lap 7 (37 pockets), joined d7be9d3c6 and 8a3579848, by reading, nothing run
FALLS (the ground)
- P56.09 (S04): stands on P56.08, which went back (159). The report counts what Missing finds, and Missing does not see films. Built until P56.08 is done. The same for P61.15 and P61.20, which stand on P61.14 (not read yet).
TO MEND
- P53.16 (S03): ChannelSheet.kt, the question above the ways neither scrolls nor has a limit, the message below takes up to half. 360 x 568, letters 2.0: 32 + 52 a line; with five lines of question (from about 70 signs) and a message of 110 signs the list of ways has no height left. No way can be touched and the reader finds none; Back leads out, the question stays: he stands still. Its own test uses 412 x 915 with letters 1.0. Longest question of a tool in the practice titles: 42 signs, so no title shows it today. Nothing in the compiler limits a question. Patch P53.16-a-long-question-leaves-room-for-a-way.
ROW TO REWORD
- P56.12 (S04): the order's last rule, "an answer that is a word can be typed in that language", has no TwinRule and no test, and the row does not say so (map.csv calls the pocket blocked, Book 2 P42). Its commit is written "this", which nobody can look up. RoundLanguages is its only caller.
- P53.05: over 20,000 worlds "yes" without a word: known (DECISIONS, "What was not counted is not called fair"), S01.
- P67.04: CallPage.keep keeps a filtered record row by row and not with setRowPins (resume/s12.md knows). canKeepRows asks first, so he sees a half act only if the story moves in between.
- P60.01: the row says that nobody else has read the last mend 4b4486274. Read now by me: right; by reading each of its two tests needs its line (not run).
- P67.03: Timelines.named shows the written cast (shownName) although its comment says "the name that his phone shows": one more place for P52.19.
HOLD: P67.04 P68.08 P68.18 P51.01 P51.04 P51.07 P52.05 P53.01 P53.05 P53.11 P53.12 P54.05 P55.06 P56.07 (no title asks for a standard yet) P57.01 P57.03 P57.04 P57.07 P58.02 P58.06 P58.19 P59.02 P59.04 P60.01 P61.04 P61.06 P61.07 P61.17 P62.02 P66.15 P67.01 P67.02 P67.03 P67.19
The road of unmounted-allow.txt: 17 lines, two of them belong to a done pocket: P70.22 (back) and P56.02 (OpeningPlay, its order asks for the clock only, and no other pocket's row leans on it).
Rows whose order names a kind of check that the row does not name (kinds.py): P51.04 BUILD, P51.05 SIM, P67.10 SHOT, P67.22 SIM, P70.13 .14 .15 .17 SHOT (pictures are named in words), P72.06 SIM. Look when they come.

### Lap 8 (28 pockets), joined b4e39d2b8 and book3/s15 8ca8b84a9, by reading, nothing run
FALLS (the road)
- P70.16 (S14): the order wants a dull knock and the sound of the room sinking to nothing in 120 ms. HearingPlugin.kt:48 takes `RoomSound`, whose default does nothing, no class in the tree implements it and P70Wiring.kt:9 hands none in. The player hears neither. phase-70.md says so under "Left open by P70.13 to P70.16", the row does not. The quiet itself, the same for right and wrong, holds.
FALLS (the ground)
- P61.15, P61.20: stand on P61.14 (reject). In themselves both hold.
TO MEND
- P72.09 (S15): the order refuses "a flag that is read before the opening". SealLeaks reads the branches of the script, indicators, widgets and promises. It does not read `given` of a [[watch]] or [[device]] (book/watch.toml; WatchWindows.kt:37, page of devices) nor `when` of an outcome of a sitting (SittingBook.outcome). With given = "SAID_T" a device appears in his list the moment he gave that one answer. Patch P72.09-a-device-gives-a-sealed-answer-away (on book3/s15).
- P72.10 (S15): SealSilenceTest cannot see it: SessionState.told() asks neither Watch.devices nor the sitting, and the practice season has neither table. Holds as ordered, goes with P72.09.
- P72.14 (S15): ThreadsReader takes `words` from anywhere in the evening, also a later line, or one that is said only after the other answer (aPromiseMayBeAReply: the promise is made by "I will tell nobody", the words come from the branch of the other reply, and the test wants no fault). The case file then shows as a promise what he never read. The order is met word for word.
ROW TO REWORD
- P71.03 (S14): "open with S02 ... decision 52" is closed: 414e177f4, test ComposedJournalTest.anUpdateChangesWhatIsOfferedAndNotWhatWasSigned.
- P73.02: the order writes `chose e4 · <question> · <option>`, the reader and docs/bindings/endings.md `chose e4 <question> · <answer>`.
161, the corrected form, elsewhere: InteractionView.kt activeTargets returns nothing when the live session is not the drawn frame, and pages ask it while they draw: Answering.kt:44 (S09, posts and comments, keeps it under `remember(frame, this)`), and through rememberAsked the first drawing in EpisodeFiles.kt:173, PictureAnswers.kt:45, HomeAnswer.kt:29. LastWord keeps a word it already has, but not a first "nothing".
SMALL
- Envelope.kt (surfaces/grounds, P72.11, built): the button that puts the envelope away scrolls with the words, so at 360 x 568 and 2.0 it lies below the edge. Back leads out. Rule 167.
HOLD: P72.20 P73.02 P73.12 P69.01 P69.07 P70.03 P70.04 P70.08 P70.13 P70.18 P71.01 P71.03 P71.06 P71.08 P71.09 P72.01 P72.03 P72.04 P72.05 P72.06 P75.15 P67.22
NEXT: P66.01 P66.02, then order.txt from P68.12.

### Lap 9 (50 pockets), joined 8b6ee347c, by reading, nothing run
FALLS (the ground)
- P61.21: stands on P61.15, which is built since P61.14 went back. In itself it holds: four worlds, one actor in one.
HOLDS ONLY AS A NUMBER
- P68.14: PlaceTiersTest writes its own copy of the picking (inModel, inPicture), because :sim cannot see the page. It proves names -> target -> hash, not what a finger does. The finger is proved in surfaces (PlaceSession, PlaceAnswerTest) and in app (PlaceWalkTest).
- P53.02: its row says 1 of 2 breaks noticed. The unnoticed one is still open: nobody writes a phone in a hand over the player's own phone without a name (WatchRows.kt, `row.way != IN_HAND`). Patch P53.02-a-phone-in-a-hand-needs-no-name (applies to joined, not run). P53.14 says which tests catch its unnoticed break; that of P61.10 (a short number alone) falls now by SharedWordsTest line 64 (₹500 alone is three signs), by reading; P53.03 (2 of 3) does not say which one it was: the row should name it. P61.11 comes in lap 10.
ROWS TO REWORD
- P55.05: its proof is "2342 tests, 5 failed, not run again, :sim did not compile". The later run bf4f2eb92 (264 of the command line green) covers PeopleTest; the row should name it.
- P54.07: the order wants a film with a place in its header and one with two lengths "refused by name" by intake.py. intake.py makes both sizes itself and takes the notes out; the compiler refuses the two (BIND_FILM_NOTES, BIND_FILM_PAIR, P54.08). Good for the player, but the row should say it.
- P61.22: "the verb of the cli is asked of S01": it is there, PrivatePages.kt:30.
SMALL
- P52.03: "nothing else in the engine names a kind": casefile/Given.kt:222 names case and cross in a set of its own, 101 and 139 use it. By the order of P72.13 right; so a right paper laid down in a hearing (exhibit, chain) is in no case file. A question for S15, not a fault of P52.03.
HOLD: all others, see draw.txt.

### Lap 10 (the last 39 pockets), joined 25d7bfdae, by reading, nothing run. ALL 221 ARE READ.
FALLS: none. P58.20 is pending-device since decision 152, its ledger row still says done.
TO MEND, SMALL
- P58.14 (S06): PictureSheet.kt, `prompt.Show()` is the last row of the scrolled sheet and nothing brings it into sight (AnswerPrompt.kt has no BringIntoViewRequester; CustodyLabel.kt:110 does it for itself).
  360 x 568, letters 2.0: the first two lines take two rows of digits, five lines are about 600 dp. He touches "Made", the line gets its frame, "Confirm" stands below the edge and nothing tells him so.
  He can scroll, so he is not stuck. Best mended once, in AnswerPrompt.Show: then every page that uses it is right. Patch P58.14-the-word-that-confirms-comes-into-sight (applies to joined, not compiled, not run).
- P57.18 (S05, only testers see it): DoorScreen.kt, without the promise the reason stands under the promise, above the code; at 360 x 568 and 2.0 that is more than a screen above the button he has just pressed (by adding up lines, not measured).
  A screen reader says it, the eye does not see it. DoorShotsTest shows 1.0 and 1.5 on a canvas of 1,400.
- P61.19 (S09): AlsoTold.kt:55 names the conversation by the written cast (ChannelComposer.kt nameOf): one more place for P52.19.
ROWS OR ORDERS TO REWORD
- P71.07: the row names QuotesTest, which left the tree with b289a6f3d; its tests stand in QuotedTest (read: all 24 pages, the line not yet seen, tonight's paper). Nobody in the app calls `quoted` before P71.20, which has no row; say so.
- P62.11: the order wants the far side later by half a millisecond, LayerMix.kt delays nothing, on purpose and with a good reason (a late copy cuts a hole into the voice on one loudspeaker). Neither order nor row says so.
- P63.33: the order names StatedFindTest, there is none; ExcerptsTest, PaperFindTest and FindViewTest hold it.
- P70.14: the wall clock hangs only with P70.20, which has no row; the order of P70.20 says it openly. The row may stay.
- P60.01: the row still names RoundCommandTest, which is in no folder (AUDIT-5:59). By script (py/rowtests.py) P60.01 and P71.07 are the only two done rows that name a test nobody has.
READ BY A STRANGER NOW: P68.07, f526c9760 and 8cc36551a, which "nobody else has read yet": right by reading. place.sh has still not run again as a whole.
HOLD ONLY AS A NUMBER: P58.03 (50 ms only warm). THIN: P59.10 (one rule broken).
HOLD: all others, see draw.txt.
NEXT: nothing to read. AUDIT-DONE.md is the page over all ten laps. Runs only when the CTO says so.

## The proof in the pause (30 December, from 20:35 UTC)
- `proof/proof.py` with its list `proof/plan.py`; table `proof.tsv`, logs `proof-logs/`, what did not run by 00:30 in `proof-did-not-run.tsv`. It first tries P75.14 as soon as nobody else builds, then waits for `/tmp/round17-android.done`, then goes through the list. Not tried before the stop line: the emulator walk ran until then.
- Go on after an end: `cd /home/user/examiner-out/proof && python3 proof.py`. It goes on where the table ends, on the heads in `proof/heads.json`. A new night: remove `heads.json`.
- How to read it: a patch that is green shows no fault, so my verdict on that pocket is wrong and is taken back. A red one counts only when the red test is the new one of the patch and CLEAN of its module is green. A break that stays green is a hole in the tests.
- After 00:41: look at 9942ba597 (decision 168) and 5db436715 (decision 161) too.


## 31 December, 01:12 to 02:02 UTC: the lines marked NO, and the first hand-ins
Every run is a line in proof/after.tsv, with its commit. A break counts only when it was compiled.

Falls: P57.20 for three sentences in English at 360 x 568 and letters 2.0 (longer text: probe not run) | P65.03, P65.17 to .19 | P71.05 (KeptNameTest, ExamSessionTest, ViewStateTest notice it) |
P52.13 (green in 1,824 tests, by reading that case cannot arise on a phone).
No fault, but nobody notices the break without my test: P53.02 (S03), P65.08/.09, P65.13, P75.14 (S11).
Stands: P65.14 (S11, red twice: a deadline before the first window, an order of three that ends with no option) | P58.14 in Hindi (S06 mended it, SmallSheetTest is the test to keep) |
P58.03 cold and alone 47 to 55 ms against 50 (S06) | P69.08 the walk may be compared with itself (S13) | P73.19 two points (S15).
Mended by the crews with my test: P65.04 (S11), P72.09 (S15; its hand-in is not judged by me).

Hand-ins
P58.12 eba669bb8: accept, 2,000 pictures on a phone pending. Two breaks noticed by PhotoRowsTest and VisitTest, a third did not compile.
P70.06 cdcc2c607: the yes stands. P70RoadsTest and P70ErrandTest of `:app` (Robolectric, no phone), 9 green, afterThreeMissesEveryWordCanBeReached among them; 152 in the engine green before the breaks.
  X2 the floor that is his counts as an interruption: TenderTest.whoeverHasTheFloorIsNotInterrupted. X3 no answer for empty hands: RoomWayOutTest, two tests.
  X1 a paper that he has tried still counts as one that fits: GREEN, nobody notices it. Not a dead end: a paper that moves nobody counts as a miss, so the list comes after his misses.
  P70.06.patch is the test for it. It has NOT been compiled or run (proof/s14b.py does both).
P69.13 8d771fa37: 32 green; X1 FairMediaTest.aQuestionThatMayStayOpenHasToBeFairToo; X2 CartStoryTest and FairMediaTest, three tests. X3 not run. Not asked: whether S13 has mended the five that S04 found.
P60.02 124a9165d: 12 green, no break run. No verdict.
Read, nothing run, no complaint by reading: P53.15 9d0d9817d, P53.17 bea5e73cd, P61.14 1d2da8538, and the roots 9942ba597 (168) and 5db436715 (161).

Not run, because Gradle rests on this computer since 02:00 UTC. One command each in proof/, `python3 <name>.py`; a step that has its line in after.tsv is skipped. `python3 queue.py` takes them in the order of queue.txt.
pure: s14b (P70.06) | s05 (P60.02, three) | s03 (P61.14, three) | s13 (P69.13, X3) | s11 (P65.01 .05 .07 .16, P75.03 .18 pure; P65.17 .18 .19 Android)
Android: first (P54.12 and P70.18 wider, probes P57.20 and P58.14, P65.02 mended) | s03typing (P53.15, P53.17) | s03chat (P53.18)
Not looked at: P57.06 .10 .11 .23, P54.17, P52.12, P52.18, P55.01, P55.08, P51.06 to .17; p59, p62, p63 and p64 are not played.

## 31 December, 02:03 to 02:09 UTC: P51.22, P55.01, P55.08, read only, on 42c496d6a (origin/book3/s01)
Nothing was compiled or run, neither the code nor the four tests in the two patches. Both patches are made against 42c496d6a, not against joined.
P51.22 falls. FairPlay.kt:162-166 compares with Fold.normalize, which drops vowel signs and full stops. The phone compares with asItStands (ResolveTool.kt bubblesOf, Body.kt:74).
  So an early message that the phone would refuse counts as the answer, and a release passes. P51.22-words-as-the-phone-takes-them.patch
P55.01 falls on its --replace road, in two places:
  a) A chapter that is gone from the title and comes back in another version (allowed by RenamedInTitleTest) has no old lines: MoveIn.kt:225 makes no NewVersion, so nobody asks where the bindings went.
  b) Bound.kt:19 and :72 look for an answer in the whole chapter, the compiler only in its own question (InteractionBinding.kt, options). NewVersion.kt:69 wants all of these lines gone.
     One "No" that stayed in another question hides that this "No" is another answer now. That code is P55.02.
P55.08 falls through Question.kt:66-69 (P55.06, done): the mark counts among the open doubts, not among the lines. When the first of two lines alike is mended, the second one takes over its mark
  and its answer. With "meant" on STORY_ANSWER_ABSENT the first line of the page then says "It can be played tonight" (Moved.kt:15, MovePage.kt:65-70).
  P55.01-02-06-bindings-and-answers-that-go-over.patch holds the tests for these three.
Holds by reading: Exchange (power cut, second program, change meanwhile), the seal and its renamed files, ChapterFiles, changed and deleted messages (ChangedAnswerTest).
Not read: the save after a new version beyond Diff.compare being called, Skeleton.kt, SocialFairPlay.kt.
