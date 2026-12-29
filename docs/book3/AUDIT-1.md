# First audit, 29 December

Independent readers tried to break what the crews had built between 06:20 and 06:50 UTC. Each point was seen by running it. Mend yours with a test that turns red first,
then take the point out of your ledger row's note. If you can show that a point is wrong, say so on your hand page: the reader may be mistaken too.

## S01

**S01.1 · P51.03 · serious** · script/compiler/src/main/kotlin/studio/script/compiler/emit/Emitter.kt:80-86 (only books.packed is written) and script/model/src/main/kotlin/studio/script/model/story/StoryTable.kt:25

A table of the whole title that is declared with picture = true is read, accepted and then thrown away without a message. The title pack does not contain it and the reader returns null.

Seen: In my checkout I registered StoryTable("things", .., picture = true) and a plain StoryTable("plains", ..) in the books list, wrote the same valid row into book/things.toml and book/plains.toml of a copy of mini, and ran Emitter.prepare. Result: 0 errors, no problem that names either file, title.pack tables = {plains=..} only, StoryTable.of(title) = null for things. The hand page of S01 and docs/bindings/README.md:38 recommend picture = true for tables that only look different and name no exception for books.

Mend: Write books.pictures into the title pack too (a title has no direction map, and StoryTable.of(title) already reads title.tables), or refuse a picture table in the books list. Add a test that goes through Emitter to the decoded title.pack.

**S01.2 · P51.02 · serious** · script/compiler/src/main/kotlin/studio/script/compiler/read/TitleWalker.kt:30 and :65

A misspelled file name in book/ makes the whole table disappear without any message to the writer.

Seen: With a table named things registered, I put a broken file at each of book/Things.toml, book/things_two.toml, book/things.tml, book/s1/things.toml, books/things.toml and Book/things.toml in a copy of mini. finishSeasons reported nothing for all six. Only book/thing.toml, which fits the slug pattern, got 'No phase of the studio reads this file. Did you mean things?'. The card says a misspelt file is not taken; it does not say that nobody is told.

Mend: Keep the walker's allow-list, but report every regular, non-hidden file under book/ that the pattern refuses, with the same 'No phase reads this file' problem. One warning for a folder named books or Book would close the rest.

**S01.3 · P51.01 · serious** · script/compiler/src/main/kotlin/studio/script/compiler/bind/StoryReader.kt:61-81 and :163

A wrong time of day, date, condition or malformed id, and every rule in the init of a row, is reported at line 1 of the file, without the key or the row. The card and docs/bindings/README.md promise every fault at its own line.

Seen: Rows appended after line 59 of e1.bind.toml: clock = "25.10" gives 'Invalid studio.kernel.StoryClock' at e1.bind.toml:1. ifFlags = "kept left" and "A-A" both give 'Invalid studio.kernel.FlagExpr' at line 1. date = "soon", asset = "Not An Id" and place = "NOWHERE" also give line 1. A failing require in the second row gives its text at line 1. Only the first such fault is shown. StoryTablesTest.aRuleOfTheTypeAndASecondRowWithTheSameIdAreFaultsOfTheWriter checks the message of the rule but not its line, so it stays green.

Mend: In scalar(), decode a text value with the element's own serializer and reject at ref(path) with a message that says what to type. Decode each row of a list by itself, so that a broken init names path[index]. Assert the line in the test for clock, condition, date and init.

**S01.4 · P51.01 · small** · script/compiler/src/main/kotlin/studio/script/compiler/bind/StoryNames.kt:14-22 and :42

An asset id that does not exist passes the compiler without a message, in debug and in release. The card says ids this title does not have are refused. README leaves AssetId out of its list, but its own example has feeds: List<AssetId>.

Seen: [[thing]] with asset = "no-such-picture" in e1.bind.toml of a copy of mini: debug gives 0 errors, the pack holds the id and header.assetRefs does not. In release the errors are the same two ASSET_MISSING as without the row, and none names no-such-picture. P51.10 is meant to close this and is listed as NEXT. From the code, unknown() also returns null for the other id types nobody declares, such as PhoneId, FactId and EndingId.

Mend: Build the asset part of P51.10 before the first crew with an AssetId field (S04 walls, S08 benches) registers its table, and say in README until then that asset, phone, fact and ending ids are not checked.

