# Second audit, 29 December

Independent readers of the CTO, one or two for each crew (decision 49). Every point was seen by the reader himself. A second reader looks at each serious point once more:
where he corrects the mend, **his word counts and not the mend above it**. Where he is still missing, mend as written, and say so if you find that it is wrong.
A pocket under **Confirmed** may be marked `done` with "confirmed by AUDIT-2", if what it stands on is `done`.

## S01

**Confirmed:** P51.07, P51.08, P51.09, P51.10

**S01/1 · P51.14 · serious** · script/compiler/src/main/kotlin/studio/script/compiler/report/BranchMap.kt:47 and report/RoadStates.kt:79-87

The map says 'can never be reached' about the passage for a player who lets a timed question run out. It never looks at deadline or onTimeout, which stand in the pack's direction.

Seen: A small title compiled through Emitter: question 'Which door?' with answers Left {LEFT} and Right {RIGHT}, then % IF -LEFT-RIGHT at line 7, and deadline = 10 in the binding file. The engine takes Input.Timeout, closes the question without an answer and plays line 7. The page says '1 passage can never be reached. Episode 1, line 7 can never be played'. The same happens with resolve = retry and onTimeout on the wrong answer: % IF -RIGHT is called closed and is played. The robot offers no Timeout move, so no campaign shows it either.

Mend: Give RoadStates the choice.<pc> direction. With a deadline and no onTimeout keep the state from before the question. With onTimeout let that answer settle the question, even when it is a wrong one. Test it against the engine with Input.Timeout.

**Second reader: it stands.** Shown at 027dc974d by playing the same pack with the engine. A card with a deadline and no onTimeout, then a passage for 'neither left nor right': the map calls it closed, the engine plays it after [Timeout(0), Send]. A RETRY question whose onTimeout is the wrong answer, then a passage 'not right': closed in the map, played after [Choose(0,0), Timeout(0), Send]. Cause: RoadStates.after (RoadStates.kt:79-89) never looks at direction 'choice.<pc>'. A writer is told that a passage which players see can be deleted. Mend: with a deadline and no onTimeout keep the state from before; with onTimeout add that option's flags, wrong or not, as a way that settles. A deadline of 0 or less counts for nothing, as in ResolveDialog.kt.

**S01/2 · P51.14 · serious** · script/compiler/src/main/kotlin/studio/script/compiler/report/RoadStates.kt:39 and :43

Passages are called closed when the player answers an optional question, or a proof he set aside, only after another answer. Optional questions are dropped without a last fold when they close, and proofs with patience are never kept as open.

Seen: Script A: optional 'Look in the drawer' {F}; % IF -F with a question {X} inside; then a scene line that closes the optional one; then % IF F+X at line 15. Script B: a proof question {F}, PROOF PATIENCE with closesAt 12; % IF -F with a question {X} inside; then % IF F+X at line 15. Both compile. Searching all inputs, the engine plays line 15 in both. The map answers '1 passage can never be reached' both times.

Mend: Fold a loose question into the states also at the moment it closes. Treat every question the player can set aside (InteractionDef.dismissible) like an optional one. Add OPTIONAL with closesAt and PROOF with PATIENCE to the random seasons of BranchRoadsTest.

**Second reader: it stands.** Shown at 027dc974d. An optional question with closesAt=4, a COMMIT question asked in between, and later a passage that needs both flags: the map calls it closed, the engine plays it after [Choose(0,0), Choose(1,0), Send, Send, Send]. The same for a PROOF with patience that is set aside first: closed in the map, played after [Dismiss(0), Present(0,P01), Choose(1,0), ...]. Cause: RoadStates.kt drops a question at closesAt (retainAll) without one last after(), and only Resolution.OPTIONAL is put into loose, though a proof with patience can be set aside too (Dismiss.kt). Mend: before dropping, apply after() once more, and put in everything that is dismissible.

**S01/3 · P51.14 · serious** · sim/src/test/kotlin/studio/sim/BranchRoadsTest.kt:92-108 (Draft.ask makes only CARD questions with COMMIT or RETRY)

Two rules of the map can be removed and every test stays green: optional questions that are still open, and a proof nobody gives.

Seen: Break 1: RoadStates.kt:43 'loose.add(def)' removed. All three tests of BranchRoadsTest and both of BranchMapTest green. Break 2: 'proof ||' removed at line 87. everyRoadOfMiniIsOpen, noRoadThatTheRobotPlaysInALongSeasonIsCalledClosed and BranchMapTest green; the random test was red in that run only because of another break. Removing endings() or the flags of repeated mistakes did turn the random test red.

Mend: Let Draft also make PROOF, OPTIONAL and timed questions, and compare them with the exhaustive search of the engine as now.

**Second reader: it stands.** Shown at 027dc974d. I removed loose.add(def) for optional questions and took `proof ||` out of the return line in RoadStates.kt, both at once. BranchRoadsTest 3 and BranchMapTest 2 stayed green, and so did all of :sim and :script:compiler (521 tests, 0 failed). The random packs of BranchRoadsTest contain only CARD with COMMIT or RETRY. Mend: let the draft also make OPTIONAL with and without closesAt, PROOF with patience, and deadlines, and let the robot also play Dismiss and Timeout; otherwise new questions prove nothing. This test must be red before 26 and 27 are mended.

**S01/4 · P51.06 · serious** · script/compiler/src/main/kotlin/studio/script/compiler/bind/TimeHeads.kt:50 and bind/ReadingHeads.kt:53, :82, :84

A clip, file, post or comment that does not exist is accepted as the right answer without any message, so the player can never give that answer.

Seen: In a copy of mini I changed the target of one answer to FIND to moment(no-such-clip, 310), then stretch(no-such-clip, 3, 9), thing(no-such-clip, door, 3), detail(no-such-file, made), post(nowhere) and comment(nowhere-3). For all six: no problem in the check, the debug build is written, and the release build names none of them. file(nowhere), line(nowhere, 2) and hotspot(nowhere, x) are refused at line 50, as they should be. The same happens in a Target field of a story table, although docs/bindings/README.md promises that a Target is checked. The robot submits the declared target, so it cannot notice.

Mend: Count the clip or file of these heads as a used file with its line, as @Shows does. Then a missing one gives the usual warning in debug and stops a release. Check regions, posts and comments against their tables, or say in targets.md that they are not checked yet.

**Second reader: it stands.** Shown at 027dc974d in a copy of the mini title. moment(no-such-clip, 310), stretch(no-such-clip, 3, 9), thing(no-such-clip, door, 3), detail(no-such-file, made), post(nowhere) and comment(nowhere-3) compile exactly like the untouched title: not one more problem, also as a release. For comparison, file(nowhere) and hotspot(nowhere, x) are refused with BIND_INVALID and a hint. The question can then never be answered rightly. Mend: check clip and file ids against the title's assets and files, posts and comments against the social table. That table is read after the answers and may stand in another episode, so do this check at season level (as SocialRules does), not in the target head. What a drafts-only missing clip gives should stay a warning outside a release, like ASSET_MISSING.

**S01/5 · P51.06 · serious** · script/compiler/src/main/kotlin/studio/script/compiler/bind/ReadingHeads.kt:88 (String.holds)

phrase(..) accepts words that do not stand in the message when only vowel signs or the currency sign differ. This is decision 42, not yet applied in the compiler.

Seen: The message in mini became '23:49 Nell: Please यह मेरे पिता का घर है। Rate ₹500.' Six rows with phrase(message(nell, 23.49, "Please"), ..) were read. The words पति, पता and $500 were accepted just like पिता and ₹500, with no problem in the file. Once the engine compares marked words as they stand, such a question cannot be answered.

Mend: Compare the words as they stand, levelling only capitals and spaces. Target.Message keeps only folded text, so read the words from the script line itself. Test one Devanagari pair and one currency pair.

**Second reader: it stands.** Shown at 027dc974d. The message says 'मेरे पिता का घर ... ₹500'. phrase(message(...), "पति"), "पता" and "$500" all compile without a word; only a word with other consonants (माता) is refused. Cause: ReadingHeads.holds uses Fold.tokens, which drops vowel signs and currency signs, while the engine compares marked words as they stand (decision 42). So a question with no possible right answer passes. Mend: compare with the same asItStands() on both sides, at word boundaries. Note for S02: the message inside the target is itself packed in folded form, decision 54 changes that; the two mends must go in one after the other or right phrases will be refused.

**S01/6 · P51.06 · serious** · script/compiler/src/test/kotlin/studio/script/compiler/TargetHeadsTest.kt:47-65 (theFormsReadAsTheyAreShown)

The values of several new heads are checked by no test, and no test in :script:compiler holds the card's 'its target matches itself'.

Seen: Four breaks left all other tests green. stretch(.., 4) loses its tolerance. post(..) returns a comment. detail(asset, field) returns the asset name as the field. clauses(came, ~alone) loses the mark of the struck line. The test only asks that detail, clauses, post and comment are not null, and never reads a stretch with a third number.

Mend: For each head compare the whole target that its example gives, the fourth number of stretch included, and submit that target to itself.

**Second reader: it stands.** Shown at 027dc974d. Four breaks at once: the tolerance of stretch dropped, post(...) made into a CommentTarget, the field of detail replaced by the file's name, the struck mark of clauses lost. TargetHeadsTest 4 and TargetBindingTest 1 stayed green, and so did all of :script:compiler and :sim (521 tests, 0 failed). The test only asks that something comes back. Mend: one assertEquals with the whole target for each head.

**S01/7 · P51.02 · serious** · script/compiler/src/main/kotlin/studio/script/compiler/read/TitleWalker.kt:30 and :65

Not mended, S01.2: a misspelled file name in book/ makes the whole table disappear without a word. The same is true for files under assets/ (decision 29).

Seen: With a table named things registered I wrote a broken file at book/Things.toml, book/things_two.toml, book/things.tml, book/things.toml.txt, book/s1/things.toml, books/things.toml and Book/things.toml, and at assets/clip/e1/Gate.mp4, assets/clip/gate.mp4 and assets/img/e1/x.png. Not one of the ten gave a problem. The rest of the pocket holds: a place one byte over 3 MB, a clip over 8 MB and a name with an underscore each turned a test red, and a new book file made compileTitles run again.

Mend: Report every regular, non-hidden file under book/ and assets/ that fits no road, with its path. Warn once about a folder named books or Book.

**Second reader: it stands.** Shown at 027dc974d. I put nine broken files into a copy of mini: book/Things.toml, book/things_two.toml, book/things.tml, book/s1/things.toml, books/things.toml, Book/thing2.toml, two clips and a picture on roads that do not exist. TitleWalker.files lists none of them and the title compiles as if they were not there. book/thing.toml with a good name is refused ('No phase of the studio reads this file'). So a capital letter loses a whole table in silence. Mend: every file under book/ and assets/ that fits no road is an error with its path. S01 has it under NEXT for assets/ only; book/ and near names of the folder belong to it. Leave out hidden files and README.

**S01/8 · P51.11 · serious** · tools/book3/second/run.sh on 027dc974d; docs/book3/ledger/s01.csv, row P51.11

The second-system compile is red on the published commit, although the ledger row says exit 0.

Seen: A clean checkout ended with exit 1 and about 60 error lines: StructureHash.kt:29 (toSortedMap), PlanSight.kt:10-13 (StrictMath), seal/Invitation.kt, KeyRing.kt and PackSignature.kt (javax.crypto, java.security, Base64), and ReplayCodes.kt:189. A java.nio.file.Path planted in :engine and a java.time.Instant planted in :kernel are named with their lines, but the exit code is 1 with and without them, so nobody would notice a new one. The counts in ground.md are right: 551 done, 27 waiting for a phone, 47 waiting.

Mend: Add the missing types to standin/ or move the seal files out of the shared modules, until the run gives exit 0 again. Run it at every join and set the row back to built until then.

**Second reader: it stands.** Shown at 027dc974d: 'bash tools/book3/second/run.sh' ends with exit 1. Unresolved: toSortedMap and destructuring in StructureHash.kt:29, StrictMath in scene/PlanSight.kt:10-13, Base64, Signature, PublicKey, KeyPair and javax.crypto in seal/PackSignature.kt and beside it. The row P51.11 says 'exit 0', which it names for f01b49754 of 06:11; the join of S13 brought the new files. Mend: add these to standin/ or give them a road of their own. The order of StructureHash and the numbers of PlanSight must stay the same to the byte, because saves depend on them. And the script must run at every join, since no gate does it.

**S01/9 · P51.05 · serious** · docs/book3/ledger/s01.csv, row P51.05; sim/src/main/kotlin/studio/sim/

Not mended, S01.8: the work of P51.05 is still on no published branch and cannot be checked.

Seen: git answers 'malformed object name e7a7c03aa'. The server shows only refs/heads/book3/s01 for this crew. MoveSource.kt, MoveSources.kt and MoveSourcesTest.kt do not exist on it. The row still says built.

Mend: Bring the work onto book3/s01, or take the row out until it is there.

**Second reader: it stands.** Stands in weaker form. The row P51.05 names e7a7c03aa; that object is not in the repository, no branch on the server holds it, and no MoveSource file is in the tree of book3/s01 (tip 063f5fd48). All 11 other rows of s01.csv name commits that are on the branch. New since 08:20: the three files MoveSource.kt, MoveSources.kt and MoveSourcesTest.kt lie in docs/book3/wip/1-crew.patch, so the work is no longer in danger of being lost. But `built` is still wrong: nobody can check it out, compile it or run its test. Mend: apply that patch on the branch and name the new commit, or set the row back to open until then.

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

