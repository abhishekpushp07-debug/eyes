# Second audit, 29 December

Independent readers of the CTO, one for each crew (decision 49). Every point was seen by the reader himself. A serious point is looked at once more by a second reader;
until that stands here, mend it as it is written, and say so if you find that it is wrong. A pocket under **Confirmed** may be marked `done` with "confirmed by AUDIT-2", if what it stands on is `done`.

## S01

**Confirmed:** P51.07, P51.08, P51.09, P51.10

**S01/1 · P51.14 · serious** · script/compiler/src/main/kotlin/studio/script/compiler/report/BranchMap.kt:47 and report/RoadStates.kt:79-87

The map says 'can never be reached' about the passage for a player who lets a timed question run out. It never looks at deadline or onTimeout, which stand in the pack's direction.

Seen: A small title compiled through Emitter: question 'Which door?' with answers Left {LEFT} and Right {RIGHT}, then % IF -LEFT-RIGHT at line 7, and deadline = 10 in the binding file. The engine takes Input.Timeout, closes the question without an answer and plays line 7. The page says '1 passage can never be reached. Episode 1, line 7 can never be played'. The same happens with resolve = retry and onTimeout on the wrong answer: % IF -RIGHT is called closed and is played. The robot offers no Timeout move, so no campaign shows it either.

Mend: Give RoadStates the choice.<pc> direction. With a deadline and no onTimeout keep the state from before the question. With onTimeout let that answer settle the question, even when it is a wrong one. Test it against the engine with Input.Timeout.

**S01/2 · P51.14 · serious** · script/compiler/src/main/kotlin/studio/script/compiler/report/RoadStates.kt:39 and :43

Passages are called closed when the player answers an optional question, or a proof he set aside, only after another answer. Optional questions are dropped without a last fold when they close, and proofs with patience are never kept as open.

Seen: Script A: optional 'Look in the drawer' {F}; % IF -F with a question {X} inside; then a scene line that closes the optional one; then % IF F+X at line 15. Script B: a proof question {F}, PROOF PATIENCE with closesAt 12; % IF -F with a question {X} inside; then % IF F+X at line 15. Both compile. Searching all inputs, the engine plays line 15 in both. The map answers '1 passage can never be reached' both times.

Mend: Fold a loose question into the states also at the moment it closes. Treat every question the player can set aside (InteractionDef.dismissible) like an optional one. Add OPTIONAL with closesAt and PROOF with PATIENCE to the random seasons of BranchRoadsTest.

**S01/3 · P51.14 · serious** · sim/src/test/kotlin/studio/sim/BranchRoadsTest.kt:92-108 (Draft.ask makes only CARD questions with COMMIT or RETRY)

Two rules of the map can be removed and every test stays green: optional questions that are still open, and a proof nobody gives.

Seen: Break 1: RoadStates.kt:43 'loose.add(def)' removed. All three tests of BranchRoadsTest and both of BranchMapTest green. Break 2: 'proof ||' removed at line 87. everyRoadOfMiniIsOpen, noRoadThatTheRobotPlaysInALongSeasonIsCalledClosed and BranchMapTest green; the random test was red in that run only because of another break. Removing endings() or the flags of repeated mistakes did turn the random test red.

Mend: Let Draft also make PROOF, OPTIONAL and timed questions, and compare them with the exhaustive search of the engine as now.

**S01/4 · P51.06 · serious** · script/compiler/src/main/kotlin/studio/script/compiler/bind/TimeHeads.kt:50 and bind/ReadingHeads.kt:53, :82, :84

A clip, file, post or comment that does not exist is accepted as the right answer without any message, so the player can never give that answer.

Seen: In a copy of mini I changed the target of one answer to FIND to moment(no-such-clip, 310), then stretch(no-such-clip, 3, 9), thing(no-such-clip, door, 3), detail(no-such-file, made), post(nowhere) and comment(nowhere-3). For all six: no problem in the check, the debug build is written, and the release build names none of them. file(nowhere), line(nowhere, 2) and hotspot(nowhere, x) are refused at line 50, as they should be. The same happens in a Target field of a story table, although docs/bindings/README.md promises that a Target is checked. The robot submits the declared target, so it cannot notice.