**S01.5 · P51.01 · small** · script/compiler/src/main/kotlin/studio/script/compiler/bind/StoryReader.kt:163 and :177

A moment typed as a bare number is accepted and becomes a minute of the year 1970.

Seen: moment = 1405 in a row with a StoryInstant field compiled without a message and arrived in the pack as "moment":1405, which is 1 January 1970, 23.25. The text form "28 Feb 2028, 14.05" gives 30589325. README says a moment is typed as text.

Mend: Refuse a number for studio.kernel.StoryInstant, with the message: a moment, as in "28 Feb 2028, 23.49".

**S01.6 · P51.03 · small** · script/compiler/src/main/kotlin/studio/script/compiler/bind/StoryTables.kt:3-6 (imports)

Two crews that add their one line under their own number can still get a merge conflict, in the import lines.

Seen: git merge-file on two copies of StoryTables.kt: adding only the rows under 52 and 53 merges clean. Adding the rows and their imports, studio.script.model.story.Things and studio.script.model.story.Walls, gives a conflict in the import block. The card asks for this trial to be noted in the ledger, and the row of P51.03 says nothing about it.

Mend: Let each phase name its table in the row without an import, or keep one file per phase with a value that the list names. Then write the result of the trial into the ledger.

**S01.7 · P51.04 · small** · script/compiler/src/main/kotlin/studio/script/compiler/lower/LoweringChoice.kt:89, bind/TargetHeads.kt (TargetCall.nested, splitArguments), bind/PhoneTargets.kt (sequence)

The split itself is right, but nothing in the module's own tests holds the unchanged bytes, and P51.06 edits the same files next.

Seen: Four single breaks each left all 363 tests of :script:compiler green: options with pins fall back to Target.Pick, the depth limit never grows, quotes no longer protect commas, an open sequence of one is allowed. The first of these changes 9 episode packs in 4 titles. I did not run :sim or other modules against these breaks. The 75 hostile targets named in the ledger are not in the tree as a test.

Mend: Commit the 75 hostile targets as a table test for TargetHeads, and one test that compares the pack hashes of the fixture titles with stored values, before P51.06 is joined.

**S01.8 · P51.05 · small** · docs/book3/ledger/s01.csv, row P51.05

The commit in the row cannot be opened by anybody outside the crew's computer.

Seen: git cat-file -t e7a7c03aa answers 'Not a valid object name'. git ls-remote shows only refs/heads/book3/s01 for this crew, and that branch does not contain it. The note says 'on s01-b', which was never pushed. The row is marked built, not done.

Mend: Push the work to a book3/ branch or take the row out until it is on book3/s01.

## S02

**S02.1 · P52.02 · serious** · engine/src/main/kotlin/studio/engine/vm/ResolveTool.kt:180 (World.message without a row number)

A wrong bubble is accepted as the right answer in every form except SetOf. Without a row number, the first bubble that contains the player's words wins, even when he marked another bubble that consists of exactly those words. The argued boards (cross, chain, exhibit, case) refuse a row number, so S02's repair by seq does not reach them.

Seen: Session with tool 'exhibit'. Bubble 1: 'nine was fine at the platform'. Bubble 2: 'fine at the platform'. Declared: Against(claim, Message('nine was fine')). The player attaches bubble 2. Result: routed, sent, option 0 taken, 0 misses. The same happens with Against(Phrase(.., 'platform')), Against(Details(..)) and Against(Sequence(..)), and with a bare Phrase or Details in 'search' without seq. Against(SetOf(..)) refuses it correctly. S02's tests aPhraseInOneBubbleIsNotTakenFromAnother and theDetailsOfOneBubbleAreNotTakenFromAnother pass only because they send seq. For Message and Sequence the same lookup already stands in 0b7fc8f42; Phrase and Details inherit it.

Mend: Line 180: candidates(target).firstOrNull() instead of bubbles(target).firstOrNull(), the same whole-bubble rule SetOf already uses. I tried it: all seven near misses are refused and the whole engine suite stays green. Add these cases to TargetWorldTest without seq. An older save that holds such an ambiguous answer would then replay as a miss; decide on that knowingly.

**S02.2 · P52.02 · serious** · engine/.../vm/ResolveTool.kt:62, engine/.../vm/Journal.kt:43, engine/.../session/ReplayCodes.kt:70 (ANSWER)