**Second reader: it stands.** Reproduced on caa1a27f8 through SaveRig, structure hash equal. Row 2 'the lamp was of' becomes 'The lamp was off.' With a Phrase or Details pin, or a phrase pin dropped again, the running save gives EPISODE_RESTARTED_BY_UPDATE, inputs 2 to 0 (3 to 0). The finished episode drops from 3 chat rows to 0. Control with a whole-row pin: rows stay. THE MEND IS WRONG IN TWO PLACES. (a) 'Check only in Vm.apply' switches the check off in the real game, because SessionActor.kt:192 sends live input through Vm.applyRecorded. I built it: the live session then kept Phrase('nobody said this','nobody') without a rejection (today it is refused), and WrappedMessageTest stayed green because it calls Vm.apply. (b) Turning the pin into a whole-row pin on replay breaks later inputs. With that built, 'phrase saved then dropped' and 'whole row and phrase both saved' still restarted the running episode and still emptied the finished chat, because DropPin with the part finds nothing and a second row pin counts as already saved. Mend that worked in all ten of my cases, with the old engine tests for this pocket green: on replay keep the pin exactly as recorded, part included, without a check. Refuse a wrong part only for live input, in SessionActor before applyRecorded. Let the screen show the whole row when the part no longer fits. The test must go through the session, not Vm.apply.

**S02/2 · P52.02 · serious** · engine/src/main/kotlin/studio/engine/vm/Journal.kt:39 and :53-59 (asReference, hasText)

A right answer without words of its own (File, Thread, Time, Moment, Against a message) is journaled as the raw target, not as option and place. After an update with the same structure hash the running episode restarts, or the answer silently moves to another option. This is against decision 43.

Seen: Probes with equal structure hash. (1) exhibit, option 1 accepts [File, "gamma"], the player gives the File, the update leaves the file out: EPISODE_RESTARTED_BY_UPDATE, inputs 1 to 0. Same with Thread. (2) The file moves to option 0: settled 1 to 0, notice null. (3) timeline, answer 11:10-11:20 for option "Late" (11:00-12:00): narrowed to 11:30-12:00 restarts; "Early" widened to 10:00-11:30 gives settled 1 to 0, notice null. (4) film Moment with within 10 changed to 3: restarted. (5) cross, Against(claim, "beta two"), message rewritten to "beta too": restarted. A finished episode keeps the option correctly (codes -13,0,1,0).

Mend: Write every accepted answer as Pick(option, index) plus what the player gave, whatever its form. Then hasText is needed only for misses. A recorded miss that no longer fits should stay a miss and not reject the journal. Extend GivenAfterUpdateTest with File, Thread, Time, Moment and Against.

**Second reader: it stands.** Reproduced, all with equal structure hash. File or Thread taken out of the option: EPISODE_RESTARTED_BY_UPDATE, inputs 1 to 0. File moved to option 0: settled 1 to 0, no notice. Time 11:10-11:20 narrowed: restart; 'Early' widened: settled 1 to 0, no notice. Moment within 10 to 3: restart. Against with one word of the bubble changed ('beta two' to 'beta to' or 'beta too'): restart. The part about misses is real too: a File that was a miss and that the update then accepts restarts the episode (inputs 2 to 0). A missed text message is safe. Correction to the mend: do not store 'what the player gave' beside the Pick. No reader needs it, and an Against(Message) would write a line of the story into the save, which S15's test aSaveHoldsNoLineOfTheStory forbids for tables. Option and place are enough: Choose where the option takes one thing, Pick where it takes several. The composed paper and the case table stay as they are. I removed the early return in asReference: all nine right-answer cases kept their option. Of 866 engine tests four turned red, each only because it asserts the raw journal: ArgumentViewTest.onlyConcreteClaims..., ResolveActTest.openingTheOldChat..., VisibleToolOptionsTest.delayedClock... and .searchConfirms... They must be changed knowingly, and the sentence in phase-52.md that running journals are the same in all 120 no longer holds. Old journals in the raw form must still open.

**S02/3 · P52.02 · serious** · engine/src/main/kotlin/studio/engine/query/ArgumentView.kt:142 (visibleFragment) with vm/ResolveTool.kt candidates()

S02.1 is still open for voice notes. The board offers a voice note without its transcript, so the whole-bubble rule never matches and the first bubble that contains the words wins. A wrong note is accepted, and a right one can be impossible to hand in.

Seen: Tool exhibit with two voice notes of 10 s. The board offers "voice note 0:10 " for both. First declared, player attaches the second: accepted, settled=0. Second declared, player attaches the second: MISS, every time. In exhibit and in cross: bubble 1 is the text "Listen to the voice note 0:10 again" (declared as "listen to"), bubble 2 is a voice note; attaching the voice note is accepted with settled=0. visibleFragment stood like this in base 0b7fc8f42 already, but the audit point covers it.

Mend: Let the board hand in the row number with the fragment (Submit already has seq), or compare a whole media bubble by visibleFragment and prefer the row that was attached. Add a test with two voice notes of equal length.

**Second reader: it stands.** Reproduced with exhibit and two voice notes of 10 s. The board offers 'voice note 0:10 ' twice. First declared, second attached: accepted, settled=0. Second declared, second attached: MISS. Text bubble 'Listen to the voice note 0:10 again' declared, voice note attached: accepted. It is worse than claimed: after the miss the list of options is empty, because visibleMessage compares the declared transcript words with the fragment that has lost its transcript. The list never contains an answer that lies in a voice note, also with notes of different length. So a question whose right note is the second of two equal ones cannot be answered at all, by board or by list. Correction to the mend: comparing by visibleFragment alone cannot separate two equal notes, so the row number is needed. One Submit.seq is not enough either: visibleCrossSubmission refuses any seq, and a Sequence, SetOf or case holds several messages. Each piece needs its own row, for example the form Sequence(Thread, Pick(row)) that LaidPapers.kt already uses. Do not solve it by putting the transcript into the fragment, because ArgumentView.kt keeps it out on purpose. Test the list for a voice note as well.

**S02/4 · P52.02 · serious** · engine/src/main/kotlin/studio/engine/session/ReplayCodes.kt:115-117 and :165, read back at :238

The papers of a finished answer are stored as a place in title.files. When a new version lists one more file before it, the finished episode shows a paper the player never laid. The LAID code belongs to S15, the ReplayCodes file to S02.

Seen: Probe: a case answered with File(files[1]) gives codes [-17,0,2,-13,0,0,-1,0]. Read back with the same title the answer holds files[1]. Read back with one more file in front of the list it holds files[0], with no notice. Option and result stay right. Thread numbers in the SAVE and BOOKMARK codes shift the same way when a conversation is added in front (behaviour from Book 1).

Mend: Keep a file, line or log row by the hash or the text of its FileId, not by its place, or have the compiler refuse a new file before an old one. Add a test that puts one file in front below a finished episode.

**Second reader: it stands.** Reproduced with a real case: papers KEY and File(files[2]). Codes [-17,0,3,-13,0,0,-4,1,-1,1]. Read back with the same title it is files[2]; with one file more in front it is files[1], attempts equal, no notice. The conversation half is worse than the finding says. Finished episode with one saved row, then one conversation more in front of cast.threads: the chat goes from 3 rows to 0. With the new conversation at the end it stays 3. In a title with phones the order of the conversations comes from the script, phone by phone (PhoneCast), so a new heading on the first phone moves every number of the other phones. That makes it a fault of this phase and not only an old habit of Book 1. Correction to the mend: the second way ('the compiler refuses a new file before an old one') cannot work, because the compiler never sees the older version. Only the name or its hash works, for files and conversations, in SAVE, DROP, BOOKMARK, their _PART forms and LAID. Codes already written with numbers must still be read.

**S02/5 · P52.02 · serious** · engine/src/main/kotlin/studio/engine/query/VisibleToolOptions.kt:111-125 (shownSet, line 120)

S02.3 is still open when the missing part is not a message. In a set where fewer things are enough, a pin not held, a file not revealed, or Details of such a pin hides the whole right option from the list for the screen reader.

Seen: SetOf(alpha, beta, Pin(later), enough=2) with alpha and beta shown and the pin not held: the list holds only the other option. Handing in alpha and beta by hand is accepted with settled=0. aSetThatNeedsFewerThingsIsListedWithoutTheMissingOne only leaves out a message.

Mend: In shownSet drop every part the player may not hand in yet (unheld pin, unrevealed file, Details or Phrase on one) before counting against enough, with the same check submitAnswer uses. Extend the test with a pin and a file.

**Second reader: it stands.** Reproduced. SetOf(alpha, beta, X, enough=2) with alpha and beta shown and missLimit 1. X = a message nobody sent: list [Two of three, Ticket]. X = an unheld pin, an unrevealed file, Details of the unheld pin or Phrase on it: list [Ticket] only, while handing in alpha and beta is accepted with settled=0 each time. Cause: shownSet hands unheld pins and files on unchanged, and visibleInput then refuses the whole set. The mend is right. Use the same source check as containsSources and count what is left against enough.

**S02/6 · P52.11 · serious** · script/compiler/src/main/kotlin/studio/script/compiler/resolve/PhoneClock.kt:33 and :56-74 (start, taken)

The clock runs backwards on one and the same phone, and the compiler says nothing. A second PHONE note for the phone already in the hand may set it back, although only a change of phone may do that. A phone that already stood at a later minute can also be taken up earlier without any word.

Seen: Case A: '# PHONE: Ash, from 09:00 / @ Kit / 09:50 Kit: Late. / # PHONE: Ash, from 09:05, the same morning again / 09:06 Kit: Early.' compiles without a problem. Case B: Ash at 09:50, Kit 'from 09:05, the same morning again', then Ash 'from 09:20' without 'again' also compiles. Played through TitleSession, the chat ash-kit reads '09:50 Late. | 09:06 Early.' in A and '09:50 Late. | 09:21 Early.' in B. So the player holds Ash's phone at 09:20 with a message from 09:50 already on it. The test's own HOUR fixture goes back to Ash at 09:05 with 'Rain.' from 09:15 already there. Cause: PhoneClock keeps one latest minute for the whole road and none for each phone.

Mend: Keep the last live minute of each phone. Refuse 'again' when the phone does not change. Refuse taking up a phone before its own last minute, or have the CTO decide what the player then sees. Add both cases to PhoneFaultsTest.

**Second reader: it stands.** Reproduced, compiled and played. A: the second note for Ash, 'from 09:05, the same morning again', compiles; the chat reads 09:50 Late, 09:06 Early. Card P52.11 allows it only at a change of phone. B: compiles; at 09:21 Ash's phone already shows 09:50 Late. Correction to the mend: 'refuse taking up a phone before its own last minute' also refuses PhoneRig.HOUR (Nana's 'Rain' at 09:15 on Ash's phone, taken up again at 09:05), on which PhoneScriptTest, PhoneFaultsTest and SameMessagesTest stand. Today this fixture is the written example of a wanted step back, so it must be changed in the same commit, or B must be decided first. Case A can be mended at once. Compare the device and not the name in the note, because a guest holds the same phone. A second note for the same phone without 'again' must stay allowed: it is how a writer skips hours.

**S02/7 · P52.11 · serious** · script/compiler/src/main/kotlin/studio/script/compiler/resolve/TimeResolver.kt:112; lower/PhoneRows.kt:33-35

A road behind a flag that passes the phone on is left out of the clock check. At '% END' the phone comes back and the hour jumps back by any amount, unannounced. A PHONE note after the END is measured only against the road without the visit.

Seen: Ash 09:00, question with {SEEN}, '% IF SEEN / # PHONE: Kit, from 09:05 / 17:06 Ash: Here. / % END / @ Kit / 09:10 Kit: Back.' compiles without error. Played on the yes road, the hand and story clock read: kit 09:05, ash 17:06, ash 09:10. With 20:06 on the road and '# PHONE: Nana, from 09:10' after END, the clock goes back 10 h 56 min without 'again', also accepted. A first message at 08:06 after 'from 09:05' inside the IF also passes, while on the trunk 09:01 after 'from 09:05' stops the build ('Failed clock').

Mend: Walk each road on to the next note that sets the clock, and measure the return at BranchClose and the next PHONE note against the latest minute of every road. Pass the backwards warnings of a road on instead of dropping them in the empty lambda.

**Second reader: it stands.** Reproduced and played. The road with 17:06 on Kit's phone returns at END to Ash at 09:10. With 20:06 and then 'PHONE: Nana, from 09:10', Nana's phone opens at 09:10 without 'again', 10 h 56 min back. 08:06 after 'from 09:05' inside the IF compiles; on the trunk 09:01 after 09:05 stops the build with 'Failed clock'. THE MEND AS WRITTEN BREAKS BOOK 1: I passed the warnings of a road on instead of dropping them, and the task compileTitles and ten compiler tests failed (CheckParityTest: SEMANTIC_CLOCK_BACK and STORY_RULE_FAILED; EmitterTest, PackBudgetTest, StructureChecksTest, TimeResolverTest and others), because an existing title on one phone has such a road. Limited to episodes that have PHONE notes, the whole compiler suite was green and the 08:06 case was refused. The measurement at END and at the next PHONE note needs the same limit: one phone with a road to 17:06 and 09:10 after it compiles today and must go on doing so.

**S02/8 · P52.11 · serious** · script/compiler/src/main/kotlin/studio/script/compiler/resolve/PhoneClock.kt:74

'the next day' is ignored when the hour is not earlier than the last one. The next day then stays the same day, silently.

Seen: '17:30 Kit: Look. / # PHONE: Kit, from 18:00, the next day / @ Ash / 18:01 Ash: Yes.' gives a handover at 1 Jan 2030 18:00 and the message at 1 Jan 2030 18:01, with no problem reported. The same happens with 'from 17:30, the next day' and with 21:30 followed by 'from 22:00, the next evening'. The comment at unsaid() warns that a wrong reading 'would show the player a wrong date', and this is that case.