Mend: Count the clip or file of these heads as a used file with its line, as @Shows does. Then a missing one gives the usual warning in debug and stops a release. Check regions, posts and comments against their tables, or say in targets.md that they are not checked yet.

**S01/5 · P51.06 · serious** · script/compiler/src/main/kotlin/studio/script/compiler/bind/ReadingHeads.kt:88 (String.holds)

phrase(..) accepts words that do not stand in the message when only vowel signs or the currency sign differ. This is decision 42, not yet applied in the compiler.

Seen: The message in mini became '23:49 Nell: Please यह मेरे पिता का घर है। Rate ₹500.' Six rows with phrase(message(nell, 23.49, "Please"), ..) were read. The words पति, पता and $500 were accepted just like पिता and ₹500, with no problem in the file. Once the engine compares marked words as they stand, such a question cannot be answered.

Mend: Compare the words as they stand, levelling only capitals and spaces. Target.Message keeps only folded text, so read the words from the script line itself. Test one Devanagari pair and one currency pair.

**S01/6 · P51.06 · serious** · script/compiler/src/test/kotlin/studio/script/compiler/TargetHeadsTest.kt:47-65 (theFormsReadAsTheyAreShown)

The values of several new heads are checked by no test, and no test in :script:compiler holds the card's 'its target matches itself'.

Seen: Four breaks left all other tests green. stretch(.., 4) loses its tolerance. post(..) returns a comment. detail(asset, field) returns the asset name as the field. clauses(came, ~alone) loses the mark of the struck line. The test only asks that detail, clauses, post and comment are not null, and never reads a stretch with a third number.

Mend: For each head compare the whole target that its example gives, the fourth number of stretch included, and submit that target to itself.

**S01/7 · P51.02 · serious** · script/compiler/src/main/kotlin/studio/script/compiler/read/TitleWalker.kt:30 and :65

Not mended, S01.2: a misspelled file name in book/ makes the whole table disappear without a word. The same is true for files under assets/ (decision 29).

Seen: With a table named things registered I wrote a broken file at book/Things.toml, book/things_two.toml, book/things.tml, book/things.toml.txt, book/s1/things.toml, books/things.toml and Book/things.toml, and at assets/clip/e1/Gate.mp4, assets/clip/gate.mp4 and assets/img/e1/x.png. Not one of the ten gave a problem. The rest of the pocket holds: a place one byte over 3 MB, a clip over 8 MB and a name with an underscore each turned a test red, and a new book file made compileTitles run again.

Mend: Report every regular, non-hidden file under book/ and assets/ that fits no road, with its path. Warn once about a folder named books or Book.

**S01/8 · P51.11 · serious** · tools/book3/second/run.sh on 027dc974d; docs/book3/ledger/s01.csv, row P51.11

The second-system compile is red on the published commit, although the ledger row says exit 0.

Seen: A clean checkout ended with exit 1 and about 60 error lines: StructureHash.kt:29 (toSortedMap), PlanSight.kt:10-13 (StrictMath), seal/Invitation.kt, KeyRing.kt and PackSignature.kt (javax.crypto, java.security, Base64), and ReplayCodes.kt:189. A java.nio.file.Path planted in :engine and a java.time.Instant planted in :kernel are named with their lines, but the exit code is 1 with and without them, so nobody would notice a new one. The counts in ground.md are right: 551 done, 27 waiting for a phone, 47 waiting.

Mend: Add the missing types to standin/ or move the seal files out of the shared modules, until the run gives exit 0 again. Run it at every join and set the row back to built until then.

**S01/9 · P51.05 · serious** · docs/book3/ledger/s01.csv, row P51.05; sim/src/main/kotlin/studio/sim/

Not mended, S01.8: the work of P51.05 is still on no published branch and cannot be checked.

Seen: git answers 'malformed object name e7a7c03aa'. The server shows only refs/heads/book3/s01 for this crew. MoveSource.kt, MoveSources.kt and MoveSourcesTest.kt do not exist on it. The row still says built.