A saved right answer can become another answer after an ordinary text update. For argued tools with several accepted things in one option, the journal and the finished-episode codes now keep only a flat number across all options (Pick(n)) instead of the option. StructureHash does not count accepted targets, so an update that adds one accepted thing to an earlier option counts as TEXT and is replayed with shifted numbers.

Seen: Tool 'exhibit': option 0 accepts [pin, 'alpha'], option 1 accepts ['beta', 'gamma']. The player hands in 'beta two'; the journal holds Submit(0, Pick(2)) and option 1 is settled. The updated pack adds a Thread target to option 0: the structure hash is equal, the content hash differs. The replay settles option 0 with given=Thread. In a finished episode the codes [-13, 0, 2] settle option 0, so the attempts no longer match and History.replay drops the transcript of that episode; the old code [1] still settles option 1. In a running episode only answers whose words are not kept are affected (Message, Phrase, SetOf without a claim); finished episodes are affected for every argued tool.

Mend: Store the option and the place inside that option, for example [ANSWER, question, option, place], and the same pair in the journal. When the place no longer exists, keep the option and drop only 'given'. Add a test that extends an earlier option and replays.

**S02.3 · P52.02 · serious** · engine/src/main/kotlin/studio/engine/query/VisibleToolOptions.kt:103 (concrete)

The list that opens after misses hides the right option when a SetOf asks for fewer things than it names and one of them was never delivered. It then shows only the other options. The robot was repaired for this case, the player's list was not.

Seen: Tool 'exhibit', missLimit 1. Option 0: SetOf('alpha', 'beta', 'gamma', enough = 2). Option 1: a held pin. With all three lines delivered the list is [Option 0, Option 1]. With only 'alpha one' and 'beta two' delivered the list is [Option 1], although handing in these two by hand is accepted. withParts returns null as soon as one part has no counterpart.

Mend: Give concrete() its own arm for SetOf: keep the parts that are visible and return the set when at least 'enough' remain, as VmMoves.heldSet does. Test the list with one part missing.

**S02.4 · P52.02 · serious** · engine/src/main/kotlin/studio/engine/query/RevealedMessages.kt:170 (validMessage)

For tools that are not argued (search, timeline, leak, place and so on) the check that a message is visible looks only at a bare Target.Message. Wrapped in Phrase, Details or SetOf, a message from an old chat that the session refuses goes through and settles the question.

Seen: Mini title, row -2 of its archive thread, tools 'search', 'timeline' and 'leak', with and without a file directory. Submit(Message(archive, text), seq = -2) gives routed=false. Submit(Phrase(same message, first word)), Submit(Details(same message)) and Submit(SetOf(same message)) each give routed=true, sent=true. Ordinary live messages are not open to this, because a question is visible only once everything before it has been shown.

Mend: Walk through input.target.parts() and check every message inside by the same rule: its row must be visible, and an old chat must be opened. Refuse when the row cannot be named. Add the archive case for each form that holds others.

**S02.5 · P52.06 · small** · engine/src/main/kotlin/studio/engine/vm/PlayerPins.kt:51 (Execution.save)

The part of a pin is never compared with the row it belongs to. Anything can be kept as a 'part' of a visible row, including words nobody said, a line of a hidden old chat, or a post that was never shown.

Seen: Session with one bubble, 'the lamp was off', in row 1. SavePin(row 1, part = Phrase(Message('nobody said this'), 'nobody')), part = Message(archive thread, 'hidden') and part = PostTarget('post-9') were all kept, without a rejection. The row itself is checked; the part is not.

Mend: Before saving, require that a phrase or message part lies in the text of that row and that an asset part belongs to its body. Let S04, S06 and S09 add their own rule for posts and frames.

**S02.6 · P52.02 · small** · engine/src/main/kotlin/studio/engine/session/ReplayCodes.kt:70

A finished save of a title without any new table does not keep its old bytes. An argued question whose option accepts several things is now written as three numbers (-13, question, number) instead of one.

Seen: 120 played episodes at 0b7fc8f42 and at S02. Pack hash, structure hash, world hash and journal hash are equal in all 120. At 1dd7f874d, before save format 3, all running saves were byte for byte equal. In 12 of 120, all of them mini episode 2 (tool 'cross'), the finished save differs, for example 4 codes became 6. The other two titles are unchanged. At 2521d8282 every save also differs by the number 3, as planned.