Mend: When the note says 'the next ...', add the day whatever the hour is. Test it with a later and with an equal hour.

**Second reader: it stands.** Reproduced: 17:30, then 'from 18:00, the next day' gives a handover on 1 Jan 18:00 and the message on 1 Jan 18:01, no problem reported. The same with 'from 17:30, the next day'. THE MEND AS WRITTEN BREAKS A WANTED CASE: 23:52, 00:30, then 'PHONE: Kit, from 07:00, the next morning' gives 2 Jan 07:00 today, which is right. With 'add the day whatever the hour is' I got 3 Jan 07:00, a whole day lost, silently. Decision 50 makes nights over midnight a normal case. Better: when the hour is not earlier than the last one, add a day for 'the next day' and 'the next evening'. After midnight, 'the next morning' means the same date. Where it could be either, refuse with a sentence that names both dates. Test 18:00, 17:30, and 07:00 after 00:30.

**S02/9 · P52.11 · serious** · script/compiler/src/main/kotlin/studio/script/compiler/resolve/TimeResolver.kt:131

After a change of phone past midnight, a message from the evening before that stands outside an AWAY block jumps to the evening ahead. The rest of the chapter is then a day late, without a warning.

Seen: '# PHONE: Ash, from 23:50 / 23:52 Kit / # PHONE: Kit, from 00:10 / @ Ash / 23:58 Ash: Late. / 00:11 Ash: Now.' gives 'Late.' at 2 Jan 23:58 and 'Now.' at 3 Jan 00:11, with no clock warning. TitleSession shows the same dates. The same slip in daytime (from 09:05, message at 09:01) is refused with 'Time moved back' and 'Failed clock'. Cause: every stretch starts EpisodeClock.assign at the midnight of its own day, so the previous evening can no longer be reached.

Mend: Let the lower bound be the date of the episode and not the date of the last change of phone, so that the old warning fires. Add the case to PhoneFaultsTest.

**Second reader: it stands.** Reproduced: 23:58 after 'from 00:10' becomes 2 Jan 23:58, and 00:11 becomes 3 Jan 00:11, in the pack and played, no warning. The same minutes on one phone are refused ('Time moved back from 00:10 to 23:58', 'Failed clock'), so the change of phone took an old protection away. Correction to the mend: the lower bound must be a value of its own beside the last minute. Passing the date of the episode to EpisodeClock.assign as its date would put every stretch from the second day on back to day one, because assign gets only the clock of the last minute. Known side effect: 'from 00:10' followed by 15:00 in the same stretch compiles today with the right date and would then be refused, as on one phone already. That is acceptable because it is loud and a new PHONE note solves it, but it belongs in docs/bindings/phones.md.

**S02/10 · P52.12 · serious** · script/compiler/src/main/kotlin/studio/script/compiler/resolve/PhoneClock.kt:44-55 (check), called from TimeResolver.kt:112

Inside an IF, the times of an AWAY block are not checked, so a message can lie on the phone before it was sent. Roads are walked after the trunk, when the block is already forgotten.

Seen: '# PHONE: Kit, from 09:30 / # AWAY: 09:00 to 09:30 / 09:04 Ash: One. / % IF SEEN / 10:05 Ash: Two. / % END / 09:07 Ash: Three. / # AWAY END' compiles without a problem. The pack holds 'Two.' at 10:05 as operation 8 inside Away(phone=kit, from=5, to=9). The phone was taken up at 09:30, so the message is 35 minutes in the future. Without the IF, a message outside its block is refused with 'lies outside this AWAY block'.

Mend: Find the block by the line of the message (Placed.lines) instead of by the state of the walk. Test a road inside a block.

**Second reader: it stands.** Reproduced and played on the yes road. The pack holds 'Two.' at 10:05 as operation 8 inside Away(phone=kit, from=5, to=9); the phone was taken up at 09:30, and Kit's chat reads 09:04, 10:05, 09:07, 09:31. Without the IF: 'lies outside this AWAY block', refused. A whole block that lies inside an IF is checked correctly, so only a road inside a block is open. The mend is right: find the block by the line and keep its two instants by its note.

**S02/11 · P52.12 · serious** · script/compiler/src/main/kotlin/studio/script/compiler/resolve/PhoneClock.kt:98-107 (before)

An AWAY block may cover minutes in which this very phone lay in the player's hand. A message he never saw then appears above ones he already read.

Seen: Ash in the hand with messages at 09:01 and 09:15, Kit from 09:20, Ash again from 09:30 with '# AWAY: 09:00 to 09:30' and '09:05 Kit: Five past.' compiles without a problem. Played, the chat on Ash's phone reads '09:01 One. | 09:15 Two. | 09:05 Five past. | 09:31 Now.' The order says the block holds what came 'while it lay elsewhere'.

Mend: Refuse a block that begins before the last minute this phone was in the hand, and name that minute in the sentence. The minute for each phone from the first finding serves here too.

**Second reader: it stands.** Reproduced and played: Ash's chat reads 09:01 One, 09:15 Two, 09:05 Five past, 09:31 Now, no problem reported. The card says the block holds what came while the phone lay elsewhere. The mend is right with one precision: measure against the last minute that this phone itself has shown, on the trunk and on every road, not against the minute at which the next phone was taken up. The first block of a phone that was never in the hand must stay free, as in PhoneRig.HOUR (Kit, 09:00 to 09:20).

**S02/12 · P52.12 · serious** · script/compiler/src/main/kotlin/studio/script/compiler/resolve/SeasonAssembler.kt:183; check/SameCheck.kt:45-51

SAME accepts pairs that cannot be one message: on two different days, twice on one phone, or a private message in the private chat of a third person. It compares the written '09:06' and not the instant, and it checks only that the chats differ.

Seen: All four compile without an error and give PhoneTurns.copies = [Copy]. (1) 09:06 on 1 Jan on Ash's phone, then Kit 'from 09:05, the next day' with 09:06 on 2 Jan. (2) '@ Kit' and '@ GROUP · Crew', both on Ash's phone, although the rule's own sentence says 'A copy lies on another phone.' (3) 'Kit: Coming.' in ash-kit and again in nana-kit, a private chat between Kit and Nana. (4) A private chat on Ash's phone against the group on Kit's phone.

Mend: Compare the resolved instants. Demand another phone for each copy. For a private chat, demand that the two phones belong to its two people; for a group, that it is the same declared group. One test for each case.

**Second reader: it stands.** All four compile without an error and give copies=[Copy]: 1 Jan 09:06 against 2 Jan 09:06; ash-kit and ash-crew on the same phone; ash-kit and nana-kit; ash-kit and kit-crew. Controls: a real pair compiles, 09:06 against 09:07 is refused. Since every answer is widened to all copies, a wrong pair also lets a message count that is not the same one. Two remarks for the mend. Case 2 obeys the words of card P52.12 ('lie in different conversations'); only the error sentence in SameCheck asks for another phone, so the card must be corrected too. Compare groups by the written heading of cast.toml, because the ids differ by phone, and private chats by the owner of each phone, not by a guest who holds it.

**S02/13 · P52.10 · serious** · script/compiler/src/main/kotlin/studio/script/compiler/resolve/PhoneCast.kt:99-107 (settle); sem/Beats.kt:113

A lead who answers under his own name becomes a stranger on his own phone. Only message lines are turned into ME, replies of an answer are not. docs/bindings/phones.md:10 promises that the owner's own name means the same as ME.

Seen: On Ash's phone in 'GROUP · Crew', the option '- [ok] Yes => Ash: "Good."' becomes Say(from=ash). Played, Ash's own phone shows '09:00 ash', although ash is no longer a member of that chat. In the chat with Kit, the same reply becomes Narrate 'Ash: "Good."' and is no message at all. With '=> ME:' it is Say(from=self), as it should be. The compiler reports nothing.

Mend: Turn the owner's name in the replies of a choice into ME as well, by the phone of the question's line. Add both cases to PhoneScriptTest.

**Second reader: it stands.** Reproduced and played. '=> Ash: "Good."' on Ash's phone in the group becomes Say(from=ash), although ash is not a member of ash-crew [self, kit, nana]; the chat shows '09:00 ash: Good.' as a stranger. In the chat with Kit it becomes Narrate 'Ash: "Good."' and no message arrives. '=> ME:' gives from=self, and so does a normal line '09:01 Ash: Good.'. No problem is reported. phones.md promises that the owner's name means ME. The mend is right: ask owns(device) as for messages, so that it is the owner and not the guest who becomes ME.

**S02/14 · P52.10 · serious** · script/compiler/src/main/kotlin/studio/script/compiler/resolve/PhoneCast.kt:146-151 (thread)

A group can be shown on the phone of somebody who is not in it. The owner is taken out of the member list without a look at whether he was ever on it.

Seen: cast.toml has Crew with members self, ash, kit, so without nana. '# PHONE: Nana, from 09:00 / @ GROUP · Crew / 09:01 Kit: Secret. / 09:02 ME: What?' compiles without an error. It gives the chat nana-crew [self, ash, kit], in which Nana reads and writes.

Mend: For a declared group whose members do not include the owner of the phone, give an error at the heading: 'Nana is not in Crew'. Test it.

**Second reader: it stands.** Reproduced with Crew = self, ash, kit: 'PHONE: Nana' and '@ GROUP · Crew' compile to nana-crew [self, ash, kit]; played, Nana's phone shows Kit's 'Secret.' and her own 'What?'. The mend is right. It must hold only for groups declared in cast.toml: an undeclared group has an empty member list and is already refused with STORY_PHONE_UNSURE. Measure the owner of the phone, not a guest who holds it.

**S02/15 · P52.09 · serious** · script/compiler/src/main/kotlin/studio/script/compiler/bind/StoryTables.kt:63; emit/AssetManifest.kt:111; model PhoneProfile.kt:161

The look of a phone in phones.toml is not checked the way the same look in title.toml is. A missing wallpaper is not reported even in a release, and impossible values pass.

Seen: In [phone.profile], wallpaper = "no-such-wall" compiles without any message, also with release = true. battery = 1000, onlineLingerMs = -5 and ghostKeyboardLabel = "" pass as well. For title.toml, checkPhone refuses these values (battery 0 to 100, no negative linger, a label), and AssetManifest looks only at the manifest's wallpaper, lock wallpaper, sounds and touch. So a phone without its wall reaches the player unnoticed.

Mend: Run checkPhone over the profile of every device with its line in phones.toml, and take the pictures and sounds of all devices into the references. One test each.

**Second reader: it stands.** Reproduced through Emitter.emit, the road a release takes, needs list included. In phones.toml, wallpaper 'no-such-wall' and soundSet 'no-such-set' give no message, also with release=true. The same names in title.toml give ASSET_MISSING and stop the release. battery 1000, onlineLingerMs -5 and an empty ghostKeyboardLabel compile in phones.toml and are refused in title.toml. An unknown app in grid is caught in both. At this commit no screen reads Device.profile yet (P52.18), so no player sees it today, but the check of the file belongs to P52.09. Corrections to the mend: the references need the wall, lock wall, sound, touch and also the indicator icons of every device. checkPhone also measures contrast, against the built-in colours: P52.18 lays a phone's colours over those of the title, so the contrast must be measured on the finished mixture, or it warns wrongly and misses real faults. The code must be BIND_PHONE_INVALID with the line in phones.toml, as the card says.

**S02/16 · P52.02 · small** · engine/src/main/kotlin/studio/engine/vm/Journal.kt:29-50 (Pick index inside one option)

Inside one option the shown answer can still change after an update. The option stays right, but the thing named as handed in is another one. phase-52.md says an update that takes the answered one away moves no answer; the test only removes the last one.

Seen: Option accepts [beta], the update makes it [alpha one, beta]: given() becomes "alpha one", which was never handed in. Option accepts [beta, gamma, alpha], the answer was beta, the update makes it [gamma, alpha]: given() becomes gamma.

Mend: Either store a short hash of the accepted target beside the index and show only the option when it differs, or limit the sentence in phase-52.md to things added or removed behind the answered one.

**S02/17 · P52.02 · small** · engine/src/main/kotlin/studio/engine/vm/Targets.kt:42 (Message.contains)

S02.7 is gone for marked words, but whole bubbles are still compared with the search fold, so a different word or another currency is accepted.

Seen: Declared "मेरे पिता", the player attaches the bubble "मेरा पति": accepted. Declared "₹500", he attaches "$500 more": accepted. The compiler folds the declared text too (bind/PhoneTargets.kt:41).

Mend: Compare with asItStands from TargetForms.kt when the declared words keep signs, or have the compiler report two bubbles of one thread that differ only by the fold. If it is meant to stay, write it down as an exception like S02.6.

**S02/18 · P52.02 · small** · engine/src/main/kotlin/studio/engine/vm/ResolveTool.kt:145 and :152

Two rules for sets have no test that notices when they are gone.

Seen: Break 1: line 145 'if (rows.size < lines.size) return null' removed. Break 2: line 152 'candidates(part)' replaced by 'bubbles(part)', so a phrase inside a set loses the whole-bubble rule. All 860 tests of :engine:test ran; neither break turned a test red.

Mend: Add to TargetWorldTest: a set of two loose lines that fit only one bubble must miss, and a set holding a Phrase of a whole bubble that a longer, earlier bubble contains must take the right row.

**S02/19 · P52.06 · small** · engine/src/main/kotlin/studio/engine/session/ViewState.kt:172 and :165, session/MountedControls.kt:45

Three rules of the new player fields can be removed without a red test: the limit for looks and laid, the limit in withLook, and creditsSeen being written only once it is set.

