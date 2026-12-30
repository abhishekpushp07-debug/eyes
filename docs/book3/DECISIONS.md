# Decisions after the contract

Newest at the bottom. The contract stands; a line here wins over it.

1. **One build without Android: `tools/book3/p.sh` of S02.** It uses the repository's own plugins, so detekt, ktlint, purity and genericity
   run too. S10 takes its `pure.sh` and `tools/book3/pure/*` out again (same folder, two shapes) and gives S02 what is better in it.
2. **S10 owns `engine/director/**`** except `Attention` and `Revealed*` (S02), and the span limits in `PacingProfile`. Save 3 takes
   `DirectorSnapshot.clocks: ClockSnapshot?` and `ViewState.Player.callsThrough: Int?`. S02 writes the fields, S10 the type.
3. **Live room**: one component. S09 draws it in `:apps:social`, S10 runs its clock and its end, S04 gives the picture. No `:apps:stream`.
4. **A pin may keep a part of a thing**: `SavePin`, `DropPin` and `PlayerPin` get `part: Target? = null`, never encoded when null, inside save 3.
   This is a field and not a new input, so decision 1 of the contract holds. S02 writes it, S04, S06 and S09 use it.
5. **`HistoryItem.op: Int?`** so that yesterday's posts and papers keep their row. S02.
6. **Message set for later**: `SayMeta.sendsItself`, written by S09 in `SayMeta` and `OpsSend.kt`. S02 keeps out of these two files until it is joined.
7. **Looks into somebody's phone (S06)** live in `ViewState.Player.looks` as asked, `Intent.Look` included. They are what the player saw, not a fact
   of the story: no flag, no condition and no right answer may depend on them. A later scene may quote them. The robot ignores them.
8. **Save 3 fields known so far**, for S02 to add in one commit: `clocks`, `callsThrough`, `looks`, `watched: Set<String>`, `reelAt: Int?`, `part`, row
   pins, phone last looked at. Whoever needs one more says so in the hand page before S02 closes the format; after that it waits for save 4.
9. **A type file goes to the join as soon as its test is green**, before its phase's work order is finished. Do not wait for a full phase.

Second round, 29 December, 05:55 UTC.

10. **One Android-free build with the real settings**: `p.sh` calls `STUDIO_PURE=1 g.sh`, as S11 proposes. `tools/book3/pure/` goes when that runs.
    One lint: S12's `lint.sh`, because it also reads Android files. S11 joins that one; S08's, S05's `lane.sh` and S06's `k.sh` are not joined.
11. **Genericity is not loosened.** The 46 grammar words leave `allow.txt` again. The check lets exactly those words through only in
    `words/P*Words.kt`, and even there it still refuses every word that comes from a `title.toml` or `cast.toml`. S11.
12. **`SetOf(items, enough = items.size)`** matches in any order and refuses anything that was not declared. One type serves S07, S12, S13, S15.
    `Grounds(legs, lacking)` is taken from S15 as written there.
13. **`Moment(clip, frame, within = 0)`**: one target for film and sound, the tolerance belongs to the declared one. A frame of sound is 20 ms.
14. **S06 reads decision 7 correctly**: looks change nothing; a spent purse of minutes reaches the story only as Book 1's `Input.Timeout`.
15. **Cases (S15)**: go on with your own assumptions: two to six papers, alternatives inside one ground, the conclusion optional, the seal opens anywhere.
    A ground that is missing gets its own reply when the writer gave one, a plain one otherwise. Endings read flags and settled choices, never
    meters, because the compiler must prove them; keep room for a meter band in the table. Real numbers come from S01's needs table, not from the
    writer's branches.
16. **Marks**: `built` is allowed and means "its checks ran green, no second agent has confirmed it yet". It never counts as finished.
    `pending-check` becomes `built`. A crew with more than five `built` stops building and checks.
17. **S01 and S02 publish in slices.** Twelve crews stand still at your seam. A slice that compiles and keeps the old tests green is pushed the
    minute it is green, even when the next slice is still open.

Third round, 29 December, 06:05 UTC.

18. **Torn and folded sheets (S07) are built flat**, with panels that turn in perspective, as S07 proposes. This replaces the second sentence of decision 6
    in the contract: a sharp tear at every zoom, no model file for each paper, one road for a screen reader.
19. **S14's `look.sh` is for everybody**: it type-checks and draws the real Compose sources without Google's site. A screen seen that way is still
    `pending-build` until the real Android build has compiled it. S11 joins the tool early.
20. **S06 mounts S09's search strip** (`find/` in `:apps:files`) over a paper. S09 writes the folder, S06 the one line that shows it.

Fourth round, 29 December, 06:25 UTC.

21. **S12 owns `calls/` in `:apps:files`**, as S09 owns `find/`. S06 applies the patch to `EpisodeFiles.kt` that shows it.
22. **The same rule for everybody from now on**: a crew may add one folder of its own, named after its subject, inside another crew's Android module.
    It tells the owner of the module, and the owner writes the one line that shows it. No question to me is needed. Files that already exist stay with their owner.
23. **`done` stands only on `done`.** A pocket whose foundation is still `built` stays `built`. A pocket whose check names no test file cannot be `done`.
24. **The foundation joins only repaired.** S02 found seven defects in its own first half, one of which let a wrong answer count as right. 0ca003411 is good
    to write types against; what joins is the repaired commit that S02 names. My earlier word to join 0ca003411 is withdrawn.
25. **A time limit is measured alone, never raised.** `PackBudgetTest` runs once more on a quiet computer; the limit of 15 ms stays.
26. **dl.google.com is open, the Android platform is 37.2.** `machine.sh` on `book3/joined` installs it. `pending-build` is no longer a resting place: whoever has
    such a row gives it its real check next. The whole joined app compiled at 6a03d2e3a but for one missing import in `Gallery.kt`.

Fifth round, 29 December, 06:50 UTC. Two independent readers went through all work orders, one as the player, one as a cheap phone. Their points are decided here.

27. **Check in batches.** 97 pockets are `built`, 20 `done`: checking is now the slowest step. One agent who built none of them takes all `built` pockets of the
    crew into one checkout, breaks one rule for each pocket, and runs the named tests once: every one must turn red. Then he puts the lines back and runs once
    more: all green. Two runs for ten pockets instead of thirty. A break that stays green is a missing test: write it. Over five `built`, checking comes first.
28. **The player's twelve sentences** are in `PLAYER.md` and accepted. S03, S04, S06, S08, S10, S11, S12, S13 and S15 copy theirs into their work orders.
29. **One name for a film**, the one S01 has built and tested: `assets/clip/e<N>/<name>.mp4` and `<name>.large.mp4`; poster and strip lie as pictures under
    `assets/img/e<N>/`. S04 changes `intake.py`, S13 its weights and samples. S01 makes a file under `assets/` that fits no road an error with its path, never silence.
    One shared test takes a drawn film through intake, compiler and media gate.
30. **One table of sizes**, `MediaLimits.kt` (S13); S01's `AssetLimits` and P75.06 read it. The law is the season: everything that is installed weighs at most 8 MiB an
    episode on average, over is an error. One episode alone may reach 16 MiB, its small films 8. Large films are never in the installation: they are weighed apart,
    and a release refuses them until a way to deliver them exists.
31. **Films and recordings lie uncompressed in the app.** They are stored under a digest without an ending, so a rule for `.mp4` does nothing. S11 turns compression off
    for all title assets and adds a release check that reads the archive entry of one clip and one recording.
32. **A sealed file is opened in pieces.** S05 makes version 2 of `SealedPack` now, before any tester build exists: pieces of 64 KiB, each with its own tag, the number of
    the piece and the mark of the last one authenticated (the known STREAM construction over AES-GCM), and a reader that opens at a place in the middle. Test: 100 KB
    from the middle of 24 MiB with less than 1 MiB of memory; a swapped, missing or cut piece is refused. P57.02 goes back to `built`. S04 tests its films sealed too.
33. **Help for S02.** S13 takes P52.19 and P52.20 as soon as its check round is through; S02 writes three lines for each about what is fixed. P52.21, the keypad phone, comes
    last of all: the first season has none.
34. **Every pocket names its test file**, whole path, in the form of `POCKET.md`. Phases 51, 52, 54 and 56 lack it almost everywhere. S01, S02 and S04 mend their orders before
    building on. S11 lets `pockets.py --check` fail on a phase with a JVM or SIM check without a file, and runs it at every join.
35. **Phase 75 reads, it does not walk again.** It takes the JSON of the owners: missing files (S04), weights and plain form (S13), endings (S15). The pockets freed by that take the
    limits of P75.07, which come now and not at the end: memory, decoders and battery for each new screen on a phone with 4 GB.
36. **One voice at a time has one owner**: S04's `TitleSound.lease`. S10 gives up `VoicePath`; S04 adds that a film or a note never silences a call, with a test.
    **One search in a paper**: S09's `Finds` and its strip. S06 keeps from P58.21 the test with 2,000 messages.
37. **The pack budget is measured on a full title.** S01 puts the fixture `big` into `PackBudgetTest` with every table that is joined and prints the bytes of each.
38. **S06 publishes the harness of Phase 66 first**, as a type with one fixture, so that S13 builds none of its own for P69.12.
39. **S15's repair of `p.sh` is on joined.** After every join one small test runs through `p.sh` and `g.sh` in a fresh checkout before the push.
40. **An episode carries only what it or an earlier one can show** (found by S05, seen in `LoweringPack.kt`: every pack holds the pins of the whole season). S01 changes
    it at the source, with a test on a title of three episodes: the pack of the first holds no word of a later pin. This changes the bytes of existing packs once, on
    purpose; saves and replays of existing titles must still open. The same question goes to every new table of Book 3: a table of a title may not carry words of an
    episode that is not open yet. Until then `studioc seal` goes on emptying them for testers.

Sixth round, 29 December, 07:00 UTC.

41. **`AUDIT-1.md` holds what independent readers broke**, by crew. The serious points are mended before new pockets, each with a test that was red first. P70.02, P70.03,
    P68.02, P68.03, P68.09 and P68.12 go back to `built` until then. P51.04, P62.03, P70.01, P71.01, P71.02 and P52.01 are confirmed by it.