Mend: Either name this as an accepted exception to 'every byte' in phase-52.md, or write the new code only when a pack holds a table or a new target. Settle it together with the shifted-number fault.

**S02.7 · P52.02 · small** · engine/src/main/kotlin/studio/engine/vm/TargetForms.kt:42 (String.folded), through kernel Fold.kt:42

Phrase accepts a different word when the two differ only in Devanagari vowel signs, in the currency sign or in a percent sign, because the fold drops them.

Seen: In one and the same message: declared 'पिता' (father) and marked 'पति' (husband) is accepted; also 'मेरा' and 'मेरी', '₹500' and '$500', '50%' and '50'. Three dots against '?!' is refused since the repair. Text in Latin letters is not affected by the vowel signs.

Mend: The player marks words that stand on the screen, so compare them case-folded with single spaces, without dropping marks and symbols. Keep Fold for typed search.

**S02.8 · P52.02 · small** · engine/src/main/kotlin/studio/engine/vm/WorldHash.kt:134

The world hash does not see what was handed in (Attempt.answer). Two worlds with different composed papers have the same hash, so the checks in CanonicalWalk and RouteFindings cannot notice that a replay lost or changed a paper.

Seen: One question with ClauseTerms. World A was given [saw], world B [saw, rain, ~wind]. The worlds are not equal, but WorldHash.of(A) == WorldHash.of(B).

Mend: Write the answer into the hash only when it is a ClauseTarget. Older titles then keep their hashes, and a lost paper shows.

**S02.9 · P52.02 · small** · engine/src/main/kotlin/studio/engine/query/ArgumentView.kt:206 (Target.liesIn)

The new rule 'a phrase or a panel is as visible as the thing it belongs to' has no test. It is correct today, but if it breaks, the board accepts phrases and details of things the player cannot see and nothing turns red.

Seen: I replaced 'inside.isNotEmpty() && inside.all { it.liesIn(sources) }' with 'inside.isNotEmpty()' and ran the whole engine suite at 2521d8282: 676 tests, 0 failed.

Mend: In ArgumentViewTest, attach a Phrase and a Details on a pin that is not held and on a message that is not shown, and expect a refusal, next to the existing case of an unheld pin.

## S08

**S08.1 · P62.03 · small** · docs/book3/ledger/s08.csv, commit column of all five rows

The commit column holds a search expression, :/^P62.03:, and not a commit hash. It points to whatever newest commit has that title, so a later commit with the same title would silently change the evidence.

Seen: Today git log -1 ':/^P62.03:' resolves to 75c05b75def7b6826e891c94f4b8426ccbe8761d, which is on origin/book3/s08. P62.01, P62.02, P62.11 and P62.12 are written the same way.

Mend: Write 75c05b75d for P62.03 and the real hashes into the other four rows. The mark done should count only from then on.

**S08.2 · P62.03 · small** · docs/book3/phase-62.md:96-98 against engine/src/main/kotlin/studio/engine/bench/Hearing.kt:101 and :116

The card still states other limits than the code and its test, and neither the card nor the ledger says that they were changed.

Seen: The card says a mark behind is a smudge while a louder layer above level 35 covers it, and that a turned head is silent past 85. The code hides a mark only while the voice is more than half as high and is silent from a turn of 81. Example: voice 50, everything else open, is a smudge by the card and CLEAR in HearingTest. Turn -83 on the right voice is a smudge by the card and SILENT by the rule. The new rule fits LayerMix (gain is the cube of level times share), and only the commit message gives the reason.

Mend: Rewrite the two sentences of the card with the real rule, because P62.07 and P62.16 will be written from it, and add 'limits changed to follow the mix' to the ledger note.

## S11

**S11.1 ·  · serious** · tools/book3/pure/logic/build.gradle.kts, the kotlin.exclude lines; build-logic/convention/src/main/kotlin/GateScope.kt:66 and ReleaseInspection.kt:1-28

tools/book3/p.sh fails for every module on origin/book3/joined and on every branch that has merged it, so no named JVM test can be run with it there.