Mend: Bring the work onto book3/s01, or take the row out until it is there.

**S01/10 · P51.14 · small** · script/compiler/src/main/kotlin/studio/script/compiler/report/BranchMap.kt:82 and report/RoadStates.kt:43

Two smaller untruths. A flag that only a lock-screen widget asks for is listed as 'set and never asked for'. A passage that needs an optional question from another passage counts as reachable although it is not.

Seen: 1. title.toml with [[phone.widgets]] condition = "LEFT" and an answer {LEFT}: the page says 'LEFT is set and never asked for'. 2. Built operations: question {A} or {B}; IF A holds an optional question {F}; then IF F-A. No sequence of inputs reaches it, and the page says 'Every passage can be reached'. From the code only: conditions in story tables (FlagExpr in Sittings, Threads, EndingTable) are not counted as readers either, which will matter once those tables are registered.

Mend: Count widget and indicator conditions and every FlagExpr in the tables as readers. Keep an open question only in the states of the road that asked it.

**S01/11 · P51.01 · small** · script/compiler/src/main/kotlin/studio/script/compiler/bind/StoryReader.kt:153 and :167

Not mended, S01.5: a moment typed as a bare number is accepted and becomes a minute of the year 1970.

Seen: A row with moment = 1405 in a StoryInstant field of e1.bind.toml: no problem, both episodes compile. The text "28 Feb 2028" without a time is refused at its own line.

Mend: Refuse a number for studio.kernel.StoryInstant and show the form "28 Feb 2028, 23.49".

**S01/12 · P51.01 · small** · script/model/src/main/kotlin/studio/script/model/ir/IrSerializers.kt:26 and script/compiler/src/main/kotlin/studio/script/compiler/bind/DecodedAt.kt

Mended in part, S01.3: the line is right now, but the message tells the writer nothing, and only the first of several such faults appears.

Seen: clock = "25.10", ifFlags = "kept left", date = "soon" and film = "Not An Id" are each named at line 65, where they stand. The messages were 'Invalid studio.kernel.StoryClock', '..FlagExpr', '..StoryDate' and '..AssetId'. My probe used its own readers with the same wording as TextCodec. A row with a wrong clock and a wrong condition shows only the clock.

Mend: Say what to type, for example: a time of day, as in "23.49". Check these values in StoryReader.scalar, so that every fault shows at once.

**S01/13 · P51.03 · small** · script/compiler/src/main/kotlin/studio/script/compiler/bind/StoryTables.kt:3-8 (imports)

Not mended, S01.6: two crews that add their one line under their own number still get a merge conflict in the import lines.

Seen: git merge-file on two copies of StoryTables.kt, one with a row and import under 52 and one with a row and import under 53: one conflict, in the import block. The ledger row of P51.03 does not mention the trial that the card asks for.

Mend: Name the table in its row without an import, or give each phase its own file. Then note the trial in the ledger.

**S01/14 · P51.04 · small** · script/compiler/src/main/kotlin/studio/script/compiler/lower/LoweringChoice.kt, bind/TargetHeads.kt, bind/PhoneTargets.kt

Mended in part, S01.7: three of the four breaks named there still leave every test of :script:compiler green.

Seen: Green: options with pins fall back to Target.Pick, the depth limit never grows, an open sequence of one is allowed. Only 'quotes no longer protect commas' is noticed now, by the span example in TargetHeadsTest. Neither the 75 hostile targets nor a comparison of pack hashes is in the tree.

Mend: Commit the hostile targets as a table test, and one test that compares the hashes of the fixture packs with stored values.

**S01/15 · P51.07 · small** · script/compiler/src/main/kotlin/studio/script/compiler/sem/NoteReader.kt:138-140, :179 and :120

Some misspelled notes are read as something else without a word, although the card promises one problem for each malformed form.