42. **Marked words are compared as they stand.** The fold for typed search drops vowel signs, so पिता and पति counted as the same word, and ₹500 as $500. Words the player
    marks on the screen are compared with their marks and symbols; only capital letters and spaces are levelled. This is serious, whatever the audit calls it. Every
    crew that compares story words tests one pair in Devanagari.
43. **A right answer is stored by its option and its place in it**, never by a number that counts across options, so that an ordinary text update cannot change an old answer.
    P52.06 stays out of the join until this is in, because save format 3 would freeze it. A finished save may carry the new form; an old one must open.

Seventh round, 29 December, 07:05 UTC.

44. **Save format 3 may join as a draft** (changes the third sentence of 43): S01, S03 and others already stand on it, and holding it back would hold them back. It is a draft
    until S02 has put the answer in its new form and says so on its page; until then no build with it goes to a tester, and it may still change without a step for older
    saves. Saves of format 1 and 2 must open the whole time.
45. **The time limits of `PackBudgetTest` and `SearchBudgetTest` count the time of their own thread**, as S02 proposes. The limits stay where they are. Once at every gate the
    old wall clock is measured too, alone, with `quiet.sh`. S11 makes the change.

Eighth round, 29 December, 07:20 UTC.

46. **P67.14, option A**: a silence is named by both its ends, and a declared lane of null means any lane. The bracket of P67.10 comes to rest on the ends by itself, so nobody
    needs a steady hand for it. The list of last resort finds the messages of a timeline question too.
47. **P74.01, option A**: when the story hands over a clue that still lies there to be picked up, it closes the offer and gives it. A player who overlooked it is not left with a
    proof that stays shut. No title of today does this, so no pack, hash or save may change: prove that with the four titles.
48. **S12 makes both changes itself** in S02's files, as two commits of its own on top of S02's next hash; S02 reads them. S02 has enough to carry.
49. **The CTO lends readers.** Independent readers check, from 07:20 on, the `built` pockets of S07 (Phase 59), S09, S10, S11 and S01. These crews go on building and send no
    second agent to the same pockets. The result stands in `AUDIT-2.md`: a pocket it confirms may be marked `done` with "confirmed by AUDIT-2", if what it stands on is `done`.

Ninth round, 29 December, 07:46 UTC.