Seen: Ran 'p.sh :script:model:test --tests *FloorPlanTest' on joined 02c7ddba1, and p.sh :script:model:test for the place tests on the s13 tip cf452b457. Both exit 1 in :logic:compileKotlin: "GateScope.kt:66 Unresolved reference 'CLOCK_TEST'" and "ReleaseInspection.kt:1 Unresolved reference 'artifact'". Both files are in the joined build-logic but not in the exclude list, while StudioClocks*, which defines CLOCK_TEST, is excluded. The same command works on cd00a7563, before s13 merged joined.

Mend: Add GateScope* and ReleaseInspection* to the exclude list, or let p.sh call STUDIO_PURE=1 g.sh as decision 10 says (I did not test g.sh). Run p.sh once after each join.

## S13

**S13.1 · P68.12 · small** · engine/src/main/kotlin/studio/engine/place/Places.kt:129-154 (asking, ends, names); script/compiler/src/main/kotlin/studio/script/compiler/bind/PlaceBinding.kt:252-256 (form)

A length declared with its two ends in the other order than the place's tape list is never recognised: the question does not appear in the place, and the correct measurement counts as a miss. The comment at line 146 says the order of the place makes both directions the same, but that holds only for the finger and not for the declared answer.

Seen: PlaceSample cell, declared target Sequence(gap-right, gap-left): Places.question returned null. Submitting Places.answer(cell, TAPE, [gap-right, gap-left]) left question 1 open. With two lengths where only the second is written backwards, the place shows TAPE, but measuring the second does not close the question. checkPlace accepts the reversed length: PlaceBindingTest stays green with the ends swapped at line 155. Not reachable from a title yet, because the Binder line is missing. The documented form set(..) of docs/bindings.md:354 is not known to TargetBinding.kt until S02's SetOf arrives. The ledger names that swap.

Mend: When SetOf is joined, use it in ends() and names() and let checkPlace refuse sequence(..) for a tape. Add a test with the declared ends in reverse order.

**S13.2 · P68.12 · small** · engine/src/test/kotlin/studio/engine/place/PlacesTest.kt:38-47 and 53-61; Places.kt:46, 60 and 72

PlacesTest does not hold three rules that the code gets right: a place must not appear ahead of what is revealed, a question must wait until the talk has stopped, and the cached table must belong to the current pack.

Seen: PlacesTest stayed green with each of these breaks, one at a time: line 60 reading state.view.raw.inventory.pins.keys instead of visiblePins().held; line 72 checking state.interaction instead of state.decisionContext; line 46 'of(pack)' always true, so the table of an earlier episode is kept for ever. Every test plays at Pace.INSTANT and always with the same room. Controls did turn red: opening an unheld pin, and a reading in the order of the finger.

Mend: Add one test at normal pace that asks held() and question() while the pin row is still unrevealed, and one that plays two packs with different rooms in a row.

**S13.3 · P68.03 · small** · tools/place/rooms/storeroom.py:6 and 11

The room script crashes when started the way its own usage line says.

Seen: 'python tools/place/rooms/storeroom.py r.blend' gives "ModuleNotFoundError: No module named 'house'" at line 11, because house.py lies one folder higher. With PYTHONPATH=tools/place it saves the file. test_storeroom.py does not notice because it imports the room as a module. docs/places.md presents this script as the example to copy.

Mend: Put the parent folder on sys.path at the top of the room script, or write the working command into the usage line, and start the script once as a process in the test.

**S13.4 · P68.03 · small** · tools/place/test_storeroom.py:70-80 (measure test) and 45-51 (rules test)

The measure test checks only distances between tape points, not that the points lie on the crate or the hatch, and several parts named in the pocket's sentence are not tested. The shipped room itself is right: I printed the coordinates and they match.

Seen: All 4 tests stayed green with each of these breaks: crate tape points moved 50 cm beside the crate; hatch tape points moved 100 cm beside the hatch; the ceiling under the hatch closed, so the hatch cannot be seen from below; the window left out; the loft laid over the whole room instead of half; the touch point of 'square' moved to (300, 100), far from the square. A control break, the shelf without its back, did turn red.

Mend: Compare each tape point with the corner of its part from corners(), look up through the hatch from the ground floor, and assert the window and the size of the loft.

**S13.5 · P68.02 · small** · tools/place/house.py:58-80 (faults) and 177-206 (wall); docs/places.md section 'Six rules, checked before anything is baked'

faults() passes scenes that break the written rules, and a door wider than its wall makes the wall grow instead of being refused.