Seen: 'PHONE: Nell, 25.10' and 'PHONE: Asha, 9.75' are accepted and the time is dropped, while 9.05 in the same place counts as a time. 'REAL TIME: from 09:14 to 09:10' becomes 86160 seconds, almost a day. 'LOCKED: G0201, opens at chapter 5' loses its chapter. 'HOW: film V0101, from 9 to 11' means the whole film. 'HOW: Film V0101, second 9 to 11' and HOW: search with curly quotes count as free words.

Mend: When the part after the comma looks like a time, a chapter or seconds and cannot be read, answer with the right form. Refuse or question a real-time span longer than an hour.

**S01/16 · P51.08 · small** · script/compiler/src/main/kotlin/studio/script/compiler/sem/Present.kt:44 and resolve/MediaTags.kt:157-160

Two ordinary typing habits change the story in silence: curly quotes around a spoken answer, and a film tag without the space after its comma.

Seen: mini with quotedSpeech = true and an answer written with curly double quotes: say = null, so nothing is sent, and there is no message. The straight-quoted answer beside it is said. '[video,1.24] the gate' stays in the bubble as plain text and gives no warning, and so does '[videos, 1.24]', while '[video 1.24]' and '[voice note,0.38]' do warn.

Mend: Accept curly double quotes in wholeQuotation. In looksLikeMedia take the word up to the first character that is not a letter.

**S01/17 · P51.09 · small** · script/compiler/src/test/kotlin/studio/script/compiler/BigFixtureTest.kt; nothing in sim/src/test names big

The card's check '400 robot runs without a stuck state' is held by no test. No test in the tree plays big.

Seen: A search for the fixture finds only BigFixtureTest, which counts and compares bytes. The claim is true today: my own Playtest gave 400 of 400 ended and 444 of 444 sides played.

Mend: Add the 400 runs to a test in :sim, together with the comparison against the branch map.

**S01/18 · P51.10 · small** · script/compiler/src/main/kotlin/studio/script/compiler/emit/Placeholders.kt:164

No test notices when a file of another kind passes for the one a table asks for.

Seen: With 'it.kind == kind &&' removed, so that a picture named like the film satisfies a clip field, all tests of :script:compiler that ran stayed green on this point.

Mend: In StoryAssetsTest name an existing picture in a clip field and expect the placeholder in debug and the error in a release.

## S02

**Confirmed:** P52.04, P52.05, P52.07

**S02/1 · P52.06 · serious** · engine/src/main/kotlin/studio/engine/vm/PlayerPins.kt:58 (Execution.save, row.yields), added by d6dc47ab6

The mend of S02.5 also runs on replay. If an ordinary text update corrects the words a player had marked, his running episode restarts from the beginning and the chat of a finished episode disappears.

Seen: Probe: the player keeps Phrase("the lamp was of", words "lamp") from row 2. The update changes the bubble to "The lamp was off." and the structure hash stays equal. Running save: notice EPISODE_RESTARTED_BY_UPDATE, inputs 2 to 0, chat empty. Replayer on the new pack: Rejected at index 0, "The part is not in the item"; on the old pack: Finished. The same happens with Details(line), and also when the pin had been dropped again before the update. Finished episode: chat rows 3 to 0. Control with a whole-row pin: the rows stay. The check is not in base 0b7fc8f42.

Mend: Check yields only when the player keeps the pin live (Vm.apply), not in applyRecorded. On replay, if the part no longer fits, keep the row as a whole-row pin. Add a test that rewrites the marked words below a running save and below a finished episode.

**S02/2 · P52.02 · serious** · engine/src/main/kotlin/studio/engine/vm/Journal.kt:39 and :53-59 (asReference, hasText)

A right answer without words of its own (File, Thread, Time, Moment, Against a message) is journaled as the raw target, not as option and place. After an update with the same structure hash the running episode restarts, or the answer silently moves to another option. This is against decision 43.