Seen: Breaks: 'require(maxOf(looks.size, laid.size) <= MAX_ENTRIES)' removed; '|| looks.size >= MAX_ENTRIES' removed in withLook; EncodeDefault of creditsSeen set to ALWAYS. All 860 tests of :engine:test ran and none noticed. The map 'alone' in SavedPlayerTest.eachFieldIsWrittenOnlyOnceItIsSet lists nine fields and not creditsSeen. Without the limit in withLook, the require in ViewState.Player would throw at the 4097th look (from reading).

Mend: Add creditsSeen to 'alone', a crowd case for looks and laid to aDamagedFieldIsACorruptSaveAndNeverAnException, and one look too many to aLookIsKeptOnThePhoneInHandAndNeverPlayed.

**S02/20 · P52.06 · small** · engine/src/main/kotlin/studio/engine/session/SessionSave.kt:86 (capture)

After an episode has ended nothing of the view is written any more, so creditsSeen, which is meant for the time after the last episode, has no way to disk.

Seen: Probe after the end of an episode: an intent that sets route "app/later" shows in the frame, but the saved file still says "home", even after Close. No intent sets creditsSeen; outside tests it is only read, in ending/Afterwards.kt.

Mend: When the episode is already recorded, still write a changed view (season unchanged). Test: set creditsSeen after the last episode, close, reopen, and it is still true. Or note in phase-52.md which pocket opens this road.

**S02/21 · P52.05 · small** · engine/src/main/kotlin/studio/engine/vm/OpsDeliver.kt:71 (Phones.Hand.at)

The time of a hand-over is part of the public Hand, but no test looks at it.

Seen: Break: 'op.at ?: world.clock' replaced by null. All of :engine:test stays green. No test under engine/src/test reads Hand.at.

Mend: Compare the whole Hand, time included, in PhonesTest.theHandChangesAtItsRowAndOldRowsKeepTheirHolder.

**S02/22 · P52.06 · small** · phase-52.md contract of P52.06 against engine/src/main/kotlin/studio/engine/save/AtomicStore.kt (SaveSlot)

The written contract and the code differ in the shape of SaveSlot.

Seen: The contract says 'sealed interface SaveSlot { Main; Replay(from: EpisodeKey) }'. The code has 'enum class SaveSlot { Main, Replay }', so a replay slot does not know which episode it started from.

Mend: Correct the contract, or add the episode if a crew that builds on it needs it.

**S02/23 · P52.12 · small** · script/compiler/src/main/kotlin/studio/script/compiler/resolve/SeasonAssembler.kt:185

The contract of the pocket is not built: 'STORY_SAME_MESSAGE_DIFFERS shows both lines and marks the first letter that differs'.

Seen: 'Coming.' against 'Comming.' gives BIND_INVALID at line 9 with the text "This message differs from the other one marked '# SAME: M0101'." It has another code, no line of the partner, neither text and no mark at the letter. The named test asks only for the words 'differs from the other one'.

Mend: Report it in SameCheck with the promised code, both places and both texts with the first differing letter marked. Assert the code and the mark.

**S02/24 · P52.10 · small** · script/compiler/src/main/kotlin/studio/script/compiler/lower/PhoneRows.kt:33; lower/Lowering.kt:91

A remark between '% END' and the next '# PHONE' gives the player two hand-overs in a row. The first one gives him a phone that nobody uses.

Seen: '% IF SEEN / # PHONE: Kit, from 09:05 / ... / % END / # a remark between people / # PHONE: Nana, from 09:10' gives operation 9 'phone.handover ash' without a minute and right after it operation 11 'phone.handover nana'. Without the remark only the one to Nana remains. The code looks only at the very next item, and the remark is an item too.

Mend: Skip notes that are no PHONE note when looking for the next line.

**S02/25 · P52.10 · small** · docs/book3/phase-52.md:223-245 (P52.10, second check); sem/StoryNotes.kt:90-101

The second check of the order is not fulfilled: 'is refused at the meeting line when they do not', and STORY_PHONE_UNSURE names both changes. What was built always gives the phone back at the END, so there is nothing to refuse. The order still asks for the opposite.

Seen: In the script compiler, STORY_PHONE_UNSURE is raised only in PhoneCheck.kt:53 (no phone yet) and :78 (chat without a second person). PhoneScriptTest tests only the half in which the phone comes back.

Mend: Change the sentence in the order, since the new rule is simpler and stands in phones.md. Write a test for a road after which another phone goes on: '% END' directly followed by '# PHONE'.

**S02/26 · P52.10 · small** · script/compiler/src/main/kotlin/studio/script/compiler/resolve/PhoneCast.kt:192

When every PHONE note of a title is indented, the whole title silently becomes one phone. The search wants the '#' in the first column, but the note reader accepts it indented.

Seen: Two notes '  # PHONE: Ash, from 09:00' and '  # PHONE: Kit, from 09:31' compile without a word. The conversations are 'kit' and 'ash', and there is neither a PhonesTable nor PhoneTurns. The mistake '# Phone:' does get the hint 'Did you mean # PHONE:'.

Mend: Allow spaces before the '#' in the pattern, or ask the note reader itself.

**S02/27 · P52.10 · small** · script/compiler/src/test/kotlin/studio/script/compiler/PhoneScriptTest.kt and PhoneFaultsTest.kt

Four rules of the pocket can be broken and every named test stays green.

Seen: In one run with all breaks in, the named tests and StoryNotesTest stayed green, and my probe showed the damage. (1) PhoneCast.kt:135, chats that cast.toml writes for one phone ignored: 'Kit at home' became 'Kit'. (2) PhoneRows.kt:33 rule removed: a second hand-over through ash. (3) PhoneCast apps emptied: '@ Chats' was refused. (4) ContextResolver.kt:93-99 without the reset: 'ME: I am here.' on Kit's phone went into Ash's chat ash-kit.

Mend: One case each in PhoneScriptTest.

**S02/28 · P52.11 · small** · script/compiler/src/test/kotlin/studio/script/compiler/PhoneFaultsTest.kt:20-32 and 53-71

Two rules of the clock have no test that notices a break: that 600 minutes are allowed, and that after AWAY END the clock stands again at the minute the phone was taken up.

Seen: PhoneClock.kt:128 MOST_BACK set to 540: all green, although 17:30 to 07:30 'again' (exactly 600) was then refused. PhoneClock.kt:38 set to 'val back = latest': all green, although '# PHONE: Nana, from 09:10' after a block on a phone taken up at 09:20 then passed. The clean code refuses it.

Mend: Add the exact 600 minutes, and a change of phone directly after AWAY END.

**S02/29 · P52.11 · small** · script/compiler/src/main/kotlin/studio/script/compiler/resolve/PhoneClock.kt:63 and :69

'again' and 'next' are looked for as letters anywhere in the note. An ordinary remark sets the clock back or a day on, or gets a correct note refused.

Seen: '# PHONE: Kit, from 09:05, against the wind' after 17:30 gives 1 Jan 09:05 without a complaint. '..., next to the gate' gives 2 Jan 09:05. '# PHONE: Kit, from 09:30, Kit again' after 09:21 is refused with '09:30 is later than 09:21 above. The clock can go back inside one day only.' The order asks for 'the same ... again'.

Mend: Match 'the same <word> again' and 'the next <word>' as whole words, and otherwise ask with the sentence from unsaid().

**S02/30 · P52.12 · small** · script/compiler/src/test/kotlin/studio/script/compiler/SameMessagesTest.kt and PhoneFaultsTest.kt

There is no positive test for one message on three phones, although the order names it. There is also none for a block inside a block, which the order lists under PhoneFaultsTest.

Seen: All stayed green: PhoneTurnsMaker.kt:54 with the previous copy instead of the first; SameCheck refusing more than two copies, which made Crew on three phones an error; StoryNotes.kt:86 without 'it is StoryNote.Away', after which 'Close this stretch' no longer came for a nested block.

Mend: Test the crew message on three phones with both pairs of copies, and a nested block with its sentence.

**S02/31 · P52.09 · small** · script/compiler/src/main/kotlin/studio/script/compiler/resolve/PhoneCast.kt:77

A person's second phone can never be taken up, and nobody tells the writer. A guest who owns a phone always gets his own one.

Seen: Phones 'red' and 'old', both with owner = "ash": it compiles, 'old' stays without a conversation, and every '# PHONE: Ash' goes to 'red'. guests = ["ash"] on Kit's phone: '# PHONE: Ash' still goes to 'red', without a word. A guest entered on two phones silently gets the first. The plan says the people of the story carry more than one phone.

Mend: Refuse a second phone with the same owner, a guest who has a phone, and a guest on two phones with BIND_PHONE_INVALID at the line, or allow the id of a phone in the note.

**S02/32 · P52.09 · small** · kernel/src/main/kotlin/studio/kernel/Problem.kt:129 and :131; script/compiler/src/test/kotlin/studio/script/compiler/PhoneFaultsTest.kt:91-103

Two of the three codes in the contract are never raised, and the test for 'each kind of mistake gives its code at its line' checks only the line.

Seen: BIND_TABLE_REFERENCE and BIND_PHONE_THREAD_SHARED appear in the Kotlin sources only in their declaration in Problem.kt. An unknown name in names or guests gives BIND_INVALID, a double id BIND_DUPLICATE_KEY. aFaultInTheFileIsToldAtItsLine compares only it.ref?.line.

Mend: Either raise the codes or take them out of the contract, and compare the code in the test too.

**S02/33 · P52.10 · small** · script/compiler/src/main/kotlin/studio/script/compiler/check/PhoneCheck.kt:26 and :68-79

The advice in the error leads nowhere: a chat with oneself that is declared in cast.toml as the message asks is refused all the same.

Seen: cast.toml with { id = 'kit-notes', written = 'My notes', members = ['self'] } and '# PHONE: Kit / @ My notes / 09:01 ME: Milk.' gives STORY_PHONE_UNSURE: 'Nobody but the owner ... Else declare the chat and its members in cast.toml.'

Mend: Leave out of 'alone' the chats that cast.toml declares with the id of this phone.

## S07

**Confirmed:** P59.01, P59.02, P59.03, P59.07, P59.08, P59.09, P59.11

**S07/1 · P59.04 · serious** · engine/src/main/kotlin/studio/engine/paper/Papers.kt:118 and engine/src/test/kotlin/studio/engine/paper/Desk.kt:32

At the tip 09cd1f375 all 7 tests of PapersTest fail, because a test object that came in with P71.03 has the same full name as the private class Desk in Papers.kt.

Seen: Clean checkout, ':engine:test --tests *PapersTest': 7 of 7 red with NoSuchMethodError 'void studio.engine.paper.Desk.<init>(EpisodePack, List, Map)'. After renaming the test object in my checkout the same run was green, 7 of 7 plus PaperTargetsTest 4 of 4. Joined already has the test object and not yet Papers.kt, so the next join should break there too (not run). The ledger still says 7 of 7. Before this clash, at 30ab1d06c, four breaks turned the right tests red: a value put into look, enough at one place, a page without a record, a hidden later paper.

Mend: Rename one of the two (for example the private class to PaperTable­Desk or the test object to StatementDesk), run PapersTest and the P71 tests together. After that P59.04 deserves done.

**Second reader: it does not stand.** Mended by S07 itself. At 09cd1f375 it was true: `private class Desk` in Papers.kt:118 and the test's `internal object Desk` (Desk.kt:32) both have the full name studio.engine.paper.Desk. ac3cd9f6a renamed one of them. At 03ad23993 I ran PapersTest with the test object present: 7 of 7 green. Nothing left to do.

**S07/2 · P59.19 · serious** · surfaces/src/main/kotlin/studio/surfaces/paper/TornPose.kt:99 (rest returns -FARTHEST when touch is null)

Pieces overlap as soon as the loose one is shoved more than half its length aside: it can be pushed right over the held piece, and the screen then says 'The edges meet all along' and offers 'Use this piece', also for a stranger.

Seen: TornFit.moved(TornPose(slip, 0.2, 0), away = -1): slip 0.49 gives away 0.054; slip 0.51, 0.55 and 0.6 give away -0.6 with lies = true and light = NONE. The same with real touch events on the tool at 412 dp: finger 210 px left, then 330 px up on 'Half from the bin'. The state goes from 'Not touching yet' to 'The edges meet all along', the confirm word appears, and the picture shows the piece lying over the writing of the held one. The done-when says that pieces never overlap; paperNeverPassesThroughPaper only slips by about 0.01.

Mend: Limit slip to the range in which touch() has a value, or let rest() keep the last known rest (at least 0) beside the sheet; lies must be false when touch is null. Add a test that slips to both ends and pushes up.

**Second reader: it stands.** Shown at 03ad23993. TornFit.moved with away -1 leaves the pieces overlapping: slip 0.4 becomes 0.068, and 0.51/0.55/0.6 become away -0.6 with lies=true and light=NONE (TornPose.kt:99, rest() returns -FARTHEST when touch is null). With a real finger on the tool, for the stranger's half and for the coat half, the state goes from 'Not touching yet' to 'The edges meet all along' and confirm appears, while the picture shows the piece lying over the writing of the held one. Mend is right: lies must be false when touch is null, and slip must be limited to where the edges can still touch.

**S07/3 · P59.20 · serious** · surfaces/src/main/kotlin/studio/surfaces/paper/FoldDrawing.kt:131-133

A letter with creases both across and down shows loose crease lines in the air: after folding across, the lines of the down panels are still drawn over the full open height, through the heading of the screen.

Seen: Probe with PaperFolds(across = [0.5], down = [0.5]) on A4 in the real tool: action 'Fold along crease 1', state 'Folded: 210 by 149 mm'. The picture has two vertical lines from the folded sheet up to the top edge of the screen, through 'Which one belongs to it?'. When the packet lies on its side before the envelope they run to the right edge. No sample and no test has a crease down: putting the down crease in the wrong place in FoldDrawing.turned stays green.