50. **The clock may go back over midnight at a change of phone** (S02's question; changes "inside the same day" in P52.11 and in the contract). One night told on two phones is the
    reason to have two phones. All other limits stay: only at a change of phone, once for each change, at most 600 minutes, and only when the writer's note says it is the same
    night again. The date goes back with the hour, on the lock screen, over the day lines of a chat and in every "today" and "yesterday". What the first phone showed after that
    minute is not shown on the second before its time has come, and no countdown is measured on the clock of the story. One test tells a night 00:20 on hers, 23:55 on his, 00:30 on hers.
51. **On the camera wall the time stands beside the name on every lane**, in the size of the name, and leaves the small pictures. It never appears only where one clock differs:
    that would give the answer away (S04).

Tenth round, 29 December, 08:05 UTC. `AUDIT-2.md` is new: what the CTO's readers found in the built pockets of S01 and S02, others follow.

52. **What was accepted once is never judged again.** The journal of an evening is history: when it is played back, nothing in it is tested against words, limits or options that an
    update has changed. An update may change what stands on the screen, it may never begin an episode again, empty a finished chat or move an answer to another option.
    *Corrected 08:22, the first version would have done harm:* on replay a kept part stays **exactly as it was recorded, part included, unchecked**; it is not turned into a whole
    row, or what he drops or keeps later no longer finds it. Only the screen shows the whole row when the part no longer fits. Live input is refused in `SessionActor`, before
    `applyRecorded`, and not in `Vm.apply`, which the real game does not use. A right answer is stored as option and place only, never with what he gave beside it. Old raw journals
    must still open. This settles S02/1 and S02/2. Until both are mended save format 3 is a draft again (44).
53. **What a save keeps is named, not counted**: a file, a conversation, a phone or a paper by its name or the hash of its name, never by its place in a list (S02/4). S02 changes
    `ReplayCodes`, S15 brings its `LAID` row along. One test for all of them: put one more in front, below a running and below a finished episode.
54. **Decision 42 holds for a whole message too** (S14's find: पिता and पति both become पत). S02 takes both lines in one commit: `PhoneTargets.kt` packs the message as it stands, as a
    guest in S01's file, and `Targets.kt` compares with `asItStands()`. No comparison for older packs is kept: packs are built together with the app. The packs of the titles change
    their bytes this once; the commit names which lines, and a running save of each title is opened before and after, because `StructureHash` does not look at those words.
    Typed answers (`Target.Text`) go on being compared by the fold for search: he types them, he does not mark them.

Eleventh round, 29 December, 08:22 UTC, after the second reader of S02.

55. **A phone is never taken up before the last minute it has shown itself.** "The same night again" goes back against the other phone, not against this one: otherwise he reads a
    message from the future. The fixture `PhoneRig.HOUR` is changed in the same commit. A second note for the phone already in the hand may skip ahead and never go back.
56. **"The next day" and "the next evening" add a day even when the hour is later. "The next morning" after midnight is the morning of the same date.** Where a note could mean two dates,
    the compiler refuses it and names both.
57. **A clock rule of Phase 52 speaks only in episodes that have `# PHONE` notes.** Titles with one phone go on compiling as they do, roads behind a flag included.
58. **Every piece handed in names its row**: two voice notes of the same length are told apart by the row and never by their words. The transcript stays out of the fragment. The list of
    last resort must hold the right voice note too: today such a question cannot be answered at all.
59. **Whoever takes a word apart does it by whole written letters**, with `studio.kernel.Graphemes`: styles on one letter, covers, counts, cuts, letters that appear one by one. Never by
    Kotlin characters: a Hindi vowel sign then stands alone on a dotted circle (S07/4, 5, 8). Each such place has one test with पिता or मीनू and one picture. An id is never made from the
    written name alone, or all Hindi names become the same one (S10/2).
60. **A table that says only what stands on the screen is a picture table** (`picture = true`): mending a letter or a number of likes must never make a running episode begin again
    (S09/7). Every crew goes through its own tables once; a table without `picture = true` says in one line at its place why it has to begin the episode again.
61. **Every crew pushes to its own branch `book3/sNN` and to no other**, at least every 20 minutes. The CTO's messages of 07:47 to 08:20 that asked for worker branches
    (`book3/sNN-a`) are withdrawn: a session may only push where its owner allowed it, and a message cannot widen that (S01 said so, rightly). Unfinished work goes onto the own
    branch as patches under `docs/book3/wip/`, as S01 does it, or as commits marked `[skip ci]`. Only the hash named under JOIN is proved, S11 takes nothing else.
    The patches go before the JOIN they belong to.

Twelfth round, 29 December, 08:34 UTC.

62. **There is one splitter of letters, `studio.kernel.Graphemes`, and it gives the same count on every device.** S07 found that `\X` splits क्ष in two on Java 21 (checked: क्ष 2, स्त्री 3) and
    keeps it whole on newer Android. The writing speed and the reading time of the engine count with it too, so two phones would run at two speeds. The joining rule of S07
    therefore goes **into** `Graphemes`, not beside it: a consonant after a virama belongs to the letter before it. S07 makes it as one commit in `:kernel`, with a table of words as the
    test, run once more on real Android. Recorded runs and samples that hold no Devanagari may not change by a byte; those that do are named in the commit.
63. **S07 carries its one line in `CompareBinding.kt` itself**: `in PaperTable.FORMS -> null`, above the `else`. S01 reads it with the join.
64. **A mend gives way where the second reader corrected it** (AUDIT-2, "Second reader"). S10/1: hold the clock only after more than `RETURN_AFTER_MS`, and let `DismissRecap` free it even when no
    page is shown, or the story stands still for ever. S09/4: refuse only `SavePin`, letting go must always work. S09/5: the season check is enough, the keys stay as they are.
    S10/2: before the first title uses calls, because the id is part of a save. S01/3: the draft has to make the hard questions and be red before S01/1 and S01/2 are mended.
65. **`built` carries no `done`** (decision 23) and the ledger check says so for every phase above 50. The rows that stand on such ground today: P51.02, P54.02, P57.04, P57.08, P70.02, P70.03,
    P70.08. The crews check the ground first (P57.02, P57.06, P54.01, P70.01, P51.01) and only set the rows back if it does not hold. S11 switches the check on when these are through.
66. **Each crew mends its own work orders for the index**: `python3 tools/book3/pockets.py` names 156 faults, mostly a check that names no test file by its whole path. After that S11 writes
    `docs/book3/pockets.json`, reads `phase-63-forms.md` too, and the ledger check is worth something.
67. **`sim/.../ThroughEpisode.kt` belongs to P69.11 (S13)**, where it stands with its test since 50681913d. P60.02 (S05) extends it and depends on it: what S13 has says in words why a season is
    not finished; S05 adds the contract of its order beside it in the same file (`ThroughEpisode`, `EpisodeThrough`, the seasons in and out, the seed of the one that stood still) and
    does not write a second search for unseen passages and ungiven answers.

Thirteenth round, 29 December, 08:52 UTC.

68. **`films` and `walls` are picture tables** (corrected 09:05 after S13 had tried it). `Films.kt:154` and `Walls.kt:112` are done in S13's 356ebd677. The third place, `FilmRows.kt:19`, stands only on
    S04's branch: S04 sets `picture = true` there with the next join, or its rows land in the other half of the pack. An update that brings or mends a film restarts nobody. A right
    frame that moves does not restart anybody either: `StructureHash` counts pins, flags and results of an option, never frames, and that stays so. An answer given before is safe
    because the journal keeps the option (decision 52, S02); S13 adds that test when the journal is joined. Until then a frame is judged again on replay, so no such update goes out.
69. **A finished case keeps the papers he laid, behind the option** (S15's question on 52). The option alone decides; the papers are only shown, in the case file, in the opened envelope and in
    the recap, and are never judged again. One that is gone is left out. The row stays as in 65984c3c2, with one point open: a message is kept as chat and `seq`, and a `seq` counts. A line put in
    front of it in the same chat must not make it show another man's sentence: name it the way S02 names a message, or show by a test that such an update begins the episode again.
70. Accepted for good, so they leave the hand pages: a second "online" faster than 240 ms comes and stays its four seconds (S03); only a right code is free, a wrong one the writer has an answer
    for costs its minutes (S06).

Fourteenth round, 29 December, 09:15 UTC. The whole plan was compared once more with what Book 3 owes; two pages come out of it: `HOLES.md` (small things by crew) and `BOOK2.md` (where Book 2
and we would not fit).

71. **The story in another language is Book 2's work** (P42.02 to .04, .13: keys, tables in the pack, the change in the middle of a sentence, the choice). No crew of ours builds it, and no proposal
    for it is on Book 2's branches yet. Our tests that switch the language (P56.18, P60.10, P66.12, P72.24) stay `pending-build` with the note "P42". What we do now, because it is cheap: an answer is
    option and place, never words; every text the player reads in a table of ours is marked as such, so that no key is forgotten (S01 the mark and the test, each crew its own fields).
72. **Pack and save numbers.** Pack minor 2 is ours and holds the four reading forms; 3 is reserved for text tables, 4 for the body of a video message. `EpisodeResult` gets one optional field for
    `SeasonFacts` in the sealed shape of Book 2 before save format 3 is closed (S02, S15 writes the type). Lineage, last writer and rehearsal are not put in on suspicion: the ADR says that they are
    format 4. Marked words stay compared as they stand (42, 54): against Book 2's folding, on purpose.
73. **Section 7 of CONTRACT.md is filled now**: each crew sends S11 one line for each type that Book 2 has under the same name: type, pocket, commit, "keep ours" or "replace", why. Start from
    `BOOK2.md`. S11 puts the lines together with round nine.
74. **Cheap agreements before anybody writes with them.** S10: the key of the clock choice is `clockTiming` with Book 2's three names; the binding of a call also takes `present`, `from`, `role`.
    S09: viewers and reactions of a live broadcast are counted by the compiler, never read out of English words while playing. S04: `clip(id)`, `within`, `from`, `to` are second spellings, and a
    moment on a film without its row is refused. S13: the sizes are Book 2's: 12,000,000 bytes for an episode without films, 8,000,000 on average, 8,000,000 for its small films, 24,000,000 for its
    large ones. One table, `MediaLimits.kt`; the season's gate reads it and warns at 80 percent.
75. **The release gate must be able to say no and to say yes.** Today it can do neither: an old report stays valid after the engine has changed, any count above zero passes as "seen", and nobody writes
    the three reports it waits for. S11: the engine's commit stands in every report and form, and "seen" is compared with the number of files in `index.json`. As P75.02 of `phase-75.md` says:
    S04 writes `missing.json` (`studioc missing --json`), S13 `media.json`, S15 `endings.json`; each puts it as a done-when into an order of its own. Beside that three new lines wait for people: three first-time players, a reader for each language, memory and battery over the season.
76. A live room stands still while the app is in the background, on purpose: whoever is called away loses nothing.

Fifteenth round, 29 December, 09:25 UTC.

77. S09 puts its four lines for a message set for later (P63.27) into `StoryTables.kt` and `Lowering.kt` itself, at its next join; S01 is told and says no only with a reason. One test compiles
    a small title with such a message from the text to the pack, and one shows that every other title comes out byte for byte as before.
78. `watch` and `ledger` as picture tables (S03, 0d3497c15): right, on the condition of 68. `VisibleToolOptions.visibleInput` lets an answer to `leak` through only if `frame.leak()` holds it, and that
    reads the ledger. So a mended row restarts nobody any more, but an answer already given may be refused on replay until S02's next journal is joined. S03 adds the test: answer given, row
    changed, save opened, the answer stands; the same for the way chosen under `channel`. No update with a changed row goes out before that.

Sixteenth round, 29 December, 09:45 UTC.

79. **The ceiling of 120 public engine types stays** (ADR-3051: one public object for each phase, its results nested, everything else internal). It holds if everybody keeps to that: S08's next hash puts
    `Clarity` and `Mix` into `Bench` and frees two; S13 nests `Slip` in `Places`; S06 makes `CustodyLine` internal or nests it; S14 has two (`SittingReader`, `Tender`) where one is meant.
    `CallLog` is the one object of Phase 64 and stays: S10 does nothing more for the number. If S11 joins S10 before S08, the number goes to 121 for that one round, with a line in ADR-3051, and
    back to 120 with S08.
80. AUDIT-3 now holds all five crews. Nine more pockets are confirmed: P62.01, 02, 03, 11 · P67.02, 06, 21 · P72.08, 23. A second reader looks at the serious points now.

Seventeenth round, 29 December, 09:50 UTC. The second reader of AUDIT-3 is through: all 15 serious points stand, 9 of the mends are corrected there. **His word counts.**

81. **A finished evening stays when an update renames or removes a flag** (S15/1, follows 52). `EpisodeResult.tells` compares only those old flags that some option or operation of the new pack can still
    set; a flag the script no longer knows proves nothing. S02 changes it in the hash that closes save format 3, S15 gives the red test from p72 (one flag renamed: every row, day and exhibit
    stays). Two tests that expect the opposite change on purpose: `less` in ChaptersTest, `ELSEWHERE` in HistoryTest. One case still leaves the evening out: a flag that has moved to
    another option. That is wanted, since his answer would then stand for something he never said.
82. **`Slug` is not touched** (S12/3): its ids stand in saves. Whoever makes an id from a written name compares the written names and reports the second one that gets a taken id, with both lines:
    `BookNames` and `Narration`.

83. S07 carries its 15 lines in `Placeholders.kt` and `FilesReader.kt` itself: a picture that only `files.toml` names must reach the pack, or the page in Files is a title over nothing (found by the walk
    P59.24). With its test that was red, and with the proof that every title without such a file comes out byte for byte as before. S01 is told. The rule behind 63, 77 and 83: **a crew may carry a small
    line into S01's compiler itself** if it blocks its own pocket, S01 is told, the test was red before, and the other titles keep their bytes. More than about twenty lines goes to S01 as a patch.

Eighteenth round, 29 December, 10:00 UTC.

78 is met: `MendedRowTest` (S03) answers `channel` and `leak`, takes the whole table out of the pack, opens the save at every stop, and the world is the same. A replay asks the question itself and never the page
that offered the answer, so a mended row of `watch` or `ledger` may go out without waiting for S02.

84. **A pack says the number of what it needs.** `requiredMinor` looks at the lines too: a pack that holds a message set for later says minor 2, or an older reader sends it at once and nobody hears of it (S09
    adds it with its hook, 77). An edit makes no noise (4): S09 changes `Attention.alertsFor`, S02 has agreed. The 10 ms of `HistoryTest` are measured as 45 says, not by the wall clock (S15).

Nineteenth round, 29 December, 10:15 UTC.

85. **What a finger can press must not silence what lies under it** (found by S03, d357abb42): a row that lies wholly under something pressable is not read by TalkBack, and the semantics tree does not show
    it. `View.readAloud()` in `:ui:testkit` says what the phone's own reader finds. As soon as it is in `joined`, every crew with a screen puts one line with it into its screen test and mends what falls
    out. It belongs to the gate of each phase.
86. **The story's clock never runs back in silence** (S07, P59.24): a line after `% IF … % END` without a minute of its own takes the time from before the branch, so 22:41 follows 22:55 on one road. The
    compiler warns at that line and names the road; it does not change the minute, or titles that are finished would change their bytes. The writer puts the minute in. S01.
87. **Corrects 72: the facts of a season stand in `Carry`, not in `EpisodeResult`** (found by S15, measured with SaveFuzzTest; read in the code: `World.start` takes nothing from the evening before but its
    `Carry`, and a running evening saves only that). `val facts: SeasonFacts? = null` is the last field of `Carry`, never written while it is null, and `WorldHash` counts it only when it is there, so old saves and
    old hashes stay byte for byte. The type stays as S02 has it, with `phones`. It goes into the same hash that closes save format 3; everything else in that hash stays.

Twenty-second round, 29 December, 11:00 UTC.

88. **A picture does not prove a number, a name or a word** (found by S04, checked in `Shot.kt`): one pixel in a thousand may differ, and "22:20" turned into "22:00" is less than that. Whatever a screen says in digits or
    words that matter is asserted as text beside the picture. The limit of the picture stays. Whoever has a clock, a score, a page number or a count on a page looks through its tests once.
89. **The gate before a release compares with the version that is out** (S14): `studioc diff` against the last published pack, and an update that changes a signed page, an answer or an evening somebody has finished is a no
    until somebody writes down why. With no version out it says "first release" and not "passed". S11, P75; the older pack is a file the gate is given, never one it looks for.
90. **A phone in the hand wears its own face**: wallpaper, colours, grid and dock come from `profileInHand()`. S06 draws them in `InstalledDesktop`, `SurfaceDrawing` and the theme and tells S02, who has no hand free. A title
    with one phone keeps its pictures.
91. **Decision 30 stands, and S04 puts it into `TitleDirectory.kt` itself** (83): a `.large.mp4` never goes into the installed title. A film that has only a large one is named by the compiler.

At the pause, 29 December, 11:15 UTC.

92. **Films are weighed apart, everywhere.** S13 reads 74 rightly: `episode_bytes_N` is what one episode installs without its films (12,000,000), `films_small_bytes_N` (8,000,000) and `films_large_bytes_N`
    (24,000,000) stand beside it. S11 changes `season.toml` and `season_limits.py`, which add them up today. The season's average of 8,000,000 is without films too.

Twenty-third round, 30 December, 01:50 IST (29 December, 20:20 UTC). New CTO session. The 175-phase roadmap was held against the code (`ROADMAP-175.md`); I opened the empty wirings myself.

93. **Our pocket numbers stay.** The roadmap uses P51.01 to P75.25 for other work of the same phases. Ledger, commits, orders and tests keep our numbers; `roadmap/map.csv` says where each roadmap row lies in our work. A gap
    from `roadmap/sNN.md` becomes one more done-when in the pocket it names, never a new pocket. Of two demands the stronger one for the player holds, whichever plan it comes from; limits are never loosened to close a row.
94. **What a player cannot reach is not built.** P65, P67, P70, P71 and P73 have an empty `PhaseWiring` on every branch, though most of their pieces are green. From now on a pocket with something to see or hear is `done` only if a test
    opens it through the mounted app (`:app`, the phase's wiring, a fixture title). S11, S12, S14 and S15 mount their phase as their first new pocket after the green join, before any further piece; S04 likewise the opening film
    and the keep buttons, S03 the page for an app of kind `external`. Rows already `done` stay; the walk of the phase proves them.
95. **Where we do otherwise on purpose**, and what it costs us: no large name at a change of phone (R P52.05; the five readers of P52.24 decide, if one errs a small owner line comes) · a cut picture asks the writer again
    (R P51.17; offer the converted place) · dimmed words stay and are spoken before "not read" (R P53.14) · no sums from fewer than five players (R P57.16) · every bar of both copies can be touched (R P59.22) · a live room stands
    still while the real app is away (R P63.19, P64.19; decision 76) · model, rounds and stills all ship (R P68.13, .14) · no counter of the space left, the reader says how many words stand (R P71.10) · 12 MB and 8 MB stay
    against 25 and 35 (R P75.09). **Given up:** R P54.08 is right. A weak phone (LOW) gets no decoder for a wall until a phone has measured its memory; stills give the same answers. S04 changes the row in `FilmNumbersTest`.
96. **One table of open needs, one rule.** S01 owns `book/needs.toml` with reason and name, and the check that holds an episode back while one is open. S06 (P66.18) and S13 (P69.05) throw their own tables away and read it.
97. **The three reports of the season's gate have owners** (after 75 and G42): S15 `endings.json` with the engine's commit in it, S13 the command that writes `media.json`, S05 `through.json` for the round (`7eea90a1a`, compile it first).
    A gate that can never say yes is as useless as one that never says no: each of the three lands with one title that passes and one that fails.
98. **All pictures of one person in the order of a road** (G16, G18, G20; R P56.02, P73.05, P74.09) had no owner. S04 builds one page for all three, from the packs, with S12 giving the roads to each ending.
99. **A road on which a question cannot be answered is an error in a release** and stays a warning in a draft, unless the writer marks the line as meant (R P51.21, .22). More flags than the check can follow is said as
    "not checked", never passed over in silence (R P74.23). S01.

Twenty-fourth round, 30 December, 02:15 IST (29 December, 20:45 UTC). First round of the new crews; all fifteen are at work.

100. **What he held last evening is still in his hands today** (S03, measured on p61; S02 agrees). A file that opened at a line or with a pin stays in the directory in every later episode, worked out from the finished evenings
    (`archive.episodes`), nothing new in the save, and only where a gate names an earlier episode. S03 builds it in S02's `SessionFileIndex.kt` and `RevealedFiles.start`, S02 reads it.
101. **Extends 83: nobody waits for an owner who holds up the others.** A finished, tested patch into S02's files is carried by the crew that wrote it, also over twenty lines, when S02 has not taken it by the second join after
    it was named; S02 reads it on the branch. First case: `s07-open-file.patch` (G31), S07 carries it right after the green join.
102. **A proof of roads asks the engine's own rule.** `Execution.timeout` takes the option named by `onTimeout` with or without a `deadline`: an examined phone whose time is over does the same (S06, `ExamCheck.lonely` lets only
    these through). `EpisodeWalk.answers` in 57b42f3fc knows only the deadline, and the first line of its test holds the wrong side. S15: `late` is the named option whenever it is named; red first, with an examined phone.
103. **An `action` whose options name nothing that can be touched** is refused in a release and warned of in a draft (S06 found four in the fixture `big`; same rule as 99). S01.
104. `season_reports.py --engine` is the one place for the engine's digest (S15's question). S15 writes one helper in `Commands.kt` after the green join, S04 and S13 call it.
105. **The touch audit measures a row that a list's edge cuts by its full size** (S03; `A11yAuditTest` was never green, 9 of its 48 findings are such rows). Only if the edge of the scrolling container itself cuts it, the container can
    still scroll far enough to show it whole, and the whole is 48 dp or more on both sides. Covered by a bar, cut at the end of the list, or really too small: red as before. The report counts these rows. 48 dp stays.
106. **Roadmap V2 is the authority for the design** (owner, 30 December; branch `roadmap/eyes-175-v2`, `docs/roadmap-175`, read at 49f8be6d8). Our 625 rows in its `03-consequences.csv` are the same file that `ROADMAP-175.md` was compared
    with, so `roadmap/map.csv` stays the map: by outcome, interface and test, never by number. Nothing that works is thrown away or rebuilt because the order changed. Our stricter checks stay beside it.
107. **Order in which phases are helped, joined and closed:** 51, 52, 54, 53, 58, 59, 61, 62, 63, 64, 65, 67, 68, 55, 56, 57, 60, 66, 69, 70, 71, 72, 73, 74, 75 (`ORDER.csv`, R073 to R100). Fifteen crews still work side by side; where two
    need the same help or the same file, the earlier phase goes first. Green join first, then what is built and unchecked: the roadmap says the same (`BOOK-2-3.md`, "Work moved forward", 5).
108. **The cinema rows are not ours.** C23 to C25 are 75 rows of an independent pilot in the same file. No crew marks them, and they are not counted in the 625. Three of our phases wait for the pilot before they can be closed: 55 for C10, 56 for
    C20 to C22, 60 for C25. Their machinery is built now; the gate pocket stays `pending-story` and names the C row it waits for. No approval of the pilot is ever written by us.
109. **Interaction with the picture from the beginning: one shared scene.** After the green join S04 owns one invented exercise, played in the normal phone: a mark moves once, two pulses are seen. Four ways: send the frame, ask for a second angle,
    leave without an answer, pick the mark beside it. Numbered drawings and the clock of events first, a clip later through the same interface. S02 proves who knows what and the save at every step, S03 who saw the message and what they say later,
    S11 that it is played in the mounted app. No new engine and no second player: what is missing in the engine is a gap of phase 54 or 56. Done when a second agent plays all four ways by touch, by screen reader, without sound, and after the app was
    killed just before and just after the answer, and each time finds the same facts and one receipt.
110. **The contract of a moment in a picture is settled once**, before that scene is built: event, revision of the medium, viewpoint, unit and origin of time, whether the ends of an interval belong to it, space of the picture, turn, allowed action,
    when it is shown, caption, what replaces it, saved decision, receipt. S04 writes it as a section of `CONTRACT.md` from what the code does today, reads Book 2's side (P36, P38, P48) without touching it, and puts each difference into `BOOK2.md`.
111. **The touch audit does not count a control that is placed nowhere.** S03 measured it (old code, 21:04 UTC, for text, photo, recording and quote): while a row is in the list the reader gets a real rectangle, once it has left he gets
    (0,0-0,0), and by our rule in `ReadAloud.kt` he does not find it. So 39 of the 48 findings are the audit's and not the chat's, the chat stays as it is, and `wip/s03-green-gone-rows.patch` is not landed. Two tests with it: such a row is left out, and
    a control that is seen but measured wrong still fails. Read from the semantics, not heard on a phone: that stays on the list for the phone.
112. **The next join may carry two named red tests**: `A11yAuditTest` (3, never green, also not in Book 1) and `BenchShotsTest` (1, its pictures come with S08's next hash). Everything else must be green, guards too. Reason: `book3/joined` as it
    lies dies when it is opened, and fourteen crews wait on it. They are not hidden and not switched off; with both green the join counts as green.
113. **No new digest of a season before its cause is known** (`CrossJvmTest`, seen by S01: 400 seasons of title one end with 193c960e instead of e66fd8a0). S11 runs `:sim:test --tests '*CrossJvmTest'` alone on `book3/joined` first thing on
    30 December. Red there: the crew whose commit changes it says why, and S11 finds it by halving the join. Green there: it is S01's own merge.
114. A crew whose phase is mounted sets its rows in `abilities.tsv` to `ready` in the same commit. Until then the answer list of its tool opens at once, and the player loses the game in it (S01).
115. **How the sixty agents run from 30 December, 00:45 UTC** (owner): every lead and every worker at the highest model of the order and at `xhigh`, no smaller one for any step, and in ultracode mode: `Workflow` for every piece of work of substance, with
    somebody else trying to break what was made. Sixty stays sixty: a lead has at most three workers at one time, whether it starts them with `Agent` or in a `Workflow`; when a workflow runs, its agents take the workers' places. One Android build at
    a time on each computer, as before. Everybody pushes after each green step, because the five-hour limit can be used up within an hour, and stops at 95 percent.
     **Corrected at 00:50 UTC:** ultracode is a switch that only the owner can turn on, with their own words in each session; a quote passed on by the CTO does not turn it on (S11 and S05 said so at once, and were right). Where the owner has not
     typed it, nobody uses `Workflow`: the lead works with three `Agent` workers at `xhigh`, makers and breakers apart, as before.
116. **A new label of the phone never goes among the words of the story** (`story` in `Lexicons.kt`). Every saved world carries those, so one label there changes the hash of every title (found by S01, its own fault: 193c960e in `CrossJvmTest`).
    It goes into `ChatWords.kt`, `ToolWords.kt` or the words of its phase; a test counts the words of the story.
117. **K1, an old answer after a film was cut again** (S04, decision 110): settled by S02's save format 3 and not by a new form. Its journal keeps `Submit(question, thing, option)` and replays the option without looking anything up. S04 read the older
    journal, which is still on `joined`. S04 adds the test after round twelve: a film cut again, an old save with an answer inside, outside, and inside another option; the same option each time. S02 does not close the format without it.
118. **K2, one way to answer that has no place shows all labels, the right one too.** Until the misses are used up the list holds only the options without a place, with their own numbers. `optionPolicy = always` and `optionDelayMs` stay as they are.
    S04 carries the change in `InteractionView.kt` with a red test (rule of 101) after S02's hash is joined, and runs the tests of every tool that uses the list.
119. **Leaving without an answer decides nothing**, so nothing is written: the question waits, also after the app was killed (roadmap, `BOOK-2-3.md`). If leaving shall have a consequence, the writer says so: an option without a place ("not now"), or a
    deadline with `onTimeout`. Both stand in the save already.
120. **K3, K4 and K6 as S04 proposes:** the first still at or after an event lies wholly inside what counts, or the event has a `seen` with a still of its own; seconds in both places and hundredths on the page; a label of a thing is held against the
    answers like `seen`. K3 is serious, because on a phone without a decoder the player gives the right picture and is told he is wrong. S04. The contract itself goes into `CONTRACT.md` with round twelve.
121. **`filmed = true` stands in no file of ours**, also not beside an invented person of a test title (S10, title p64). `docs/bindings.md` says that only the owner sets it, and a rule with one exception is copied. The walk through a filmed call puts the word
    into its own copy of the cast, in memory, in the test that needs it; a second test shows that the title as it lies in the repository is refused.
122. **A release that has a table of endings and no names of the makers is an error**, any other title without names gets a warning (S15 as proposed). Not stricter: the names are only the owner's to give.
123. **Outside a title the words of Book 3 are there too:** `LocalStudioLexicon` starts with `Words.of(null)`, so that nobody reads `<panel.page.head>` in the library or the settings (found by S05). S11, with a test over all three pages.
124. **An answer in the player's hand outlives the next picture of the story.** Whoever draws a button that hands something in makes the answer once for a question and keeps it (`rememberSubmission`, `rememberAnswer`, found by S06 in b3ed166de: while the
    phone asked "is this your answer?", somebody went offline, and the question was gone). What he confirms goes to the story as it stands then; if the question has moved on, it is refused aloud. S07, S12, S13, S14 and S15 look through their rooms after
    round twelve, each with one test: he presses, the story publishes, he says yes.
    *The root, found by S12 on 30 December, read and not yet run:* `InteractionSurface.kt:59` refuses in silence whenever the picture is not the very one the tool was drawn from, and looks again only when the tool is opened anew. S02 mends it there for every tool: the same question in
    the same playback takes the answer as the story stands now, another question refuses it aloud.
125. **The run before a JOIN is counted module by module, and the tests run in parts.** With `--continue` Gradle leaves out, without a word, the tests of a module that depends on a failed task (found by S04): a JOIN line names every module with its number,
    and a module without a number did not run. S13's `shards.py` (now in `wip/s13-tools`) lets Gradle only compile and runs the tests in three plain Java parts, 5,461 tests in 29 minutes; a class that did not report is red. S11 takes it to `tools/book3/`
    with round twelve, together with a test that a class which never reports turns the run red. Time limits are still measured alone (`quiet.sh`).
126. **`seasonLimit` follows decision 92, not 30** (question of S04). Where the two disagree the later one counts: three sums, each with an error of its own that names its number. Everything without films, 8,000,000 bytes an episode on average; the small films,
    8,000,000; the large films, 24,000,000, and a release refuses them until a way to deliver them exists. Nothing is loosened without a wall of its own: today one large film can use up the room of all pictures, and small films have no limit for
    the season. The numbers come from `MediaLimits.kt`. S01, after round twelve, with one test on each side of each wall.
127. **Finished chapters of Book 1 pass a release with the findings they have today, and with no others** (question of S01 on 96 and 99). Only their writer may touch them, so today's findings are warnings there. The list does not free a chapter: one row is
    the sum of the chapter, the code of the finding and its line, never words of the story. A changed letter makes the chapter new, and a finding that is not on the list stops the release also in an old chapter. A test holds the number of rows: it may
    only fall. Each release prints the rows it used. Whoever finishes a chapter from now on gets no row.
128. **What was proved with `View.readAloud()` is proved again.** S13 found that the check could never turn red: with no reader switched on Compose answers for a covered node with an empty one, and the tool counted it as heard. Its mend comes with round
    thirteen, read by S03. Then every crew runs its reading tests again. A pocket marked `done` whose proof for the screen reader turns red goes back to `built` until it is mended and broken again. And from now on: whoever writes a tool that checks for others
    shows it red once, in a test of its own.
129. **The record of a finished evening** (`CompactionTest`, S02 and S15): the facts S15 keeps on purpose (last seen, opened conversations) are weighed alone, like the edition, at most 16 bytes for each conversation or person. On the longest evening we have
    the record weighs at most 2,048 bytes (1,426 today), so thirty evenings stay under 64 kB. *Corrected: I had asked that the record be smaller than its journal. S11 measured it, 1,426 against 857: the record carries what the next evening needs.*
130. **Who plays what from start to end:** S07 plays Phase 68, S13 plays Phase 59, both after round twelve is joined. Nobody plays a phase of his own.
131. **Round twelve was joined with twelve red tests, each with a name and a crew**: `A11yAuditTest` 3 and `CallChipShotsTest` (S03) · `ExamWalkTest` 3, `CuriousTest`, `LyingGlassTest`, `SeizedPhoneWalkTest`, `StopFindingTest` (S06) · `AbuseRunTest` (S02: the screen
    waits on the wall clock, the test jumps its own clock; no fault for the player). The walks are new, the older join had none: they found something, nothing old broke, and fourteen crews needed one common ground. They are the first work of S03, S06 and S02
    after the wake, and round thirteen takes none of them red.
132. **Before a JOIN the guards run once on the Android road too**: `tools/book3/g.sh checkGenericity checkPurity mountCheck`. On the pure road they do not see the Android modules; twelve lines of three crews were refused only at the join (S11).
133. **What lies in the player's hand has two homes and no third** (kill-1 to kill-5, together-6 in `AUDIT-5.md`: Back, the settings, the library, another phone in the hand and a restart each build `PlayingTitle` or the overlay anew, and six crews lost his work in six ways).
    *First home, the shell:* one `ToolMemory`, by title, season, episode and a plain name (a question's number, or `film:<thread>:<seq>` for a page opened from a conversation; the first goes with the answer, the second stays for the playback, 32 names at most), above the place where `RootScreen` takes the phone away, and saved with the activity under a name of its own, never by its place in the composition
    (`key(receiver)` in `InstalledSurfaces` changes with every start of the process). `InstalledSurfaces` hands it to every tool, so that a plain `rememberSaveable` inside a tool is enough. **S07 builds it first, alone and small**, with a test through the mounted app for each of the five roads and for a new process;
    S02 breaks it, S11 takes it in. Nobody builds a second one. *Second home, the save of the title:* work that costs him more than a minute (the table of a case, the chain of a hearing, a name he gives to a kept line) is written into `ViewState.Player`, where `laid`, `writing`, `ordering` and `kept` wait for it, and so outlives
    a swipe out of the recent apps. A new field is optional, at the end, with S02's yes; save format 3 stays.
    *Corrected on 30 December, 07:00 UTC, my own mistake:* the first text said "by title, playback". `playback` is counted from nought in every process, so from the second evening on the library and a restart emptied his table (S02's breaker, `wip/s02-t.md`). The name never holds a number that only this process knows. That a
    story begun again finds an empty table comes from `forget`. A table goes when another question is asked, when the episode is over or by `forget`, not while the story asks nothing: after a wrong answer that he may try again his work still lies there.
134. **Whoever covers the phone tells the shell** (together-1, -2, -4). One count of covering pages in the shell; bench, room, photo, document and object viewer report to it. While something covers, a chat question is not "asked" and its countdown does not begin. A ringing phone, a lock and the end of an evening lie above every
    cover, as on a real phone; the cover waits underneath and stands there again after the call. A tool question that is not about the cover closes it. S10 builds it, S08 and S13 bring in the bench and the rooms.
135. **A tool question during a call** (together-3): the foot of the call room shows the waiting question like the bar does; a touch makes the call small and opens the tool, the voice goes on. The compiler stays silent, because the scene is worth having. S10.
136. **What the compiler believes about the app is compared with the app** (reach-1, reach-2, honest-2, writer-2, writer-6). One test compares `abilities.tsv` with what the wiring really mounts, in both directions, and one collects the tool of every question in every compiled episode, not the words in `title.toml`. Until P65.21 to .23 are mounted
    `field` waits for phase 65, so its questions open their list and nobody is stuck. `leak`, `channel` and `how.channel` say ready today. A kind of app that nobody builds and that is not `external` is an error in a release. The robot answers only with things that are in its hands (P55.17), because "It can be played tonight" stands on it. S01, the two tests with S11.
137. **A tool opens by itself only where the room covers the phone** (S06 asked, S14 rested, the CTO decided). P70.21 opens the tool of a question by itself in a scene, because a scene has neither a bar nor an app from which he could open it. When a strange phone lies unlocked in his hand, a scene still stands and yet he has a home, a bar and
    apps: there the tool waits in the bar as everywhere, and may be put away. The shell asks one question, "does the room cover the phone now?", at every place where it asked for a scene. S06 builds it, S14 reads it after the wake.
138. **Every answer a writer may write has a hand that can give it** (S09 found `post(..)` and `comment(..)`, the CTO searched the 37 forms of `TargetHeads` in what the engine, the apps and the tools hand in: `control(recorder-stop)` has no hand either, and for `phrase(..)` of a message none was found; the rest was only searched by name, not played). They compile without a word, and a
    question that wants one of them cannot be answered by touching the thing. The answers get rows in the same list as the abilities (136), one for each entry of `TargetHeads`: ready, or waits with its pocket. "Ready" needs the name of a test in which a hand gives this answer; without one it waits. A test holds that no entry is without a row, and a waiting one is an error of the compiler in a release and a warning in a draft.
    S09 writes the rows and their test, then the hand for the post and the comment: he touches the post in the app while the question waits, as he does with a message. `control(..)` waits until a phone in the hand has a recorder that he can stop (S06, S02). S01 reads the rows after the wake.
139. **What steps aside is silent and stands still** (S08's breaker on S10's `Glass`: a call came while the bench played, the page went aside and the recording ran on under the ring). For a call, the lock and the end of the evening alike, whatever plays inside a page over the phone rests at that moment, stands at the same place when the page is
    there again, and goes on only by his own touch. The glass says it once to the page inside, so that no bench, film or voice note needs a line of its own. S10 builds it.
140. **All crews work again before the week is new; the line of the week is 95 percent** (the owner, 30 December, 12:04 UTC: all agents resume). The line of 75 percent, at which the crews rested since 10:20 UTC, is lifted by that order. The CTO calls the pause at 91 to 92 percent of the five-hour window or of the week, whichever comes
    first, so that everything is on GitHub before 95. The crews were woken in three waves between 12:05 and 12:09 UTC; first pieces: `RESTART.md`, step 1. Whoever finishes a piece pushes it at once, because the pause can come within the hour. At the same time six readers and one sceptic break the tree of round fourteen (`AUDIT-6.md`).
141. **The three answers that had no hand** (S09's question; 138). None of the practice titles but `heads` asks for one, so all three rows say *waits*, which is an error in a release and a warning in a draft, until the hand and its test are there. How each is given: **`nothing()`** where the question has a clock: the clock runs out; where it
    has none: a button of its own with a plain name, "Say nothing", that asks once more as every answer does, because a player who only waits does not know that he has answered. `nothing()` in a question with neither is refused at its line. **`phrase(..)`**: he touches the message, the page or the row as for any answer; when the question wants
    words, a sheet shows its words one by one, each 48 dp and named, he touches the first and the last and says yes; no drag of a finger over letters, which neither a small phone nor a screen reader can do. **`control(..)`** stays as in 138, with the recorder in the other phone (S06, after S02's `Device.folders`). S09 builds the first two, `nothing()` first.
142. **What only eyes can take waits until it can be seen** (AUDIT-6, together-1 and -2). The lines of a chat stay and may come while he looks elsewhere. The beats of a scene do not stay: a scene ran and ended behind the open bench, behind a room, and behind the page that tells of last night. While anything lies over the phone, whether a page of his own, the recap,
    the lock or a call, no beat begins, and the one that stands keeps standing; it goes on when the phone is free. The page he opened is not closed for it, because he did not ask for that. One place asks for all pages (`Glass`, `HandOverPlayback`), so that no page needs a line of its own. This belongs to 139: there it was the sound, here it is the scene. S10 builds it.
143. **Every answer can be reached at every size of letters** (senses-1, -2, -3). In the hearing the answers stand in 260 dp without scrolling, and the only answer that goes on can have a height of nought: the evening stands still for good. No list of answers stands in a height that it cannot scroll, and the page shows that more follows. The hearing and its papers are mended together (S14),
    the full tool pages by S13. S13, keeper of the reading tests, writes one test that goes over every question of every practice title on 360 x 568 with letters at 2.0: the last answer can be scrolled to, is 48 dp high and takes a real touch.
144. **A test goes over all tools, never over one that was named** (kill-1, kill-2). The memory of the tools was right and tested with one tool; the board for cross-examination and the search were forgotten. The test of the roads (Back, settings, library, an app that was ended) takes its list from what the app mounts: whoever adds a tool is in it without a word, and one that keeps nothing says why.
    S07 writes the test, S14 mends the board, S06 the search. The same holds for every rule that says "every".
145. **A list of apps that the writer writes must hold everything the title uses** (honest-2). Our own message told him to add one block; his list then took the place of the six apps that every phone has, and the player could not open the first message. A chat, a file, a kept paper without its app in the list is an error at the list, already in a draft, and the message prints the whole list to copy.
    `photos.md`, `case.md` and `threads.md` say it in one sentence. S06, with S01 for the check. **To 138:** a row says for which way of asking the hand is there: a card or a tool, a search, an act in an app. `file(..)` can be laid on a board and still has no hand in a search (reach-1 to -4). The robot reads the same rows, so that it does not vouch for an answer nobody can give.
146. **A new team, and every pocket is judged** (the owner, 30 December, 14:33 UTC). The work moves to another account: fifteen sessions with four agents, sixty in all, and agent 1 is the CTO, who writes no code. So the CTO's session has three helpers of its own: the keeper of the join, the builder of Phases 65 and 75, and an examiner; the crew S11 has no session of its own any more, its branch belongs to the builder.
    A crew hands in at most six pockets at a time with their proof; the CTO accepts or rejects each one with a reason and writes it into `start/verdicts.csv`. Before this a second agent of the same crew set the mark `done` himself; that was honest and still too near. The 222 pockets that were done stay done, and the examiner draws one in ten of them again. Everything for the new CTO stands in `start/`.
147. **The new team has begun, and works with three skills** (the owner, 30 December, 16:21 UTC). The old account is still: no head moved between 14:53 and 16:21 UTC. Start of the account's week: 18 percent, five hours: 0. Every agent works with `nano-coding` (`.agents/skills/nano-coding`, the same text as NVlabs' release 1.2) and `lean-context` (`docs/hand/skills/lean-context`); where the latter
    names smaller models for helpers, the owner's order wins: every agent runs on the model and effort of its session. `spec-kit`: our work orders are the spec and the plan already, so nobody writes a second set; its last step is used when a phase is closed: hold the code against the 25 pockets until nothing is missing. The tool `nanolize` is installed in the CTO's session. It rewrites Python, Node, C++, Rust and Go
    and does not know Kotlin, so it never touches the engine, and nobody runs it over the shared tree while fourteen crews write in it. After a join it may be tried on one finished Python tool, by the CTO's order.
148. **The second of a phase must happen on the cheap phone** (found by S07 by reading, 30 December). Where the shader of the lamp does not run, the lamp did not listen to the tilt, and a phone without a gyroscope gave no tilt at all: on the phone we build for, "you tilt it and the page speaks" never came. The tilt moves the lamp over the stills too, and without a gyroscope the accelerometer is asked: smoothed, with the way he holds it as the middle,
    only while the page is in front, no frame while the phone lies still, none at all with less motion. This changes the contract of P59.11 (two lines of `LampStateTest`). **For every crew:** say on your hand page on which tier your second was seen; if it was only the strong one, look at the weak one before you hand in.
149. **Small rules of the first evening** (questions of the first hand pages, 30 December). *Phones:* in a title with more than one phone each folder names its phone, a warning in a draft and an error in a release (S02). A line that was kept goes by its number and by a code of its words; where they disagree the words win (S02). *Changed words:* a player never loses a try because the writer changed a word: what he kept comes back
    with the words of then, what he never kept is shown with today's before he hands it in (S15). *Hours:* two equal minutes never stand as a span; the day is said in words he uses himself, by the clock of the story (S09). *Calls:* a ring that has begun rings to its end before the evening closes; a real call on his line stops every countdown, and he hears the last sentence once more (S10). *Testers:* fewer than five
    is never shown, also not by the difference of two pages (S05). *Answers:* until a hand can give `file(..)` or `pin(..)` in an action or a search, the compiler refuses it (S06), and S09 takes the refusal out together with the hand. *Watches:* a watch whose clock ends before its picture comes is an error (S11). Decision 96 stands: S01 owns the one rule of open needs, S06 and S13 call it.
150. **What he has done counts when the time is over** (the examiner's question on P65.12). When a watch ran out, the pictures on his roll were thrown away and it counted as an empty roll. He pressed at the right moment and the game says he did nothing: that feels like cheating. The roll counts as it is, as if he had handed it in; only an empty roll is lost. The same for every tool with a clock: half a work that would be an answer is that answer, and what is no answer yet
    (an order with a missing door) falls to the declared silence. **To 138:** the compiler never gives a green light to a scene whose orders it did not count. A raid with more than 20,000 orders is refused with its number (seven units at three doors still fit); a walk is counted exactly, because its end depends only on how often he was lost and noticed.
    *Corrected within the quarter of an hour, my mistake:* I had asked for an option for each of the three ends. Some large scenes cannot end all three ways, and the same check refuses an option that no order can reach: the writer could not have got out (the examiner). Where an option waits for the end of the time and pictures lie on the roll, the roll wins. S11.
151. **A page whose content changes remembers its scroll by that content** (the examiner read every scroll in the app, 30 December; read, not run). He reads the slip of the sentences to its end, writes a line, and the slip of the *next* line opens in the middle: its first sentences lie above and nothing says so. He writes his answer without knowing that there was another one. The hearing does it right already: `remember(what is shown) { ScrollState(0) }`.
    The same line goes into: `PlaceChooser.kt:86` (S14, the line of the statement, first, because it is his answer; test in `wip/cto-P71.16.patch`), `FollowScene.kt:60` (S11, the corner), `RunStage.kt:99` (S11, the minute), `FactPeek.kt:144` (S12, the fact), `Captions.kt:45` (S10, the newest line of a call), `ClipPage.kt:116` (S06, the clip). Where a page keeps its place on purpose, an arrow above says that there is more (the bench).
152. **The check of our own marks must run** (the examiner on P65.04 and P65.06, 30 December; the CTO counted it himself). `ledgerCheck` stops at the first `back` and at `open`, and the index it asks holds 350 of the 625 orders: so on `joined` nobody has checked our `done` for some rounds. Mended in this order: (1) `back` and `open` are known marks; a `done` pocket cannot stand on either; (2) an order may name six files instead of four
    (the seven longer ones are built, cutting them now makes nothing better); (3) the form of the orders P56.09, P57.25, P60.16 and P69.11 is right now, S05 names the test of P60.24 and S14 the tests of P71.13; (4) the keeper writes the index fresh at every join and runs `ledgerCheck` by its name before he pushes. (1) and (2): S11. What it then finds goes to the crew of the row, and no row is made softer to please it.
    **A `done` with an open check for a phone is not done:** P58.20 becomes `pending-device` (one second to the first message on a real phone; everything else in it was proved). The check compares the two from now on. **The scope of the fast gate** (P65.06): which tests a changed practice title wakes is read from the tree, not from a list by hand; until that is in, a join that touches a title runs `surfaces`, `render:scene3d`, `ui:phone`, `app`, `desk` and `apps:files` by name.
153. **Two rows with one key are an error at the second row** (the examiner's draw of ten done pockets, 30 December; the CTO saw both in the code). In a book of two nights the hours 22:00 to 23:00 stand under each other twice: the compiler says yes, he points at the gap of the wrong night and is told that he has found it. Wherever the writer fills a table, a key that stands twice is refused at its line,
    and an answer that fits two places of a paper is refused with both of them; `associate` and `toMap()` never swallow a written row. S03 for the clock book (P61.14; an empty hour may later name its night, nobody needs it today); the examiner looks for tables whose key has another name than `id`.
    *Corrected within minutes, a mistake of the examiner and of the CTO:* a second example stood here, the places of P68.10. It is false: `StoryReader.list()` refuses two rows with one `id` in every table of the story before any binding sees them. We had both looked at the one line and not at the road in front of it. A third sentence, on a question without a right option (P61.08), was false for the same reason: every option must carry its mark, and a right one marked wrong is refused. From now on a fault that was only read is a reject when the road from the writer's file to the player's page has been followed, or when a test is red.
    *The search is finished* (the examiner followed every table of the writer to the page): besides the clock book only one takes two rows, **one picture in two `[[art]]` blocks** of an episode, asked in a compare question laid over. The compiler judges the block that stands last in the file, the phone takes the last in the story: he touches the right spot and it counts as a miss. Two blocks of one picture must name the same places and the same shape, refused at the second one. S07, who touched `CompareBinding.kt` last; the test lies in `wip/cto-one-picture-two-art-blocks.patch`.
154. **`done` stands only on `done`, and that holds for the CTO's yes as well** (S11 asked; decision 23 stands). 13 pockets marked done stand on one that is only `built`, P52.13 on one that is back, P53.23 on one without a row. They keep their mark until the first real run of `ledgerCheck` has named them; then the pocket underneath is judged first, or the mark above it becomes `built`. P65.10 and P65.11 are accepted and wait as `built` for P65.08. The marks and what each may carry stand in one file, `marks.csv`, which `LedgerCheckTask.kt` and `handoff.py` read (P75.20).
    **The line of the limit is 95 percent and nobody rests before it** (the owner, 30 December, 17:07 UTC). Sixty agents use about two percent of the five-hour window a minute and need up to ten minutes to stop, so ONE line for everybody goes out at about 83 percent; the keeper alone may finish what he is in. `HANDBOOK.md`, section 5, had two steps, at 75 and 91.
155. **The second "online" must be understood without being told** (S03, Phase 53: a walker who knew of the sign would not have stopped; it looks like a drawing error, and Send is the only filled button). While the sign is there, the words type themselves only to a third and stop, Send is calm, the rest stands pale; his own touch goes on, and nothing is ever blocked. The contract of P53.15 changes by that. The sign itself gets a word that tells it from an error: the second line says where, "online, on another phone", and the reader says the same.
    Where the header says it twice while her phone lies in the locker, that must be the sign and not a slip: S03 says which line of the practice title means it. Proof: two agents who do not know the scene look at the pictures and are asked "what do you do now?"; it holds when both stop or ask who that is. `FollowLatestTest`: the arrow says what is still unread, the line follows.
156. **Small answers at the pause.** *One table of hands:* S09's rows stay (138), S06's `NoHand.kt` goes out in the commit that brings them in (S09). *The digest of title one* is recorded by the keeper at a join only, after the cause is proved on a practice title and a decision names it; nobody opens the title for it. *A 26th pocket does not exist:* what turns up while building becomes one more check of the pocket that draws the page it stands on, and that pocket is not done before the check is green
    ("Here is what you wrote first", S14, was P70.26). *Round sixteen* takes S09 `cc81a3527` instead of `d4ddb712e`: guards, apiCheck and 2,249 pure tests ran on it. *P69.13* (S13) is not judged yet: the robot's half is broken and held, the compiler's half (21 rules) was never tried; hand it in again with that and `:sim` whole.
157. **What a release must not carry is an error in a release, and one list says which** (the examiner, lap 3 of his draw; road seen by the CTO). The order of P53.08 calls an unfair watch "a warning, an error in a release"; the second half was asked of S01 and never built, so `compile --release` writes the pack: a reader whom he had no way to notice reads along, and he pays for it. `RoundEnd.HELD` and `heldFor` become one list of codes that hold a release: `STORY_WATCH_UNFAIR` goes in, and S01 looks through all codes whose order says "error in a release" and is not in it.
    **What was not counted is not called fair:** above 20,000 worlds `Worlds.kt` answers "yes" without a word. It says "Not checked", as `FairPlay` does and as decision 150 wants for the raids; in a release that is an error. S01 builds both (pure Kotlin), the test for the first lies in `wip/cto-exam/P53.08-…patch`; S03 owns the pocket and reads it.
    **A row that owes a second agent is not done:** P69.03 becomes `built` until its last four commits were broken by somebody who did not write them. P67.05 and P70.02 admit small gaps in their rows; they keep their mark and the examiner breaks just these.
158. **Six promises of "an error in a release" that nobody kept** (the examiner's list, file and line in `wip/cto-exam/NOTES.md`, last chapter; by reading). Who does what: (1) the unfair watch: S01 (157). (2) Answers without a hand: **S09's rows** (`wip/s09-b-rows.patch`) are the one table, S06's difference between a photo and a paper goes into it, `NoHand.kt` goes out (156); with it `ActionCheck.kt` refuses an action whose only answer is `control(..)`, `nothing()` or `phrase(..)`, because an action never opens a list and with RETRY he would stand still for good.
    **Corrected (S09, 20:01 UTC):** `nothing()` has a button in an action, played on the mounted phone (`SilenceWalkTest`), and stays allowed; `phrase(..)` is refused only until its sheet is joined; `control(..)` is refused.
    (3) A watch that ends before its picture comes, (4) a raid over 20,000 orders: S11, written, to be compiled. (5) A folder that no phone names: S02 with `Device.folders`. (6) "Not counted": S01.
    **"Not checked" stops a release, and the writer gets out of it with `# MEANT: why`.** `sittings.md`, S14's page and one test of `FairPlayTest` said that a release does not wait for it; they are changed with the rule. A rule that cannot read that mark yet learns it first and stays a warning until then, so that no writer is locked in. It gets a code of its own: `STORY_RULE_FAILED` never goes into the list, because a short logline warns with it too (`Roads.kt:110` is the one place).
    Every test of this rule goes through a release compile; `KnownFindingsTest:45` was green over a road that no release takes. For later: P51.18 and P75.09 add their class to the list in `CheckReleaseContentsTask.kt:217` and see it red once, or their check "no trace in the release" proves nothing.
159. **A film that nobody has made holds a release, and a moving picture reaches its message** (the examiner, lap 5; road seen by the CTO, by reading). `Placeholders.kt` names voice, photo, screenshot and scan; `[video, 0.20]` and `[video loop]` go to `else -> return`. So the page of what is missing never sees them and a release is green without the film; `RowlessFilms` and `LongFilms` look only at answers and at length. The player finds a box that says "unavailable". Worse: the moving picture gets no `AssetRef` even with its `[[art]]` and its file, and `SessionPhotos.pages` wants exactly one, so it stays empty for good, while `abilities.tsv` and the page both say "ready". This is number 7 of the list in 158. S04 builds it (its Phases 54 and 56), in `Placeholders.kt`, both tests of `wip/cto-exam/P56.08-…patch` red first; a film that comes over its `[[film]]` row is not asked for twice. P56.08 goes back.
    **The draw is finished:** 48 of 221 done pockets read by one who built none of them; 44 hold, 3 fall (P53.08, P56.08, P61.14), 1 waits for a second agent (P69.03). That is one in twelve, so the other 173 are not taken on trust: after the restart the examiner goes on through them, first those whose own order speaks of a release, a save, or an answer. Small things, no verdict changed: P57.15 (a kept copy of the page still holds his words; `forget` deletes `said-of-endings/` too once a command calls it), P59.03 (reword the order: only one order of the two papers works), P51.03 (note the merge check in its row), P70.02 (run its two breaks).
160. **A practice title is fair before its phase closes** (the examiner read p59, p62, p63 and p64 as a player; his list stands in `wip/cto-exam/NOTES.md`, last chapter; read, not played). A question whose "wrong" answer is also true is a fault of the title and is mended by the crew that made it, for these evenings are what a stranger judges the phase by. They are made up by us, so we may change them; the writer's own titles stay untouched.
    Must: p59 LAYERS (the water mark shows through too) and LIGHT (the refused mark says 18:30, the night page says "half past six"), and BARS, where the confession comes, stands last (S07). p62: the three notes say who speaks, so that the last question points at somebody (S08). p63: a proof that was taken is not refused nine minutes later for a lack it always had, and somebody speaks of the brass key (S09). p64: why that key opens that door, nobody denies a key nobody named, and who picked up gets no "missed call" (S10; the last is a question to the engine too: look whether a missed row can follow an answered call in any title).
    Free: what is only a little dull. Every question that changes nothing but one line is a chance, not a fault.
161. **Who comes back finds his question open** (the keeper's walk of the older save, `walk-older-save.md`; on a computed phone, twice out of two, in rounds fourteen and fifteen). Killed while a reply is open, "Continue" shows the chat with an empty bar and Send switched off; only leaving the chat and entering again brings the options. The save is right, the state after it is opened is not. **It is serious and stands before everything new:** a player thinks that the story has ended or is broken.
    It belongs to session 1: the keeper writes the red test (one in `:app` beside `ContinueTest`, which goes through the library and "Continue"; one pure in the engine, if the restored state itself is already wrong), the builder mends it, somebody else breaks it. The test asks what the player can do, not which mode the director has: the options are there and one of them can be sent, without leaving the chat. It is asked for every kind of open question that a chat can hold: options, a typed answer, a tool, a call that rings, a picture of a paper; the crews of those tools add their case to the one list. S14 looks whether its kill-3 (the row is empty after the library) has the same cause.
    Seen once and not followed: the two options had neither text nor description for a screen reader on Android 11. The same test asks for it.
    **The likely cause, by reading, seen by the keeper and by the CTO, proved by no test yet:** `LiveConversation.kt:113` (`mountedArea`) remembers the options under the keys view, mode, focus and locked, but what it remembers also asks whether the page is RESUMED (`SessionControls.available`), and that is no key. Drawn once a moment too early, "no options" stays. In a running evening the next line changes a key and nobody sees it; after "Continue" the restored director is already IDLE with this chat in focus, so nothing changes any more. The red test draws the page with an open reply while its lifecycle is only STARTED and then lets it be RESUMED. The rule for all pages: what is remembered has every thing it asks among its keys. The line comes from Book 1 (P18.14), so ChatGPT's tree has it too: it goes onto the list in `BOOK2.md` for the day both books meet.
    **The mend is written** (`wip/s11-161-mend.patch` on `book3/s11`, read by the CTO, never compiled): everything the options ask is a key, and what a sleeping page was told is drawn but not kept. Wanted with it: the keeper's red test seen red without the patch; a second red case in which silence, gate or status ends after the first drawing; and the walk through "Continue" in `:app`, which alone proves that this was the fault of the walk. The builder found the same pattern twice in `LiveProof.kt` (line 97 and `notifyReady`): yes, he mends both, each with a red test first.
    **Corrected at 19:58 UTC: that mend was only half** (the keeper; I had read it and called it good). `SessionControls.available` asks the live session while the page is drawn. The page shows the open question, the session is already paused for a moment, "nothing" is made and kept while the page is awake, and resuming brings an equal state that nobody is told of. So: what is drawn asks only the frame that is drawn, and whether the page is awake; the live session is asked only at the touch; the keys are exactly what the drawing asks. Five cases lie as drafts in `wip/` (`cto-161-…`, `keeper-161-…`).
162. **Round sixteen goes without S09** (corrects 156). Its JOIN cc81a3527 turns `A11yAuditTest.doubleText` red, and round fifteen is green there: 3 of 3 against 2 of 3, run by the keeper on both. Likely it is only the hand of the test: from letters of 1.5 on S09 sets the button of a found message under its line, and the hand looks beside it. Until S09 has shown that a finger reaches that button at 2.0, it counts as a fault of the page. The round is S14 eb96de240, S06 efbebe47e, S10 380c1971e and S12's one line. **The old rule holds without exception (HANDBOOK, traps): a JOIN names `:app` whole with its numbers, or the keeper does not take it**; S09 had offered its JOIN before that run, and I had taken it. The module of a crew was green and the fault stood in the walk through the whole phone; the same run found S03's lost first touch.
    **Settled:** it was the hand of the test. `FoundButtonTest`: a finger reaches the button and the yes, first and last of twelve lines, letters of 1, 1.5 and 2, on 360 x 640 and 360 x 568. `doubleText` itself still has to run with `:app` whole.
163. **All agents start again on 31 December, 1:10 AM Indian time, in ultracode, and the week is the narrow place** (the owner's order of 30 December, 23:47 Indian time: "1 baj kr 10 min am pr auto start kr dena sare agents ko … Sare agents opus 5.6 extra ultracode mode rehenge", and "sabko github pr daalo"). Ultracode for every crew by his own word; his older rule stands beside it: never more than four agents at work in a session, a workflow counted in, so a workflow has at most three at once beside the lead.
    **Everything on GitHub:** the branch of every crew is there; half work lies as patches in `wip/`. Eleven crews still have side branches on their computers whose content is said to lie in those patches; nine leads compared them at 18:55 UTC and nothing is missing on GitHub; only the single commits of the side branches stay local. No side branch was pushed: a session may push only to its own branch unless the owner says so in that session, and an order that I pass on is not his word. The crews were right to say so, and the patches are enough. The trial of round sixteen lies as `book3/round16-trial` (035102482): **not proven, nobody builds on it.** The keeper's red test of 161 is `wip/cto-161-…draft`, never compiled.
    **The count is made by one tool now** (`start/count.py`): 228 done, 206 built and not judged, 24 sent back, 22 wait for a phone, the story or a build, 2 open, 143 not begun. I had said 224 to the owner: my count had missed marks that S07 and S15 had set in the morning on their own branches. No phase is closed.
    **The budget:** one full five-hour window lasts about an hour with everybody at work and takes 25 percent of the week (18 percent at the start, 43 now). So two windows are left until 5 January, 21:30 Indian time, and about four in each full week. They go, in this order, to round sixteen, the serious faults (161, 158, 159, S06's paper, S14's page, S03's touch), the hand-ins, and then the breaking of what is built. Nothing new is begun this week by a crew that has something built and unchecked. A lead wakes a worker only for a piece that is worth its reading.
164. **One way to set a button under its line** (S02 asked). S02's `LineAndButton` measures whether there is room; S09's `WithItsButton` asks for the size of the letters. Measuring is right on every phone, so S02's stays. S02 lays it as a patch on its branch; S09 takes it into its page of the search with the test of 162 and brings it to `joined` with its own JOIN. S02 also found, by reading, why three of its six ways on narrow phones are red: every new frame of the story clears the answer of the search (`SearchResults.change` sets `response = null`), so "Use as answer" goes away for a moment and a finger already on it falls on the line. That is a fault for the player and not of the test: an answer that is still true stays where it is until the new one is there.
    **"Opens later" (S02 and the compiler):** a folder or a paper of a phone that he holds only on a later evening is in no build of an earlier one, and a question whose only answer lies there is refused. And a folder that no phone names at all holds a release (158, 5).
165. **`ledgerCheck` runs again, and what it names is mended, not talked away** (S11, 1ecd5c7bb; the first real run since the marks `back` and `open` exist). What it found on round sixteen, and who does it:
    *Two rows it cannot read:* S05 P60.07 (a comma without quotes), S13 P69.05 (`checks` empty: write "none yet, not begun"). *Rows without an order in the index:* six orders were wrong because of the old limit of four files (six since 152, so they come in by themselves), three because a check names no test file: S05 P60.24, S14 P71.13 twice. The keeper writes the index anew at the join.
    *Done on something that is only built* (154: now they are named): the pocket underneath is broken by a stranger and handed in tonight, and until then the mark above it stays under this list and nowhere else: S01 P55.01 and P55.08 (under P55.09); S06 P58.12 (under P58.13, .15, .16); S05 P60.02 (under P69.11); S14 P70.06 (under P70.15); S03 P53.21, which needs its row, with P53.15, .17, .18 (under P53.23). What is not handed in by round seventeen takes the mark above it down to `built`.
    *Small:* S06 writes P58.20 as `pending-device` (the verdict says so) and gives P66.20 to P66.23 a [STORY] check in their orders, for what they wait for is the story. P52.19 moves from S13's ledger into S02's.
166. **Four more of the done ones fall, by reading** (the examiner's lap 6, 25 pockets, 22 hold; 73 of 221 read now). P70.22 and P57.20 go back, P58.16 and P53.23 are `built` again; the reasons stand in `verdicts.csv`. The lesson of P70.22: a row that says what another crew does names the commit of that crew, or it says nothing. `config/unmounted-allow.txt` is a list of debts: every line there names the pocket that is not done before the line is gone, and each crew looks through its own lines now.
    The rule of 161 was looked for in all 313 places of `joined` where something is remembered with a key left out: one is real (P58.16). Chat, kit, render and media were sorted only by a script, not read by eye.
167. **Three more fall** (the examiner's lap 7, 37 pockets, 34 hold; 110 of 221 read): P53.16 goes back, P56.09 and P56.12 are `built` again; reasons in `verdicts.csv`. P53.16 and P57.20 are the same fault, a page whose way out is pushed off the screen by words that are longer than ours. **The rule for every page with a question or an answer of the writer:** whatever leads on or out keeps its place, and the words scroll; it is proved at 360 x 568 with letters of 2.0 and with twice the longest words of our practice titles. Each crew looks through its own pages once for it; the examiner looks for it in his laps.
168. **The examiner's lap 8** (28 pockets, 132 of 221 read): P70.16 and P72.09 go back, P61.15, P61.20, P72.10 and P72.14 are `built`; reasons in `verdicts.csv`; P72.20, P73.02 and P73.12 of S15 hold when read from outside.
    **What the case file quotes, he has read.** The words of a promise (P72.14) come from a line that stands on every road to the place where the promise is made; a quote from the branch of the answer he did not give is refused by the compiler. `aPromiseMayBeAReply` stays true for the reply that makes the promise itself. The same holds for every table that quotes the story to him.
    **161 has one root, in the engine.** `InteractionView.kt`, `activeTargets`, gives nothing when the live session is no longer the drawn frame, and four pages ask it while they draw: the answers at posts and comments (S09), Files, the pictures and the home screen (S06's `rememberAsked`). So `clockInputs`, `fileAnswers` and `acceptsAppAnswer` ask the frame alone; only the way that hands something in asks whether that frame is still the live one, as it does today. Session 1 mends it together with the chat, red first at one of the four pages; S06 and S09 change nothing there meanwhile.
    Two lines of old tests demanded the opposite and are changed with the CTO's word, because the builder asked before he touched them: `InfoEvidenceTest` (clock inputs) and `FilesRegistrationTest` (file answers) wanted "nothing" from the frame before a pause. They now want more, at the place where it counts: the old frame still says what it took, and handing in with it is refused and sends nothing. The lines for the paused frame stay. `LastWord.at` in `OpenQuestion.kt` asks the frame alone too.
169. **What he proved in a hearing lies in his case file too** (the examiner's question on P72.13, `Given.kt:222`; his lap 9, 50 pockets, 49 hold, 182 of 221 read). The case file remembers what he proved in a case or a cross-examination; a right paper that he lays down in a hearing (`exhibit`, `chain`) is nowhere, because the order names only the older kinds. The player looks for it there, so S15 takes both kinds in and rewords the order of P72.13 before it is judged. A sealed answer stays out until its envelope is open.
170. **Phase 59 stays open: a stranger has played it** (S13, `phase-59-walk.md`, the whole evening on four roads). One wall, and it is in every title: with large letters the last lines of an evening are cut and nothing answers, because the page under them is frozen while they are to be read (`SessionEnding.kt`). S13 mends it before anything else; S07 mends the evening itself; then a second stranger (S08) plays it, and only then the phase is judged.
    **Two rules for every table of papers and marks:** who gives the right answer and lays down everything he saw is right, and what speaks against him may be named but never refuses him; and a table that wants a number of reasons says the number. **And one for every evening:** a reply is never covered by the next question before the time to read it is over. S13 measures that and proposes the place.
    No phase is closed without such a walk by somebody who built none of it, on this scale: worst first, with time and place, what bored and what was good.
171. **All 221 pockets that stood as done were read by one who built none of them** (`wip/cto-exam/AUDIT-DONE.md`, 30 December, 20:12 UTC): 205 hold, 7 went back, 8 are `built` again, 1 waits for a phone. "Hold" means that no fault was found by reading; it is not a proof. Three faults came again and again: the half that nobody calls; silence taken for a yes; our own short words on our own large phone. Every hand-in answers these three from now on in its line: who calls it in the real app (the file), what it says when it finds nothing, and how it looks at 360 x 568 with letters of 2.0 and words twice as long as ours.
    Twenty of the 205 are run next, and his 23 patches with them, one after the other, unattended, in the pause for the limit.