Seen: wall (0,0)-(400,0) with door('entry', 380, 90): the wall mesh reaches 470 cm and faults() returns []. A door starting at -50, a window overlapping a door, and a door 400 cm high in a level of 250 cm also return []. Template with 'north' removed: [] although rule 1 asks for one. Level without 'height': [] although rule 3 asks for it. Thing without any material: []. An Empty named wall.x raises AttributeError, and a wall lying flat raises ValueError 'max() iterable argument is empty', instead of a sentence.

Mend: Refuse in wall() an opening outside 0..length or 0..height, or one that overlaps another. Let faults() check north, height and a missing material, and name a wall without upright faces instead of raising.

**S13.6 · P68.02 · small** · tools/place/test_house.py; tools/place/house.py:213-242 (spot, stand, tape)

No test holds rule 5 that a stand's own y axis looks where the person looks, so a mirrored facing would go unnoticed.

Seen: With turn=-facing in stand() both test_house and test_storeroom stay green. In test_house, tape and spot origins left at the world's origin also stay green; for the tape test_storeroom does catch it. The present code is right: the four stands of the store room read back as 318, 77, 262 and 27 degrees, as asked.

Mend: Read facing and origin of one stand, one spot and one tape point back out of the template and compare them with the numbers asked for.

**S13.7 · P68.09 · small** · script/model/src/test/kotlin/studio/script/model/story/PlacesTableTest.kt:57-75; PlacesTable.kt:37-38; PlaceFaults.kt:19-30

Only a broken place is tested, never a broken plan. Two rules of the place check are held by no test either.

Seen: PlacesTableTest, PlaceRefTest and FloorPlanTest stayed green with each break: planEntries() ignoring FloorPlan::faults; the check for a reach of zero or less switched off; the check for a point above or below its floor switched off. Controls turned red: a wrong row name, and empty tables written into the pack.

Mend: Add one broken plan among three to the test, and one spot with reach 0 and one with up = height + 1 to everyFaultNamesItsPart.

**S13.8 · P68.09 · small** · script/model/src/main/kotlin/studio/script/model/scene/PlanFaults.kt:25 and 26; PlaceFaults.kt:15-17

An absurdly wide opening passes the check through integer overflow, and a place whose labels are empty is taken as sound.

Seen: Wall of 100 cm: door start 0 width 101 is refused, but start 50 width 2147483647 and start 2147483600 width 100 give no fault, because start + width turns negative. The same entry survives placeEntries() and planEntries(). PlaceRef with label "" and a spot with label "" give faults() = []. PlaceBinding does check labels, but P68.05 of the work order expects faults() to report missing labels.

Mend: Compare 'width > length - start' after the sign checks. Decide whether faults() names empty labels, or correct the sentence in P68.05.

**S13.9 · P68.01 · small** · script/model/src/main/kotlin/studio/script/model/scene/PlanSight.kt:44-54

Two edge cases of the line of sight give a wrong answer. A thing exactly on a wall is also seen from behind the wall, and an eye exactly in line with a wall sees through its whole length. P68.01 is only marked built, but 54, 65 and 70 will use this rule.

Seen: Wall (400,0)-(400,400): sees((700,200),(400,200)) is true, and so is sees((100,200),(400,200)), although the comment at line 52 speaks of 'its own side'. An eye on the wall sees both rooms. Partition (400,100)-(400,300): sees((400,0),(400,400)) is true, while (399,0) to (401,400) is false. The other hostile cases were right: facing 359, 0 and 1 across the top, a line through a corner where two walls meet, and the edges of a gap to the centimetre.

Mend: Block the view when eye and target are collinear with a wall and the wall lies between them. For things on a wall, say in the contract that they need a side, or place them one centimetre into their room, and add both cases to FloorPlanTest.

## S14

**S14.1 · P70.03 · serious** · engine/src/main/kotlin/studio/engine/sitting/RecordLines.kt:47 and :51; SittingBook.kt:55; RoomSpeech.kt:23-27

The record names a person whom the story still hides. Voices masks an unknown number, but the record hands the screen the real contact id in Line.by and in SittingView.speaker.