Mend: Draw the down edges (and the shade rectangle beside them) inside the panels of the across axis, so that they are clipped and turned with the paper. Add a sample creased both ways with one picture folded across and one as a packet.

**Second reader: it stands.** Shown at 03ad23993 with PaperFolds([0.5],[0.5]). Folded across (state 'Folded: 210 by 149 mm'), vertical lines run from the sheet up to the top edge through the heading. With the packet on its side, lines run to the right edge. Cause: in FoldDrawing.kt:131-133 the flap paints edges and shade of the down axis outside the clip of the across axis. Mend is right: draw them inside both clips.

**S07/4 · P59.21 · serious** · surfaces/src/main/kotlin/studio/surfaces/paper/BarRuler.kt:133, BarSurface.kt PaperBar.says, script/model/.../story/PaperEdges.kt:182 (PaperBar.covers)

A Hindi word laid over a bar falls apart: every UTF-16 unit is drawn alone in its own cell, so vowel signs stand alone on dotted circles, and the length counts vowel signs as letters.

Seen: Word 'पिता' over a bar of 2: the picture shows प, a loose ि, त and a dotted circle on top of each other, and the line says 'पिता 2 अक्षर लंबा है', although a reader sees two letters. Over a bar of 4 it says that it fits exactly. covers('पिता') works with length 4, 'पति' with 3. No test of S07 for bars has a word in Devanagari, which decision 42 asks for.

Mend: Split words into grapheme clusters (BreakIterator) for the ruler, for says and for covers, and say in docs/bindings/papers.md that a bar has one block for each such letter. Test one pair in Devanagari.

**Second reader: it stands.** Shown at 03ad23993 (BarRuler.kt:133, PaperBar.says). पिता over a bar of 2 is drawn as separate units with dotted circles and the text says it is 2 letters too long; over a bar of 4 it says it fits. CORRECT THE MEND: do not put BreakIterator into script/model. That module is also compiled by tools/book3/second, and the count of conjuncts depends on the platform: on Java 21 दफ़्तर counts 4 and क्षमा 3. That newer Android libraries join conjuncts is from knowledge, not tested. Decision 59 names studio.kernel.Graphemes, which uses the pattern \X and gives the same Java numbers (I ran \X itself). Use that one place in ruler, says and covers, and pin one word with a conjunct in a test on Android, or the check and the picture can disagree on the phone.

**S07/5 · P59.15 · serious** · ui/phone/src/main/kotlin/studio/ui/phone/paper/MachineText.kt:62-69 (each) and 45-51

A sinking or pale letter tears Hindi writing apart: the style covers the consonant without its vowel sign, so the sign is drawn alone with a dotted circle.

Seen: TypedSheet with sinks 'क', worn 'प' and the line 'पिता की चाबी दफ़्तर में है। किताब मेज़ पर रखी है।': in the picture पिता, की, किताब, किसी and पीछे all show dotted circles; the same page without habits is drawn correctly. TypeHabits.valid accepts 'क', so a writer gets no warning. MachineTextTest has no Devanagari; taking the danda out of the full stop rule stays green as well.

Mend: Widen each range to the whole grapheme cluster before the style is laid on it, and add a Hindi line with vowel signs and a danda to MachineTextTest and to the picture.

**Second reader: it stands.** Shown at 03ad23993. TypedSheet with a sunk क and a worn प draws dotted circles in पिता, की, किताब, किसी, पीछे and खिड़की; the same page without the fault is correct. Cause: MachineText.kt:62-69 and 45-51 style and shift single Kotlin characters. The pieces cut for the tool show the same. Mend: style whole written letters with studio.kernel.Graphemes, as decision 59 says; a machine fault on a consonant then moves the whole letter with its vowel sign.

**S07/6 · P59.15 · serious** · docs/book3/hand/s07-files.patch (MachinePageShotsTest) and ledger/s07.csv

The [SHOT] check 'four machines on one sheet' does not exist in the branch. It is only text inside a patch for S06, so no build of S07 runs it.

Seen: At 09cd1f375 no test and no golden shows four machines; MachinePageShotsTest and files-four-machines-*.png appear only as added files inside docs/book3/hand/s07-files.patch. The ledger lists the picture as a check of P59.15.

Mend: Put the same picture into the tests of :ui:phone or :surfaces with TypedSheet, where S07 can run it, or keep P59.15 built until S06 has applied the patch and the test is green on joined.

**Second reader: it stands.** Stands as a fact, but the ledger is honest. No picture and no test with four machines exists on s07 (6ac92ded3), s06 (2f017054e) or joined (1c83e8f50): file search gives 0. It exists only inside docs/book3/hand/s07-files.patch (MachinePageShotsTest). The row P59.15 says so itself ('the picture waits for S06') and is `built`, not `done`. Consequence: the row may not become done before S06 applies the patch and the picture is recorded and looked at. Nothing to change in S07's code.

**S07/7 · P59.16 · serious** · surfaces/src/test/kotlin/studio/surfaces/paper/PaperShotsTest.kt (oneMachineOrTwo); ui/phone/src/main/kotlin/studio/ui/phone/paper/CutPair.kt:85

The picture test of the machine tool is red at the tip: P59.10 moved the two cuts of each row closer together and the reference pictures were not looked at and recorded again.

Seen: Clean checkout of 09cd1f375: oneMachineOrTwo fails on paper-machine-w360dp-h640dp-notnight-1.0.png, 1.5 per cent of the pixels differ (0.1 per cent allowed), in two builds with the same result. Side by side the gap between the two cuts has become narrower (GAP = 4 in CutPair). The other machine pictures come after this one in the same test and were not reached. At 30ab1d06c the test was green.

Mend: Decide which gap is right, look at the seven machine pictures and record them again, then run PaperShotsTest.

**Second reader: it does not stand.** Mended by S07 in 84887e666 and 846465737: the pictures were recorded again for the 4 dp gap. At 03ad23993 I ran PaperShotsTest: 4 of 4 green, oneMachineOrTwo included.

**S07/8 · P59.16 · serious** · ui/phone/src/main/kotlin/studio/ui/phone/paper/TypedCut.kt:59 (and take(SHORT), SENTENCES)

The cut-out word loses its last vowel sign in Hindi, and cuts can end inside a syllable, so the row shows a word that is not on the page.

Seen: TypedPaper.cut for the line 'पिता की चाबी दफ़्तर में है। ...': sinks 'प' gives 'पित' instead of 'पिता'; the line gap cut ends in 'किसी ने पीछे क' instead of 'की'. The cause is trim { !it.isLetterOrDigit() }, which takes a vowel sign for punctuation.

Mend: Keep combining marks when trimming and cut only between grapheme clusters. One Hindi case in MachineSurfaceTest or MachineTextTest.

**Second reader: it stands.** Shown at 03ad23993 (TypedCut.kt:59 and the cuts with take). For a sunk प the tool offers 'पित' out of पिता; for a worn म 'मेज', the dot of मेज़ is lost; a longer piece ends 'किसी ने पीछे क'; the picture of the tool shows 'खिड़क'. Mend: cut at whole written letters (studio.kernel.Graphemes), and the answer that is compared must be cut by the same rule, otherwise the right piece no longer matches the fault it proves.

**S07/9 · P59.17 · serious** · surfaces/src/test/snapshots/paper-light-*.png; ui/phone/src/main/kotlin/studio/ui/phone/paper/LitSheet.kt:52-54

The [SHOT] check of the card is not met: there is no picture with the light from the right on either road and none of the stills from above, so showing the wrong still is not noticed.

Seen: The card asks for overhead, left, above and right, as stills and through the shader, dark and light. There are six pictures: chosen (twice), overhead, shader-left, shader-above (dark) and stills-left. Break: the RIGHT and the TOP still both replaced by the LEFT picture. LightSurfaceTest, PaperReaderTest and PaperShotsTest stay green, at 30ab1d06c and at the tip. The [JVM] breaks (dents touchable overhead, a chosen place that stays without its light) were noticed.

Mend: Add stills-above, stills-right and shader-right and at least one dark still to LightSurfaceTest.

**Second reader: it stands.** Shown at 03ad23993. LightSurfaceTest takes six pictures: overhead, shader from the left, shader from above in the dark, stills from the left, chosen twice. None from the right, none of the stills from above, no dark one of the stills, though the card asks for overhead, left, above and right, as stills and through the shader, dark and light. I replaced RIGHT and TOP by LEFT in stills() (LitSheet.kt): LightSurfaceTest 2 of 2 stayed green (19 tests of the four paper classes, 0 failed). Mend: add the missing pictures; the ones of stills from the right and from above catch this break.

**S07/10 · P59.19 · serious** · surfaces/src/main/kotlin/studio/surfaces/paper/TornTable.kt:49-63

No test of the real build moves a piece with a finger, and none has an upright tear.

Seen: Break 1: drag() with along and side times zero, so a finger moves nothing. Break 2: turnSign() always positive, so an upright tear turns the wrong way. TornPoseTest, PaperReaderTest and PaperShotsTest stay green for both, at 30ab1d06c and at the tip. PaperFingersTest exists only on the desk bench, which by its own rule never counts as the Android build. In my picture of two A6 halves with an upright tear at 360 dp, about a quarter of the right half lies outside the screen even when closed.

Mend: Send touch events in one Android test (as OrderRowInputTest does): shove, push up, turn. Add a sample with an upright tear and centre the closed pair.

**Second reader: it stands.** Shown at 03ad23993. I multiplied both ways of the finger in TornTable.drag by 0, so the piece can only be turned, and let turnSign always return FORWARD, so an upright tear turns the wrong way. TornPoseTest 5, PaperReaderTest 8 and PaperShotsTest 4 all stayed green. No sample with an upright tear exists; my own picture of one shows the right half running out of the screen at 360 dp even when closed. Mend: a test that pulls with a real finger on TornSurface for a level and an upright tear and reads slip, away and lean, plus one upright picture at 360 dp. The size at 360 dp needs a repair too, a test alone is not enough.

**S07/11 · P59.20 · small** · surfaces/src/main/kotlin/studio/surfaces/paper/FoldTable.kt:52, FoldStage.kt:50

Two rules of the fold table can be broken unnoticed: the packet comes out of the envelope before it is folded again, and folding is immediate under reduced motion.

Seen: slide.snapTo(OUT) removed from fold(), and foldTime() lengthened for reduced motion: FoldPoseTest, PaperReaderTest and PaperShotsTest stay green, at 30ab1d06c and at the tip. The second rule is in the card ('at once under reduced motion').

Mend: One reader test: slide in, open a crease, expect 'Slide it in' again; and one that folds and reads the drawn turn after a single frame.

**S07/12 · P59.20 · small** · surfaces/src/main/kotlin/studio/surfaces/paper/FoldSurface.kt:38, TornSurface.kt:72

When the app is killed and opened again the chosen envelope or piece is still chosen, but all folds and the place of the piece are lost.

Seen: Probe that saves and restores the state registry. Letter: before 'Folded: 210 by 99 mm, It goes in, Long envelope', after 'Folded: 210 by 297 mm' with 'Slide it in'. Torn page: before 'The edges meet all along', after 'Not touching yet'. The bar tool and the lamp keep their state in the same probe.

Mend: rememberSaveable with a saver for the turned creases and whether it was pushed in, and for TornPose.

**S07/13 · P59.21 · small** · surfaces/src/main/kotlin/studio/surfaces/paper/BarRuler.kt:79 and 132

A bar that wraps into a second row gets a wrong ruler: all its letters are squeezed onto the first row and the rest of the bar has no measure.

Seen: 'Paid to' plus 24 blocks 'on Monday' at 360 dp and font 1.5: the bar breaks into a long and a short piece. The ruler draws 24 cells on the first piece, narrower than the letters of the page, and nothing on the second; the word 'Norton and Weatherby Bros' lies only over the first row.

Mend: Use every box that inkBoxes returns and take the cell width from the letters in that row.

**S07/14 · P59.11 · small** · ui/phone/src/main/kotlin/studio/ui/phone/paper/LampState.kt:92-98 with LampView.kt:96

When the phone is tilted the lamp moves to a low light and places become touchable, but a player with a screen reader still hears 'Lamp overhead'.

Seen: Probe with a HandTilt that reports (-0.95, 0) for three seconds right after opening: the live region stays 'Lamp overhead' while 'Low lamp on the left' is selected and 'No 3864' and 'at 18:30' can be touched. The comment in LampState says that a screen reader's page must not change by itself; that only holds after a stop was pressed. P59Wiring now passes the tilt on, so this can reach a player.

Mend: Update rest when the tilted lamp has been quiet for a moment, or do not follow the tilt while a screen reader is on.

**S07/15 · P59.11 · small** · ui/phone/src/main/kotlin/studio/ui/phone/paper/LampHands.kt:63, LampView.kt:84 and 119

A lamp that no finger can move, a tilt that is followed under reduced motion and a pose that is not measured anew all stay green.

Seen: Breaks: pan times zero in LampHands.drag, '!Studio.reduceMotion' removed, lamp.lift() removed on pause. LampStateTest, LightSurfaceTest and PaperReaderTest stay green, at 30ab1d06c and at the tip. The finger test exists only on the desk bench. With the code as it is, my own touch probe in the Android build moved the lamp correctly.

Mend: One Android test that draws a finger across the sheet and expects the left stop, and one with a fake HandTilt under reduced motion and after a pause.

**S07/16 · P59.09 · small** · render/fx/src/main/kotlin/studio/render/fx/relief/relief.agsl (float left = smoothstep(-0.05, 0.05, -lamp.x))

Swapping the left and the right height channel of the shader is noticed by nobody.

Seen: -lamp.x changed to lamp.x: test_relief.py 6 of 6 green, ReliefTest 3 of 3 green, all pictures of LightSurfaceTest green. ReliefTest uses a grey height map, and in the fixture no dent is declared for the left alone or the right alone. A dent meant for one side would show under the opposite lamp while the touch places stay on the right side.