Seen: Probes with equal structure hash. (1) exhibit, option 1 accepts [File, "gamma"], the player gives the File, the update leaves the file out: EPISODE_RESTARTED_BY_UPDATE, inputs 1 to 0. Same with Thread. (2) The file moves to option 0: settled 1 to 0, notice null. (3) timeline, answer 11:10-11:20 for option "Late" (11:00-12:00): narrowed to 11:30-12:00 restarts; "Early" widened to 10:00-11:30 gives settled 1 to 0, notice null. (4) film Moment with within 10 changed to 3: restarted. (5) cross, Against(claim, "beta two"), message rewritten to "beta too": restarted. A finished episode keeps the option correctly (codes -13,0,1,0).

Mend: Write every accepted answer as Pick(option, index) plus what the player gave, whatever its form. Then hasText is needed only for misses. A recorded miss that no longer fits should stay a miss and not reject the journal. Extend GivenAfterUpdateTest with File, Thread, Time, Moment and Against.

**S02/3 · P52.02 · serious** · engine/src/main/kotlin/studio/engine/query/ArgumentView.kt:142 (visibleFragment) with vm/ResolveTool.kt candidates()

S02.1 is still open for voice notes. The board offers a voice note without its transcript, so the whole-bubble rule never matches and the first bubble that contains the words wins. A wrong note is accepted, and a right one can be impossible to hand in.

Seen: Tool exhibit with two voice notes of 10 s. The board offers "voice note 0:10 " for both. First declared, player attaches the second: accepted, settled=0. Second declared, player attaches the second: MISS, every time. In exhibit and in cross: bubble 1 is the text "Listen to the voice note 0:10 again" (declared as "listen to"), bubble 2 is a voice note; attaching the voice note is accepted with settled=0. visibleFragment stood like this in base 0b7fc8f42 already, but the audit point covers it.

Mend: Let the board hand in the row number with the fragment (Submit already has seq), or compare a whole media bubble by visibleFragment and prefer the row that was attached. Add a test with two voice notes of equal length.

**S02/4 · P52.02 · serious** · engine/src/main/kotlin/studio/engine/session/ReplayCodes.kt:115-117 and :165, read back at :238

The papers of a finished answer are stored as a place in title.files. When a new version lists one more file before it, the finished episode shows a paper the player never laid. The LAID code belongs to S15, the ReplayCodes file to S02.

Seen: Probe: a case answered with File(files[1]) gives codes [-17,0,2,-13,0,0,-1,0]. Read back with the same title the answer holds files[1]. Read back with one more file in front of the list it holds files[0], with no notice. Option and result stay right. Thread numbers in the SAVE and BOOKMARK codes shift the same way when a conversation is added in front (behaviour from Book 1).

Mend: Keep a file, line or log row by the hash or the text of its FileId, not by its place, or have the compiler refuse a new file before an old one. Add a test that puts one file in front below a finished episode.

**S02/5 · P52.02 · serious** · engine/src/main/kotlin/studio/engine/query/VisibleToolOptions.kt:111-125 (shownSet, line 120)

S02.3 is still open when the missing part is not a message. In a set where fewer things are enough, a pin not held, a file not revealed, or Details of such a pin hides the whole right option from the list for the screen reader.

Seen: SetOf(alpha, beta, Pin(later), enough=2) with alpha and beta shown and the pin not held: the list holds only the other option. Handing in alpha and beta by hand is accepted with settled=0. aSetThatNeedsFewerThingsIsListedWithoutTheMissingOne only leaves out a message.

Mend: In shownSet drop every part the player may not hand in yet (unheld pin, unrevealed file, Details or Phrase on one) before counting against enough, with the same check submitAnswer uses. Extend the test with a pin and a file.

**S02/6 · P52.02 · small** · engine/src/main/kotlin/studio/engine/vm/Journal.kt:29-50 (Pick index inside one option)

Inside one option the shown answer can still change after an update. The option stays right, but the thing named as handed in is another one. phase-52.md says an update that takes the answered one away moves no answer; the test only removes the last one.

Seen: Option accepts [beta], the update makes it [alpha one, beta]: given() becomes "alpha one", which was never handed in. Option accepts [beta, gamma, alpha], the answer was beta, the update makes it [gamma, alpha]: given() becomes gamma.

Mend: Either store a short hash of the accepted target beside the index and show only the option when it differs, or limit the sentence in phase-52.md to things added or removed behind the answered one.