Seen: Probe on the crew's own Room fixture. Input: enter(second), an UNKNOWN_NUMBER thread behind which Nell writes, then nell says "I will tell you.", with a sitting over that line. For this message Voices gives "number:second-line" and label null. For the same message SittingBook.view gives speaker = nell and record.lines[0].by = nell. The same happens in the room: a seat with names ["Nell", "The woman in grey"] and the beat `The woman in grey: "You do not know me."` gives who = nell. The binder puts every cast alias into those names. SittingBook already empties Seat.names because they "can say who hides behind a number", yet by and speaker still say it. No test covers it. RecordPage is not yet fed from by, so nothing is on a screen today.

Mend: Take the speaker of a record line through the same rule as Voices: in a masked thread give no contact id, only the visible number. In the room keep the name the beat really used beside the id, and show that name. Add a test with the `second` thread and one with an alias.

**S14.2 · P70.02 · serious** · engine/src/main/kotlin/studio/engine/sitting/Voices.kt:61-71 (pin), through engine/query/PinOrigin.kt:27-36

A pin carried from an earlier episode loses its sender. If it was cut from an unknown number and the writer declared its voice, the bench says the hidden name. If nothing is declared, two pins of one person count as two voices.

Seen: Probe 1: inventory carried in with P02, source message(caller-line, 10:03, "Ask her"), grantedSeq 4, declared {P02 = nell}, caller still an unknown number. Voices.of(Pin P02) = "nell" and label = "Nell"; in the episode where the pin was cut the same call gives "number:caller" and no name. Cause: pinOrigin looks for the message only in the running episode and returns null, so the declared name wins, although the comment at line 69 says it must not. Probe 2: carried P01 and P02, both cut from thread nell: ChainVerdict.of(voices, 2) = Stands, not SameVoice. VoicesTest has no carried pin. docs/book3/bind/sitting.md promises the writer that a pin speaks with the message it was cut from.

Mend: When the message is not in this episode, use the thread kept in PinState.source: a masked thread or an UNKNOWN_NUMBER member stays a number, a chat with one other person gives that person. Test both with Carry(inventory).

**S14.3 · P70.03 · serious** · engine/src/main/kotlin/studio/engine/sitting/RoomSpeech.kt:12 and :26

A quoted sentence can differ from what was said: every quotation in a beat is joined into the first speaker's mouth.

Seen: spoken("Nell: \"I closed.\" Chair: \"You are lying.\"") gives Nell the words "I closed. You are lying.". spoken("Nell: \"I closed at six.\" The sign on the door says \"open\".") gives "I closed at six. open". The compiler lets such a beat through: a scene line `* Nell: "I closed at six." The sign on the door says "open".` lowers to one Narrate beat with exactly that text. Book 2's own reading, HeardSpeech (P30.08), which is meant to replace this one, takes only the first quotation and calls the rest the tail, so records would also change on the day it joins.

Mend: Take only the first quotation, as HeardSpeech does. If a second one is wanted, let the compiler refuse or warn about a beat with more than one quotation or a second `Name:` inside a sitting.

**S14.4 · P70.03 · serious** · engine/src/main/kotlin/studio/engine/sitting/RoomSpeech.kt:22-25; docs/dsl.md section 7.6, forms 2 and 3

Words spoken in the room are silently missing from the record when the writer uses two ordinary forms of the script: a continued quotation and a lead before the name.

Seen: I compiled an option in a scene: `Nell: "I closed." · "Then I went back." · A long pause. Nell: "I took the bag."`. It lowers to three Narrate beats: `Nell: "I closed."`, `"Then I went back."`, `A long pause. Nell: "I took the bag."`. Those three shapes through recordLines give one line only, the first. The other two are lost without any problem from the compiler. Exit gate 3 of Phase 70 wants one line for every spoken line, and P70.06 answers the last line the other side said, which would then be the wrong one.

Mend: Read a bare quotation as the previous speaker of the same outcome and accept a lead sentence before the name, or have the sitting check refuse both forms inside a sitting and say so in docs/book3/bind/sitting.md.

**S14.5 · P70.03 · serious** · engine/src/main/kotlin/studio/engine/sitting/RecordLines.kt:34-36

The record stays empty when the sitting opens with a line in the room and the testimony comes as messages in a thread, which is how the crew's own binding example is written.