Mend: Give the test map a groove in one channel only, and expect it under that lamp and not under the other.

**S07/17 · P59.03 · small** · script/compiler/src/main/kotlin/studio/script/compiler/paper/PaperQuestions.kt:98 and the branch 'bars'

Two rules of PaperQuestions are not tested: earlier and later must be two papers, and a bar of the second copy is a valid answer.

Seen: At the tip: '|| earlier === later' removed, and the later paper left out of the bars. PaperGroundTest 5 of 5 and PaperRulesTest 8 of 8 stay green. The first guards against same(note, note, 3), which every sheet proves with itself. With the second broken, a sound two-copy question whose answer lies on the later copy would be refused.

Mend: Add both cases to anAnswerLiesOnTheTableOfItsQuestion.

**S07/18 · P59.02 · small** · script/compiler/src/main/kotlin/studio/script/compiler/paper/PaperChecks.kt (nearlyFits)

The check for a stranger that nearly closes is only tested for slips in one direction.

Seen: (-SLIPS..SLIPS) changed to (0..SLIPS): PaperRulesTest stays green at the tip. Each pair is compared in one order only, so a stranger that closes when shoved the other way would pass.

Mend: Add a stranger whose teeth are the true ones moved by a few hundredths the other way.

**S07/19 · P59.01 · small** · script/model/src/main/kotlin/studio/script/model/story/PaperTable.kt:22, PaperLight.kt:73 (PaperDent.valid, PaperLayer.valid), TypeHabits.valid

Four limits of the table can be removed without any test noticing, among them the rule that a record which contradicts itself is left out while the game runs.

Seen: At the tip all four together: 'takeIf { it.fault() == null }' removed from the reader; a dent without any side counted as sound; a layer whose 'from' reaches or passes 'clear'; any margin. PaperTableTest 10 of 10 and PapersTest 7 of 7 (with the name clash renamed) stay green. With from equal to clear my probe got strength NaN.

Mend: Put one readable but contradictory sheet into the table that the reader test loads, and one line for each limit into the fault test.

**S07/20 · P59.04 · small** · engine/src/main/kotlin/studio/engine/paper/Papers.kt:126

Nobody notices when a paper of another episode is accepted as a page of this one.

Seen: The comparison of the document's origin with season and episode of the running pack replaced by 'file.source is FileContent.Document': PapersTest 7 of 7 stays green, at 30ab1d06c and at the tip with the name clash renamed.

Mend: Add a revealed document of an earlier episode with the same id to PapersTest and expect no page.

**S07/21 · P59.16 · small** · ui/phone/src/main/kotlin/studio/ui/phone/paper/TypedSheet.kt:68-70; surfaces/.../paper/PaperShotsTest.kt (oneMachineOrTwo)

A long page is cut off at the foot of the drawn sheet without a way to reach the rest, and the picture 'three kept' from the card is missing.

Seen: 70 lines of 65 letters on A4: the sheet stops at line 18 on a 360 dp wide sheet and at line 16 in the tool; it neither scrolls nor shows that more follows. The pictures keep none, one or two habits, never three.

Mend: Tell the writer when a page of table 'papers' has more rows than its sheet can show, or let the two pages scroll together; add the third kept habit to the sample picture.

## S09

**Confirmed:** P63.07, P63.26, P63.32, P63.33

**S09/1 · P63.02 · serious** · engine/src/main/kotlin/studio/engine/social/SocialFold.kt:146-151 (Host.post) and :85

A post that was taken down goes on talking: its likes keep rising and its comments stay, including new ones. The work order says a comment whose post is gone is not shown.

Seen: Mounted app, real session. Post by Ann at 20:01 with tallies 4 (20:00) and 90 (22:00), one comment at 20:02, taken down at 21:00, a second comment at 21:05. The screen reader hears at 21:05 'Ann, 20:01. 4 likes. 2 comments. Taken down at 21:00' and at 22:00 'Ann, 20:01. 90 likes. 2 comments. Taken down at 21:00'. The page of the post shows both comments in full ('I saw you', 'Why did you delete it'). For a reel, PostView.reel still holds clip, poster and its description after the deletion.

Mend: When line.change.gone is true and it is not the player's kept wording, return the PostView without likes, reel and comments, or, if a deleted post shall keep its comments on purpose, freeze likes at the minute of the deletion and change the sentence in the work order. Test: a post with a later tally and a later comment, taken down in between.

**Second reader: it stands.** Shown again at S09's tip 10e4464ad. After a post is taken down at 21:00 the feed says 'Ann, 20:01. 90 likes. 2 comments. Taken down at 21:00'. The page shows both comments, also 'Why did you delete it' from 21:05. Likes still grow from 4 to 90 at 22:00, and a deleted reel keeps the words 'A hand on a door'. Card P63 says: a comment whose post is gone is not shown (SocialFold.kt, Host.post). Mend is right, with one condition: what the player kept must stay in Feed.kept in the words of that moment.

**S09/2 · P63.03 · serious** · engine/src/main/kotlin/studio/engine/social/SocialFold.kt:155-167 (Host.story)

A story that was taken down still counts as up: its ring burns on, the time left is still told, and watchers and comments go on arriving. Nothing says that it is gone.

Seen: Fold probe: story of 600 minutes, taken down at 21:00. At 21:06 up=true, left=544, body=null. At 23:00 up=true and a watcher of 22:00, an hour after the deletion, is listed, with both comments. In the mounted app the strip says 'Story by Ann. 8 hours left.' for the empty story at 21:05 and at 22:00.

Mend: Treat a story whose change is gone like an ended one at the minute of the deletion: left 0, no watchers, no comments, endsAt = the minute it was taken down, and a word that says 'Taken down'. Test it in StoryLifeTest and in the strip.

**Second reader: it stands.** Shown again at 10e4464ad (SocialFold.kt, Host.story). A story taken down at 21:00 has body=null, but at 21:05 up=true with 565 minutes left, and at 23:00 up=true with 450 left while its watchers grow from 1 to 2 and its comment stays. The strip still says 'Story by Ann. 9 hours left.' Mend: end a story at the moment of deletion, with no watchers and no comments, unless the player kept it.

**S09/3 · P63.15 · serious** · apps/social/src/main/kotlin/studio/apps/social/story/StoryScreen.kt:86 (StoryDeck.start, coerceAtLeast(FIRST))

Touching a story that has nothing to show opens somebody else's story and marks that one as seen. The same happens when the app was killed inside a story and that story is over when the screen comes back.

Seen: Mounted app: Ann's story was taken down, Ben's is up. Touching 'Story by Ann' shows 'Ben, 20:00, Ben lights, 8 hours left', and player.watched is [s2], Ben's. Second probe: StoryScreen opened with first = 'ann', whose story has ended, beside two that are up. It shows Ben's picture and look() was called with 'ben'. The page to return to is kept through a kill as (STORY, id), so it comes in through this door.

Mend: If the story asked for is not among the opened ones, leave the screen instead of starting at the first. Test: the first one is over, others are up; nothing is shown and nothing is marked as seen.

**Second reader: it stands.** Shown again at 10e4464ad. A touch on 'Story by Ann' (taken down) opens 'Ben, 20:05, Ben lights'. StoryScreen opened alone with first='ann' and no words for ann reports look('ben') although nobody touched Ben, so Ben counts as seen. Cause: StoryDeck.start with coerceAtLeast(FIRST), StoryScreen.kt:86. Smaller than claimed: a ring that ran out normally cannot be touched ('does not answer'). So it concerns only taken-down stories and, from reading the code, the return after a kill. Mend: when the wanted story is not among those opened, show that it is gone or go back, and never call look for another one.

**S09/4 · P63.15 · serious** · engine/src/main/kotlin/studio/engine/social/Attend.kt:42 (touchKeep); StoryScreen.kt:178

What was taken down, or has ended without being kept, can still be kept, and its words come back. The rule 'you learn it by losing something once' can be walked around.

Seen: Real session: a post taken down has words = null, Social.keep returns SavePin(pond, 1), and after playing it Feed.kept is ['Home by nine']. A story that ended (up=false, words=null) has the words 'Look at this sleeve' and kept=true after Social.keep. On the screen: a story taken down while it is open, after turning away and back, shows an empty frame 'Up until 08:10', '2 people watched' and still the word 'Keep'. In the app the same touch gave back 'Ann secret'.

Mend: Social.keep returns null when line.body is null and the player does not hold it yet; an existing pin can still be given back where that is wanted. Ask the engine and not only the page. Tests: keep on a deleted post, on an ended story and on a deleted story.

**Second reader: it stands.** Shown again at 10e4464ad. I opened Ann's story, it was taken down while open, I turned to the next and back: the page has no words any more but offers 'Keep'. After the touch the button says 'Let go' and Feed.kept = ['Ann secret']: the deleted words are back. Social.keep also returns SavePin for a deleted post whose body is null, though its page does not offer the button. Cause: Attend.kt:42 touchKeep never looks at the body, and StoryScreen Hands shows Keep for up && take. CORRECT THE MEND: refuse only SavePin when nothing is left to read; DropPin must go on working, or the player could never let go of something he kept before the deletion.

**S09/5 · P63.13 · serious** · apps/social/src/main/kotlin/studio/apps/social/feed/FeedRows.kt:39 (key 'post:' + id); engine SocialFold.kt (named)

Two rows with the same id crash the app as soon as the second one comes in.

Seen: Mounted app with a post 'tea' and a reel 'tea' in one episode: IllegalArgumentException 'Key "post:tea" was already used'. The compiler refuses equal ids only inside one kind of block of one file (StoryReader.kt:98), not between post and reel. In the fold, two episodes that both name a post 'gate' give two entries with the id 'gate', and a comment of the second evening is put under only one of them.

Mend: Make the row key from the place (episode/thread/seq), which is unique, as NoteFace already does, and let the compiler refuse an id used twice across kinds and episodes. Test: a post and a reel with one id, and the same id in two episodes.

**Second reader: it does not stand.** True at 81380dc38: the same post id in two episodes makes the feed fail with IllegalArgumentException 'Key "post:tea" was already used', and the screen still does so if given such data (I saw it at 10e4464ad too). But S09's tip refuses such a title: SocialRules.twice (25775ca4e) compares the ids of the whole season and reports 'Two things are called ...' in the second episode's file. SocialRulesTest, which checks exactly this, is green, 8 of 8, at 10e4464ad. No title that compiles can reach the crash. Do not make the keys unique by adding the episode: comments of a later episode name the post by its id.

**S09/6 · P63.13 · serious** · apps/social/src/main/kotlin/studio/apps/social/feed/Faces.kt:100 (person)

The feed shows the full number of somebody whose number is masked in the chats.

Seen: Contact of kind UNKNOWN_NUMBER named '+91 90000 00000' posts in the feed. The feed reads '+91 90000 00000, 20:00. Who am I'. maskedNumber(), which the chat uses for the same contact, gives four dots. The same function names writers of comments and the people who watched a story.

Mend: In Faces.person use maskedNumber(contact.name) for ContactKind.UNKNOWN_NUMBER and leave the portrait out, as the chat does. Do not fall back to the raw contact id when the contact is missing. Add one test.

**Second reader: it stands.** Shown again at 10e4464ad. For a contact of kind UNKNOWN_NUMBER named '+91 90000 00000', Faces.person (Faces.kt:100) gives the full number, while the chat's maskedNumber gives dots only. The feed therefore shows what the rest of the phone hides. Mend: pass the name through the same maskedNumber in Faces.person, also for the letters in the picture circle and for the spoken text.

**S09/7 · P63.01 · serious** · script/model/src/main/kotlin/studio/script/model/story/Social.kt:122 (StoryTable("social", serializer()) without picture = true)

Mending one letter in a description, or changing a number of likes, makes every player who is in the middle of that episode start it again.

Seen: Two packs that differ only in Account.about ('Late trians' and 'Late trains') have different structure hashes, and so do two that differ only in one like count (4 and 5). By reading, not by a restore run: UpdatePolicy.kt answers a different structure hash with RESTART. The tables 'stream' and 'edits' of the same crew are picture tables and do not do this, and StructureHash itself says never to include a caption or a line. The breaks of the types themselves (blank words of a reel, the name of an effect) turned SocialTableTest and StreamsModelTest red.

Mend: Declare the table with picture = true, before any tester build exists, because it moves the data from tables to direction. Test: a changed about text and a changed tally keep the structure hash.

**Second reader: it stands.** Shown again at 10e4464ad. Correcting one word in an account's text changes StructureHash from 0cb0b3b3ab0e to ea157c0a200a, and changing a number of likes from 82509180adb2 to 968ef6a7c466. UpdatePolicy.update restarts the episode when the hash differs. Social.kt:124 is StoryTable("social", serializer()) without picture=true. Mend is right and is now decision 60. Nothing in the engine's rules reads this table; the only reader is FeedLines.kt, for the screen. Look once that this reader finds the table in its new place.

**S09/8 · P63.03 · small** · engine/src/main/kotlin/studio/engine/social/SocialFold.kt:164

Break that stayed green: an ended story may keep its watchers and its comments in the data, and no test notices. This is the pocket's central promise.

Seen: I returned row.watchers and all comments for an ended, unkept story. All social tests and the whole of :apps:social stayed green, at c0d6ded01 and in a run of 151 tests at 81380dc38. anEmptyRingHoldsNoWordThatCouldBeReadAloud uses a story without watchers and without comments. The other two breaks of this pocket (empty ring one minute too long, more than a whole life after the clock is set back) turned StoryLifeTest red.

Mend: Give the story in StoryLifeTest a watcher and a comment and check that both are gone at its end.