**S02/7 · P52.02 · small** · engine/src/main/kotlin/studio/engine/vm/Targets.kt:42 (Message.contains)

S02.7 is gone for marked words, but whole bubbles are still compared with the search fold, so a different word or another currency is accepted.

Seen: Declared "मेरे पिता", the player attaches the bubble "मेरा पति": accepted. Declared "₹500", he attaches "$500 more": accepted. The compiler folds the declared text too (bind/PhoneTargets.kt:41).

Mend: Compare with asItStands from TargetForms.kt when the declared words keep signs, or have the compiler report two bubbles of one thread that differ only by the fold. If it is meant to stay, write it down as an exception like S02.6.

**S02/8 · P52.02 · small** · engine/src/main/kotlin/studio/engine/vm/ResolveTool.kt:145 and :152

Two rules for sets have no test that notices when they are gone.

Seen: Break 1: line 145 'if (rows.size < lines.size) return null' removed. Break 2: line 152 'candidates(part)' replaced by 'bubbles(part)', so a phrase inside a set loses the whole-bubble rule. All 860 tests of :engine:test ran; neither break turned a test red.

Mend: Add to TargetWorldTest: a set of two loose lines that fit only one bubble must miss, and a set holding a Phrase of a whole bubble that a longer, earlier bubble contains must take the right row.

**S02/9 · P52.06 · small** · engine/src/main/kotlin/studio/engine/session/ViewState.kt:172 and :165, session/MountedControls.kt:45

Three rules of the new player fields can be removed without a red test: the limit for looks and laid, the limit in withLook, and creditsSeen being written only once it is set.

Seen: Breaks: 'require(maxOf(looks.size, laid.size) <= MAX_ENTRIES)' removed; '|| looks.size >= MAX_ENTRIES' removed in withLook; EncodeDefault of creditsSeen set to ALWAYS. All 860 tests of :engine:test ran and none noticed. The map 'alone' in SavedPlayerTest.eachFieldIsWrittenOnlyOnceItIsSet lists nine fields and not creditsSeen. Without the limit in withLook, the require in ViewState.Player would throw at the 4097th look (from reading).

Mend: Add creditsSeen to 'alone', a crowd case for looks and laid to aDamagedFieldIsACorruptSaveAndNeverAnException, and one look too many to aLookIsKeptOnThePhoneInHandAndNeverPlayed.

**S02/10 · P52.06 · small** · engine/src/main/kotlin/studio/engine/session/SessionSave.kt:86 (capture)

After an episode has ended nothing of the view is written any more, so creditsSeen, which is meant for the time after the last episode, has no way to disk.

Seen: Probe after the end of an episode: an intent that sets route "app/later" shows in the frame, but the saved file still says "home", even after Close. No intent sets creditsSeen; outside tests it is only read, in ending/Afterwards.kt.

Mend: When the episode is already recorded, still write a changed view (season unchanged). Test: set creditsSeen after the last episode, close, reopen, and it is still true. Or note in phase-52.md which pocket opens this road.

**S02/11 · P52.05 · small** · engine/src/main/kotlin/studio/engine/vm/OpsDeliver.kt:71 (Phones.Hand.at)

The time of a hand-over is part of the public Hand, but no test looks at it.

Seen: Break: 'op.at ?: world.clock' replaced by null. All of :engine:test stays green. No test under engine/src/test reads Hand.at.

Mend: Compare the whole Hand, time included, in PhonesTest.theHandChangesAtItsRowAndOldRowsKeepTheirHolder.

**S02/12 · P52.06 · small** · phase-52.md contract of P52.06 against engine/src/main/kotlin/studio/engine/save/AtomicStore.kt (SaveSlot)

The written contract and the code differ in the shape of SaveSlot.

Seen: The contract says 'sealed interface SaveSlot { Main; Replay(from: EpisodeKey) }'. The code has 'enum class SaveSlot { Main, Replay }', so a replay slot does not know which episode it started from.

Mend: Correct the contract, or add the episode if a crew that builds on it needs it.