Seen: I compiled STORY of SittingBindingTest: the sitting is 4..12, op 4 is Narrate "All rise" in the scene, op 5 enters thread nell, ops 6 and 11 are Nell's two statements there, and the floor of the block even begins at message(nell, "I closed"). The same sequence through SittingBook.view gives record.lines.size = 0. The home of the record is the context of the first row, so everything said in the thread is dropped as if it were a text under the table. The compiler reports nothing.

Mend: Let the block name the place of the record, or count the threads of its floors and moves as home. At least make the compiler warn when a seated person speaks between from and until in a place the record does not keep, and write the rule into docs/book3/bind/sitting.md.

**S14.6 · P70.02 · small** · engine/src/main/kotlin/studio/engine/sitting/Voices.kt:139-145 (shownMessage)

A short message gets the voice of an earlier, different speaker, so the bench can name the wrong person.

Seen: In group desk Nell says "Now I know nothing." and then Chair says "No.". Voices.of(Message(desk, "No.")) = "nell", expected "chair". The lookup takes the first message that contains the folded letters "no". The machine's own lookup (ResolveTool.kt, World.message) does the same, so the two agree, but the bench would call Chair's word Nell's.

Mend: Take a message whose whole folded text equals the fragment first, and only then one that contains it, or carry the row number of the chosen message.

**S14.7 · P70.02 · small** · engine/src/main/kotlin/studio/engine/sitting/Voices.kt:50-53 and :73

The rule "no label is ever a hidden name" does not hold for a paper declared directly with a contact.

Seen: Voices(frame(revealed = 0), {letter = nell}): of(File letter) = "nell" and label = "Nell", although nothing of the episode has been revealed. The comment on label says "A name he has already seen", but nothing checks it. noNameThatTheWriterDeclaredTooEarlyIsEverUsed tests files only through a pin that is not held yet. The binding page explains the pin road for unknown numbers and not for papers.

Mend: Say in docs/book3/bind/sitting.md that a contact's name on a paper is spoken at once and that a pin must stand there while the author is still a secret, or give no label for a contact the player has not met.

**S14.8 · P70.03 · small** · engine/src/main/kotlin/studio/engine/sitting/RoomSpeech.kt:26

A quotation inside a quotation loses its closing mark at the end of a sentence.

Seen: spoken with the beat Nell: “He said "go"” gives: He said "go (last mark gone). The beat Nell: "He told me “go”" gives: He told me “go (last mark gone). trim removes every kind of quotation mark from both ends.

Mend: Use the matched group of the expression in place of value.trim(...).

**S14.9 · P70.02 · small** · engine/src/main/kotlin/studio/engine/sitting/Voices.kt:40, :73, :81

A file whose id equals a contact id is counted as that person's word.

Seen: With nothing declared, of(File("nell")) equals of(a message written by Nell): both are "nell", so a photo with the id nell beside a message of hers would be refused as one voice. AssetId and ContactId are both plain strings here and only numbers carry a prefix. In the art and document ids I could count in the two titles there is no such clash today.

Mend: Give papers and threads a prefix of their own, as numbers have, or let the binding refuse a file id that is a contact id.

**S14.10 · P70.03 · small** · engine/src/main/kotlin/studio/engine/sitting/Proceedings.kt, beatsOnScreen, branch OpContext.InThread

The branch that puts falling beats of a narration in a thread on the record is not tested.

Seen: I changed `is OpContext.InThread -> releasingBeats(context)` to `null` at b596164fe and ran all tests of studio.engine.sitting again with --rerun: 30 tests, 0 failed. The scene branch is tested by aBeatIsWrittenAsSoonAsItHasFallen.

Mend: Add the same test with DirectorState.threadBeats and the focus on the thread, plus one with the phone locked, where nothing may appear.

**S14.11 · P71.02 · small** · engine/src/main/kotlin/studio/engine/paper/StatementReader.kt:58-59

A page that was pushed back and is signed again unchanged is sent and then refused by the machine, while sign reports SENT.

Seen: On the Desk fixture I wrote only the day and signed, the officer refused, I reopened the page and signed it as it was: the submit fails with ENGINE_INPUT_INVALID and the officer says nothing. By line 59 sign returns SENT whenever routeAnswer is true, so the screen would show a signature with no reaction. The crew knows the cause (s14-ask.md, S02 point 1, item 3, patch waiting), but the ledger row of P71.02 does not mention it.

Mend: Take in the S02 patch and add this case to StatementReaderTest. Until then name the dependency in the ledger row.