**S09/9 · P63.05 · small** · engine/src/main/kotlin/studio/engine/edit/Wording.kt:75 and :101

Two breaks stayed green, and one of the pocket's own checks has no test: 'a change bound to a line of another thread is refused with a problem'.

Seen: Removing the filter in sources() that keeps the line of a deletion from being a place to pin, and removing isNotBlank so that an edit with empty words empties a message, both left all tests green at both commits. In WordingTest and in the compiler's sources I found no test and no rule that refuses a change bound to another thread. asOf with < instead of <= did turn 2 tests of WordingTest red.

Mend: Add the two cases to WordingTest, and the refusal where the table is bound, or move that check in the work order to the pocket that builds it (P63.08).

**S09/10 · P63.02 · small** · engine/src/main/kotlin/studio/engine/social/SocialFold.kt:178 (newest)

Break that stayed green: without the episode in the order of the feed, lines of two evenings would be mixed when they have no minute.

Seen: I removed .thenByDescending { it.place.episode }. All tests stayed green at both commits. A title without minutes, the case of a plain unbound feed, sorts by this alone. Other breaks of this pocket went red: a tally counted one minute late (SocialFeedTest, SocialAccountTest) and the seeds shown twice (SocialReaderTest).

Mend: One test with two episodes whose lines have no minute.

**S09/11 · P63.14 · small** · apps/social/src/main/kotlin/studio/apps/social/story/BurningRing.kt:24 and :41, StoryStrip.kt:173

Three breaks of the ring stayed green: the running out may take 9 seconds, an empty frame may answer a touch, and the line of a seen story need not become thick again in its last hour.

Seen: RUN_MS = 9000; the card always pressable; the last-hour rule removed from ringInk. Every test and picture of :apps:social stayed green at both commits. The ledger itself says that no test holds the 400 ms. At c0d6ded01 the committed social-strip pictures exist only at 412 dp, while the ledger says both sizes. The words for the time left did turn SocialWordsTest red.

Mend: A test with the virtual clock (picture still there at 200 ms, frame empty at 450 ms, at once without motion), one that an ended card has no click action, and a seen card in its last hour in the pictures, also at 360 dp.

**S09/12 · P63.07 · small** · script/model/src/main/kotlin/studio/script/model/StreamWords.kt:11

A time of day before the word for viewers is read as a number of viewers.

Seen: countIn('Kay stood there at 21.30 watching the gate') gives 2130, the same with 21:30 gives 30, '1.5 watching' gives 5, and 'In room 12 watching · 1,204 watching' gives 12. In a caption of the live room this replaces the true number. With a Hindi word for viewers, '7 लोगों को नोटिस गया' counts as 7 for the word लोग, because the end of a word ignores vowel signs (decision 42). Titles cannot set that word yet: Room.kt always uses the defaults.

Mend: Accept groups only as whole thousands or lakhs (last group three digits), refuse a number that follows a digit and a point or colon, take the last match, and count combining marks as part of a word. Tests: a time with a point, a time with a colon, one pair in Devanagari.

**S09/13 · P63.12 · small** · script/model/src/main/kotlin/studio/script/model/words/P63Words.kt:69 and :192

Break that stayed green: a key without any words is not noticed, although the pocket's check says that every key exists in three languages.

Seen: I removed the line of STREAM_IDLE and left its key. WordsTest and all of :apps:social stayed green at both commits. A wrong Hindi form did turn everyWordOfEveryPhaseKeepsTheRules red. The page itself is good: I looked at the feed by day and in Hindi by night in large type, the strip and the story, and could not name a real app for any of them.

Mend: A test that takes every key of P63Words and asks for its words in the three languages. The second signature still needs the person's page, the post, the clip and the live room.

**S09/14 · P63.35 · small** · apps/files/src/main/kotlin/studio/apps/files/find/FindStrip.kt:95-96

Break that stayed green: the two arrows may say the wrong thing to a blind player. The checks 'next and previous with keys and by voice' and 'count spoken' have no test.

Seen: At 81380dc38 I let the arrow back say 'Next place' and the arrow on say 'Close the search', and made the live region interrupt. FindViewTest and FindStripShotsTest stayed green. The order names FindStripTest, which does not exist. Other breaks went red: arrows that stop at the end (FindViewTest), 'keep' missing when nothing is found, and marks at the wrong place on the rail (both FindStripShotsTest).

Mend: FindStripTest on Robolectric: press both arrows by their spoken names, read the count from the semantics, press keep when nothing is found.

## S10

**Confirmed:** P64.01, P64.03, P64.08, P64.16, P64.19

**S10/1 · P64.02 · serious** · engine/src/main/kotlin/studio/engine/director/PlaybackControls.kt:39 (thaw)

After a long absence with the app still in memory, the countdown runs out behind the recap, so the player loses an answer he could not see. The order says a recap stops the clock.

Seen: My engine test: a question with 8 s, 3 s spent, Pause, 7 hours away, Resume. The state then has recap = Recap(...) and at the same time deadline.untilMs set with 5000 ms left; after one minute on the recap the director had sent Timeout(interaction=0). thaw() sets the recap but never waitingForRecap, which only a restore sets. ui/phone/src/main/kotlin/studio/ui/phone/notify/SessionNoticeSurfaces.kt:79 shows the recap in place of the other surfaces. DeadlineLoopTest checks only the recap after a restore. No title uses a deadline yet, so no player meets it today.

Mend: Let thaw() hold the clocks while its recap is open, in the same way as after a restore, and start them when the recap is left. Add the test pause, 7 h, resume, one minute, no Timeout.

**Second reader: it stands.** Shown at 8b135d241. Pause at 3 s, stay away 7 hours, Resume: the recap is on the screen and the deadline runs with 5000 ms left; one minute later inputs=[Timeout(0)], the question is answered while the recap covers it (PlaybackControls.kt:39, thaw). THE MEND MUST BE CORRECTED. I tried 'hold while recap != null': 5 existing tests turn red (DeadlineTest x2, DeadlineLoopTest, PauseResumeTest x2), because the recap is set after far shorter breaks too. And Intent.DismissRecap is ignored when restoredRecap is null (SessionPlayback.kt:131-138), so the story then stands still for ever. Right: hold only after more than RETURN_AFTER_MS (6 hours, the phone's own limit for showing it), and let DismissRecap free a recap held in memory, also when no recap page is shown because the episode has no clock.

**S10/2 · P64.07 · serious** · script/compiler/src/main/kotlin/studio/script/compiler/resolve/ThreadResolver.kt:66 with kernel/src/main/kotlin/studio/kernel/Slug.kt:6

Two callers whose names are written in Hindi cannot both have a call in one title.

Seen: My compiler test with the made-up contacts मीना and मीनू, each with '@ CALL · <name>': ERROR SEMANTIC_THREAD_COLLISION 'Two thread headings share an identifier. Rename one heading or assign distinct IDs.' and after it 'Somebody else is on the line.' The slug keeps only a-z and 0-9, so both headings become 'call'. Declaring both threads in the cast with ids of their own, which the message advises, gives the same error. One Hindi caller compiles, with the thread id 'call'.

Mend: Build the id of a call thread from the id of the contact (call-<contact id>) and not from the written heading, and let a declared id win before slugs are compared. Test two Devanagari names that differ only in a vowel sign.

**Second reader: it stands.** Shown at 8b135d241. Two contacts मीना and मीनू: SEMANTIC_THREAD_COLLISION at line 9 and 'Somebody else is on the line', the title does not compile. The same with threads declared as call-ravi and call-maa. One Hindi caller alone gets the thread id 'call'. Cause: ThreadResolver.kt:66 makes the id from the written name, and Hindi letters vanish. Mend: use the contact's id. Condition: the id changes only where contact id and written name differ; no title outside _fixtures uses `@ CALL` today, so no save is touched now. Later it would break running saves, so do it before the first title uses calls.

**S10/3 · P64.07 · serious** · script/compiler/src/main/kotlin/studio/script/compiler/resolve/CallResolver.kt:89 (Item.Choice)

A call that ends inside an answer is refused as a call that never ends, although every road ends it.

Seen: Two scripts in my compiler test: in one every answer hangs up ('- [ok] Bye => * Voice call ended · Ravi · 0 min 05 sec'), in the other one answer hangs up and the other road ends the call later. Both give ERROR STORY_RULE_FAILED at line 5: "This call never ends. Close it with '* Voice call ended · …' on every road." The walk calls only spoken() for a choice and does not read the lines that an answer brings. The engine supports this form, CallLogEdgesTest has a kept call that ends inside an answer.

Mend: Walk the lines of each answer like the arms of a branch: the call is closed when each road has closed it, and half open when only some have. Test both scripts.

**Second reader: it stands.** Shown at 8b135d241. A call in which every answer hangs up, and a call with the end in only one answer, are both refused with STORY_RULE_FAILED at line 5, 'This call never ends' (CallResolver.kt:89, Item.Choice is not looked into). Playing such a call needs no new code: CallScript already reads an end inside an answer. Mend: look inside the answers. A road counts as ended only if every answer ends the call or the text after the choice does; otherwise a call that really stays open on one road would pass.

**S10/4 · P64.10 · serious** · engine/src/main/kotlin/studio/engine/query/CallLog.kt:149 (connect) and :165 (open is cleared only in end)

The call log can put a call under the wrong person and lose the real one, because an unanswered ring stays open until any call ends.

Seen: My engine tests, built from story events. (a) Ravi rings, nobody answers, the story goes on, later an off-screen 'call ended · Maa · 52 s': the log has one row, Ravi, Answered, 52 s, and none for Maa. (b) The same after 'Calling · Ravi': Ravi, Placed, 52 s. (c) Maa rings and is not answered, later a call on Ravi's line without a ring: Maa, Answered, 52 s, Ravi is missing. The order of P64.07 allows an end without its call as something that happened off the screen.

Mend: Connect an end or a spoken line only to an open call of the same contact, otherwise add a new row. Clear open when a missed call, another person's call or an end by somebody else comes. Test the three cases.

**Second reader: it stands.** Shown at 8b135d241 (CallLog.kt:149 connect, :165). Ravi rings and nobody answers, later a call with Maa ends: the list has one row, 'Ravi, answered, 52 s'. Dialling Ravi, then Maa ends: 'Ravi, placed, 52 s'. Maa rings and is missed, later Ravi's line: 'Maa, answered, 52 s', and Ravi is missing. So the list, a piece of evidence, names the wrong person. Mend: an open ring may be continued only by the same contact, otherwise it is closed as missed and a new row starts.

**S10/5 · P64.10 · small** · engine/src/main/kotlin/studio/engine/query/CallLog.kt:100

One unanswered call shows as two missed calls and counts twice as unseen.

Seen: Ravi 'Incoming' followed by 'Missed · Ravi' gives two rows with Way.Missed in my engine test, where one was expected. The badge number unseen is the count of these rows, so it is 2.

Mend: Let call.missed close the open ring of the same contact instead of adding a row, and add a row only when there was no ring.

**S10/6 · P64.10 · small** · engine/src/main/kotlin/studio/engine/query/CallLog.kt:73 and :178, engine/src/main/kotlin/studio/engine/query/ArgumentView.kt:163, engine/src/main/kotlin/studio/engine/search/SessionSearch.kt:161

Four rules of the pocket are guarded by no test in the whole engine module.

Seen: All four broken at once, :engine:test had 985 tests and none of the call log or search tests went red: (1) a call that is still running appears in the log, (2) a ring declined with a message counts as Missed, (3) spoken words of a call can be quoted in an argument, (4) spoken words of the running episode are found by the search. On 46c42ef38 my own tests went red for (1) and (4), so these breaks do change what the player sees. CallLogTest looks for the spoken word only in a finished episode.

Mend: Add to CallLogTest: the log during a connected call, a decline with a message, and the search and the quotable message for a spoken word while its episode is running.

**S10/7 · P64.02 · small** · engine/src/main/kotlin/studio/engine/session/SessionClock.kt:36-38 (tooLate)

The rule that a late answer loses is tested only for Choose. For Present, Submit and Act it can disappear unnoticed.

Seen: With the three lines for Present, Submit and Act removed, all existing tests of :engine:test stay green. DeadlineTest sends only Input.Choose.

Mend: Run the tie test of DeadlineTest over all four kinds of input.

**S10/8 · P64.07 · small** · script/compiler/src/main/kotlin/studio/script/compiler/resolve/CallResolver.kt:18 and ContextResolver.kt:174

Two rules are guarded by no compiler test, and nothing there guards the promise that the old packs stay byte for byte the same.

Seen: Both broken at once, all 499 tests of :script:compiler:test stay green. Without the ME filter the player's own character can ring himself, and the script compiles without a problem (the present code refuses it with two errors). Without 'current == call' the pack titles/_fixtures/mini s1/e01 changes its content (hash 01df794351b384f3 becomes b61570d28a72ad2f, same size). theOldEpisodesHaveNoCallAndNoNewProblem compares only thread ids and problems. I compared the packs by hand on 46c42ef38 against its merge base 02c7ddba1: they are the same, so the promise holds today. I did not run the :sim tests against this break.

Mend: Add a case for a call from the player himself, and keep the hashes of the old packs and of _fixtures/mini in the test.

**S10/9 · P64.08 · small** · engine/src/main/kotlin/studio/engine/director/CallTrack.kt:239, test CallTrackTest.kt:105

The test no longer notices when somebody else's end cuts off a ringing call.

Seen: With the line 'if (waits && with != other) return' removed all existing engine tests stay green. The states of Incoming Ravi, ended Maa, Incoming Ravi, ended Ravi change from Idle, Ringing, Ringing, Ringing, Ended to Idle, Ringing, Idle, Ringing, Ended. On 38d351ece the same break still turned anEndWithoutItsCallChangesNothing red. Today its story goes on with a message that hushes the line anyway, and the expected list ends with Idle in both cases.

Mend: Assert the state at the moment of the stranger's end, or let the story of the test go on with the ringing call and its own end.

**S10/10 · P64.16 · small** · apps/calls/src/main/kotlin/studio/apps/calls/sound/CallSound.kt:27

The order says the call holds the one voice from the ring to the end and a note that was speaking stops. Nothing in the calls app takes that lease yet.

Seen: A search of apps/calls/src/main on 8b135d241 finds no use of TitleSound or of its lease (media/src/main/kotlin/studio/media/audio/TitleSound.kt:103); CallsPlugin.kt:47 passes only host::cue. I read this in the code and did not hear it on a phone. The ledger of the crew names only the hold during a real call as work for P64.13, not the lease.

Mend: Take the lease in P64.13 from ring to end, with a test that a playing voice note stops when the phone rings, and write in the ledger that it is still open.

## S11

**Confirmed:** P65.01, P65.03, P65.05, P65.07, P65.08, P65.09, P65.10, P65.11

**S11/1 · P65.02 · serious** · app/src/test/kotlin/studio/app/PluginWiringTest.kt, everyDeclaredKindHasARegistrationOrAnExplicitPendingEntry; app/src/main/kotlin/studio/app/book3/P72Wiring.kt

The named test of this pocket is red on the joined code, and no page says so.

Seen: On the untouched checkout, g.sh :app:testDebugUnitTest --tests '*PluginWiringTest' gave 7 tests, 1 failed: expected [clock, compare, search, cross] but was [case, clock, search, compare, cross]. titles/_fixtures/p72/title.toml declares a tool of kind case, and P72Wiring is empty, so nobody registers it. The other breaks were noticed: the phases placed before Book 1's apps, a lost gesture, a coach in every tool, and phases missing from the catalog.

Mend: Register the case tool in P72Wiring, or add it to PluginWiring.pendingTools with the pocket that will bring it. Then run the test again on joined.

**Second reader: it does not stand.** Mended. eb92aed27 names the one tool still waiting in PluginWiringTest (waitingTools = setOf("case")). At joined eec2e1626 I ran it: 9 of 9 green. What remains is only the honest note that the tool 'case' is not mounted yet.

**S11/2 · P65.06 · serious** · build-logic/convention/src/main/kotlin/GateScope.kt:27 (readers) and GateScopeTest.aNewTitleIsReadByTheCompilerAndPlayedByTheRobotOnly

After a merge that changes a title, the join gate leaves out modules whose tests read titles. This is how the red PluginWiringTest slipped through.

Seen: I changed titles/_fixtures/p72/title.toml, titles/_fixtures/exprs.txt and docs/bindings/README.md and ran gateFast -Pstudio.gate.base=HEAD --dry-run. It plans only the tests of :script:compiler, :script:cli and :sim. But :app reads every compiled title (PluginWiringTest), :kernel reads exprs.txt (kernel/build.gradle.kts:9), and :engine, :script:model, :render:scene3d, :apps:evidence and :surfaces read titles/_fixtures as well. A change under docs/bindings/ alone plans no test at all, although BindingsReferenceTest reads that folder: the entry docs/bindings.md does not match it. docs/gate.md promises the modules that read titles, and does not list this under what is left to the whole gate.

Mend: Add every module that reads titles or build/titles to readers, and add docs/bindings/. Best: derive the list from the declared test inputs, or let GateScopeTest compare it with them.

**Second reader: it stands.** Stands in part. Dry runs of gateFast with a base at joined 1c83e8f50 and one commit before: a changed titles/_fixtures/mini/seasons/s1/e1.story or p72/title.toml starts only the tests of :sim, :script:cli and :script:compiler. The tests of :engine, :app, :apps:chat, :apps:files, :surfaces, :ui:phone and :panel read build/titles, the compiled titles, and are skipped, though docs/gate.md promises 'the modules that read titles'. A changed docs/bindings/README.md starts no test at all, though BindingsReferenceTest and TargetHeadsTest read docs/bindings: the map (GateScope.kt, readers) has only 'docs/bindings.md'. Not true any more: exprs.txt does start :kernel. Mend: after a title counts as changed, add the modules whose build file depends on compileTitles, and add 'docs/bindings/'. GateScopeTest.aNewTitleIsReadByTheCompilerAndPlayedByTheRobotOnly pins today's behaviour on purpose, so it must change in the same commit, together with the price in minutes.

**S11/3 · P65.04 · serious** · docs/book3/pockets.json (missing on book3/joined and book3/s11); tools/book3/pockets.py run(); LedgerCheckTask.kt:78

ledgerCheck refuses every single row of Book 3, because the index it needs is not in the repository and the tool refuses to write it.

Seen: ledgerCheck on the checkout prints 'is not in pockets.json' for all 69 Book 3 rows. git log finds no commit that ever held the file. pockets.py --check ends with 17 errors, and it writes the index only when there are none. The hand page says ledgerCheck reads all rows of Books 1 and 3 and then only misses Book 1's test results. With an index I generated by hand, the rows P63.26, P63.32 and P63.33 are still unknown, because their cards stand in phase-63-forms.md, which the tool never reads.

Mend: Settle the 17 errors with the crews and commit the index at the join, or let the tool write the good phases and report the rest. Read phase-63-forms.md too, or give those pockets regular numbers.

**Second reader: it stands.** Stands with corrections. docs/book3/pockets.json is on no branch: not on joined 1c83e8f50, not on s11. Therefore ledgerCheck reports all 139 rows of the Book 3 ledgers as 'is not in pockets.json' at eec2e1626 and checks nothing else about them. Not true any more: the tool no longer refuses to write; run() writes the clean phases and says that only the keeper writes the file. Two things for the keeper: 18 phases would still be left out (51, 52, 54, 56, 57, 59, 60, 62-64, 66-73; 157 errors in their orders). And pockets.py reads only phase-NN.md, so phase-63-forms.md is never read and the built rows P63.26, 32, 33 and P63.35 would stay unknown even with the file.

**S11/4 · P65.04 · serious** · build-logic/convention/src/main/kotlin/LedgerCheckTask.kt:109 (standing), LedgerCheckTaskTest.aDonePocketStandsOnEveryOpenMarkButNotOnBlockedWaitingOrMissing, docs/gate.md

The guard allows what decision 23 forbids: a done pocket may stand on a built one, and a done pocket needs no test file.

Seen: With a generated index and the report half switched off, ledgerCheck raised nothing against three real rows that stand on a built pocket: P54.02 on P54.01, P70.02 and P70.03 on P70.01. It was also silent about P51.04, P54.07, P56.10 and P56.16, which are done although their cards name no test file. The test expects 'built' as good ground, and docs/gate.md states it as a rule. Commit 44211aa30 came 21 minutes after decision 23.

Mend: For Book 3 rows accept only done as the ground of done, and refuse done when a card with a JVM or SIM check names no test. Turn the test and the paragraph in gate.md round. If pending-device should count as ground, ask the CTO for that exception.

**Second reader: it stands.** Stands for the main point. LedgerCheckTask.kt:106 (joined and s11, same line): standing = laterMarks without blocked and waiting, so `built` is accepted as the ground of `done`; LedgerCheckTaskTest.aDonePocketStandsOnEveryOpenMark... pins it. Decision 23 says a pocket whose foundation is `built` stays `built`. On joined 1c83e8f50 this already hides six done rows on built ground: P57.04 on P57.02, P57.08 on P57.06, P54.02 on P54.01, P70.02 and P70.03 on P70.01, P70.08 on P70.01 and P51.02. The other half is mostly mended: since 2a81954d2 done with a JVM check and no named test is refused; from reading, only a check that is SIM alone still passes. Mend: forbid `built` as ground for phases above 50, change test and docs/gate.md with it, and set those six rows back in the same commit or the gate turns red. The marks pending-device, pending-live and pending-story are for the coordinator to decide; the decision names only `built`.

**S11/5 · P65.01 · serious** · apps/files/src/main/kotlin/studio/apps/files/find/Findable.kt:23

checkGenericity is red on the untouched joined code, so every gate stops there.

Seen: g.sh checkGenericity on the clean checkout fails with one line: Findable.kt:23 holds a forbidden title word in a comment. The file came with S09's 76fdae2f2, and book3/joined 9cc4732f8 holds the same line. The hand page asks S05 to reword the same word elsewhere, but does not name this file.

Mend: Reword the comment in Findable.kt. Let fresh.sh or the join script run the four source guards on the merged tree before the push.

**Second reader: it does not stand.** It was true at S11's tip c3af4e279: checkGenericity failed at Findable.kt:23 with a listed word. Mended on joined by f20e1e329. At joined eec2e1626 I ran checkGenericity: green, 89 words. S11's present tip d0c42f1c0 has the same mended line. Only S09's own branch still has the old one; joined's version must win when S09 is merged next.

**S11/6 · P65.06 · small** · build-logic/convention/src/main/kotlin/GateScope.kt:64 (leftToTheWholeGate)

No test holds which steps a join may leave out.

Seen: I let leftToTheWholeGate also drop test, apiCheck, mountCheck and ledgerCheck, then always drop compileTitles and simTitles, then always drop checkBuildLogic. GateScopeTest stayed green (6 of 6) each time. A slip there would turn the join gate off without a word.

Mend: Add one test with the exact set for a plain change, a title change and a build-logic change.

**S11/7 · P65.04 · small** · build-logic/convention/src/test/kotlin/LedgerCheckTaskTest.kt

The half that reads test results, and three rules about rows, are not held by the named test.

Seen: LedgerCheckTaskTest stayed green (8 of 8) with each of these breaks alone: a failed test is ignored, a skipped test counts as run, a result from another module counts, an empty checks column is accepted, a wrong header is accepted, the same id twice in one file is accepted.

Mend: Add one test that writes three small JUnit files (passed, failed, skipped) in two modules, and one that writes a double row, a wrong header and an empty checks column.

**S11/8 · P65.04 · small** · tools/book3/pockets.py review(); docs/book3/phase-65.md, card P65.01

pockets.py --check does not fail on a card with a JVM check and no test file, as decision 34 orders, and S11's own card has that hole.

Seen: The cards P51.04, P54.07, P56.10, P56.16 and P65.01 have a JVM check and an empty test list in the index the tool builds, yet none of its 17 errors is about a missing test file. P65.01 speaks of StudioModulesTest but does not list build-logic/convention/src/test/kotlin/StudioModulesTest.kt under Files.

Mend: Add the rule to review() with a case in test_pockets.py, and list the test file in P65.01.

**S11/9 · P65.02 · small** · app/src/main/kotlin/studio/app/book3/PhaseWiring.kt:79-101 (AroundPhone, OutsidePhone, nested)

Nothing notices when the frame around the phone or the door before the library is left out.

Seen: I let nested() return the plain content, so no phase's Around or Outside runs any more. PluginWiringTest showed no new failure. All phases are still empty there, so no other test can see it either. The first crew that puts a recorder or a call over every app relies on it.

Mend: Give both functions the list of phases as a parameter, as install() has, and draw two sample phases in a Robolectric test: each once, the first outermost, the content once.

**S11/10 · P65.09 · small** · engine/src/main/kotlin/studio/engine/field/RaidRun.kt:47, 50, 52; RaidRunTest

What the player sees of a second runner, and who is hurt, is not held by a test.

Seen: RaidRunTest stayed green (8 of 8) when a runner with matters = false left no open step, when he left no held step, when only the first opener's door was found open, and when the last unit at the door was hurt instead of the first. The reference solver compares only the degree, and the told steps are compared only in houses with one runner.

Mend: Add one house with two runners, one of them unimportant, and two weak units at one door, and compare the whole told list.

**S11/11 · P65.10 · small** · engine/src/main/kotlin/studio/engine/field/FollowRun.kt; FollowRunTest told()

A step may carry the name of somebody the player has not noticed yet, and no test sees it.

Seen: I let every step carry the watcher's name, also seen and lost, and in a second break the looked step. FollowRunTest stayed green both times, because it compares only the minute and the step name, never who. A picture or voice that reads who would tell the name too early.

Mend: Compare whole steps in one of the told tests: who must be null for seen, lost and looked.

**S11/12 · P65.08 · small** · script/model/src/main/kotlin/studio/script/model/story/Order.kt:42

The promise that the last word counts when a post was given twice is not tested.

Seen: I let Order.get return the first move instead of the last. FieldTest stayed green (5 of 5). Phase 70 is meant to use this frozen type.

Mend: Add one line to the round-trip test with the same post twice.

**S11/13 · P65.01 · small** · build-logic/convention/src/main/kotlin/CheckPurityTask.kt:80 and engineRule

checkPurity lets clocks and real randomness into the pure modules when they are written with their full name.

Seen: In engine/field I planted java.time.Instant.now() and kotlin.random.Random.nextInt() without an import, and in :panel System.currentTimeMillis(). checkPurity named only the two planted imports in :desk and :panel. The contract forbids clocks and kotlin.random in all pure modules. The rule is older than Book 3, but the two new pure modules rely on it.

Mend: Match kotlin.random and java.time clocks also as qualified names in the masked code, and apply the clock rule to every pure module, with a named exception where one needs it.

**S11/14 · P65.03 · small** · config/genericity/allow.txt (lines 102-108 and around); build-logic/convention/src/main/kotlin/CheckGenericityTask.kt

Decision 11 is not in yet: Hinglish lines still pass checkGenericity in any module, not only in the word files.

Seen: A planted constant 'Mujhe aaj kal kuch nahi mila' in :apps:casefile passed checkGenericity in the same run in which a title's name in P65Words.kt was refused. The hand page lists decision 11 under NEXT.

Mend: Take the grammar words out of allow.txt again and let them through only for words/P*Words.kt, with one test for each side.
