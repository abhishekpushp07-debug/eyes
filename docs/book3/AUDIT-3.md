# Third audit, 29 December

Independent readers of the CTO, one or two for each crew (decision 49). Every point was seen by the reader himself. A second reader looks at each serious point once more:
where he corrects the mend, **his word counts and not the mend above it**. Where he is still missing, mend as written, and say so if you find that it is wrong.
A pocket under **Confirmed** may be marked `done` with "confirmed by AUDIT-3", if what it stands on is `done`.

## S05

**Confirmed:** P57.02, P57.05, P57.09, P57.10, P57.15, P57.19

**S05/1 · P57.23 · serious** · app/src/main/kotlin/studio/app/book3/PanelHost.kt:109-117 (knock), with platform/src/main/kotlin/studio/platform/AssetPackSource.kt:101 (admit) and ui/settings/.../panel/DoorScreen.kt:75

The key of the door is kept before the player's promise and yeses are written, in two separate steps. If the app is killed or the screen is torn down between them, the yeses are lost and nobody asks for them again. In the same process his own valid code is then refused.

Seen: Two probe tests in PanelFlowTest style with SealedMini. (1) packs.admit alone, then a new PanelHost: pass() finishes at once, steps.now is null, there is no page file. The story is open without a promise; the ring needs yes.counts, so it does not appear. (2) host.knock started and cancelled after 0 to 8 dispatches. Cancelled at 1 to 4 the title is unlocked and no page is written, and knocking again with the same correct code returns false with still no page. Cause: admit returns false as soon as folders.lock(id) is null, and DoorState turns that false into CodeSays.OtherBuild, 'this code is for another build'. DoorScreen starts knock in rememberCoroutineScope, and StudioActivity's configChanges lists neither fontScale nor locale, so by reading such a change ends the scope as well. knock is unchanged at e60a8b332.

Mend: Write the yeses before the door counts as open, or run admit and agree together in the scope 'afterwards' so that a vanished screen cannot part them. On the next start treat 'door open, no promise on the page' as a door still to be passed: ask for the promise without the code. Let a second knock on an open door with the right code write the yeses and return true. Keep both probes as tests.

**Second reader: it stands.** Shown at 335e474c9 with a probe in :app. admit alone, then a new PanelHost: pass() ends at once, step = null, lock = null, no page file; the same valid code then gives false and still no page. knock cancelled at dispatch 1, 2 or 3: the door is open, no yes is written, and knocking again returns false (dispatch 0 and 4 to 12 are sound). By reading, he can still say yes to being counted later on his own page, so it is not final, but nobody asks him. The window is short. Mend: run admit and agree together in 'afterwards', and at the start treat 'door open, no promise on the page' as a step that asks without the code. That is safe, because taking the promise back is leaving and shuts the door. Do not write the yeses before admit has said yes, or a wrong code leaves a page behind.

**S05/2 · P57.13 · serious** · panel/src/main/kotlin/studio/panel/PanelReport.kt:130 (Player.yes), with PanelFile.kt:37 (lineFor)

A player who takes back his yes to being counted is still counted, and his single road is still shown to the writer.

Seen: PanelFile.text() leaves out every record once counts is taken back, so the newer file he hands in has no day (lastDay = Int.MIN_VALUE) and no records, and the older file with the old yes wins. Probe on the untouched source: old file with promise, counts and road and two records, new file = PanelFile.read(old.copy(yes = PanelYes(1)).text()). PanelReport.of(old, new).roads still holds his road with 2 records. With five players of whom one has withdrawn, the line still says '5: {ANY=5, SAID_SO=5, SILENT=5}', where four remain and it should say nothing. PanelBook.heard uses the same rule. The existing test covers only a withdrawn file that still carries its records, which the phone never writes. S05's ledger at e60a8b332 names the same fault as open.

Mend: Give the yes line its own day, or let a file without a counts yes that arrived later win over every earlier file of the same mark. Test with a file that went through text() and read().

**Second reader: it stands.** Shown at 335e474c9 with a file that went through text() and read(). The withdrawn file is only the head line and yes{promise:1}; PanelReport still lists his road with 2 records, and five players of whom one withdrew still give 5: {ANY=5, SAID_SO=5, SILENT=5}. Correction to the mend: the second alternative ('a later file without a counts yes wins') is not enough. A player who erases his page and takes back only the road keeps counts and has no records, so the old file wins and his road is still shown (run: roads [2]). It needs the first alternative: the yes line carries its own day, and the newest yes decides for counts and road separately. The files themselves have no order of arrival.

**S05/3 · P57.06 · serious** · script/cli/src/main/kotlin/studio/script/cli/PackWords.kt:112 and 133-148 (LaterRows.left, goes, onlyLater); script/cli/src/main/kotlin/studio/script/cli/TitleCut.kt:172 (notes)

The names of the season's endings stay in a build released through episode 1, and the writer is not told.

Seen: Probe: the practice title with the real table type EndingTable ('endings', after = 2) and one ending with an invented name, released through s1/e01. Row with a flag only: the ending with its name stands in title.pack, 'rows of tables 0', and no note mentions it. Row that names a choice in episode 1: the same. Only a row that names a choice in episode 2 is cut. The work order says a table another crew adds next month is covered without a change here, and TitleCut says that what it cannot decide it counts in its notes. No compiler fills this table yet, so no build leaks today; P73.02 will write book/endings.toml, and its own example begins with a row of one flag. The breaks on this pocket were noticed: withoutLaterPins switched off turned nothingOfALaterEpisodeIsInAnyByte red, and old messages of later days kept turned anOldMessageOfALaterDayGoes red.

Mend: Cut the endings table by type: it goes when its 'after' lies behind the last released episode. Count every row of an unknown title table that names neither an episode nor a known thing in the notes, so that the writer is asked. Do both before P73.02 is joined.

**Second reader: it stands.** Shown at 335e474c9 with EndingTable(after = 2), released through s1/e01. A row with a flag only, and a row that names a choice of episode 1, both leave the ending's invented name in title.pack, with 'rows of tables 0' and no note about it. Only a row that names a choice of episode 2 is cut. No build leaks today, because nothing fills this table on that branch yet; it must be mended before P73.02 is joined. The mend is right: cut by 'after', and only count undecided rows in the notes. The existing test wants a row that names nothing known to stay in the pack, so it must be reported, not removed.

**S05/4 · P57.23 · small** · app/src/main/kotlin/studio/app/book3/PanelHost.kt:69 (pass returns when packs.sealed is false)

When a public build is installed over a test build, the player's page stays on the phone, and the public app can neither show nor remove it.

Seen: Probe: knock with a yes in a sealed build, then a new AssetPackSource without a key list on the same phone. sealed = false, page.jsonl is still there after pass(), and host.leave(MINI_ID) returns true while the file remains, because deskOf is null without a door. The computer has no Android key store, so no door key was written there; by reading, nothing removes noBackupFilesDir/doors in that case either.

Mend: In pass(), when the build trusts no studio, delete noBackupFilesDir/panel and noBackupFilesDir/doors once, away from the main thread. Test it with a sealed build followed by a plain one.

**S05/5 · P57.23 · small** · panel/src/main/kotlin/studio/panel/ScreenMark.kt (tile); script/model/.../words/P57Words.kt:58 (DOOR_MARK); script/cli/.../InvitationText.kt:32 and 64

The door and the invitation tell the player that his screen carries a faint mark, but nothing in the app draws one.

Seen: At 9ac2b0d79 and at e60a8b332 a search for ScreenMark in all Kotlin files finds no use outside the panel module and its tests. The door says 'Your screen carries a faint mark. A picture of it can be traced back to you.' I found no pocket in phase-57.md that puts the pattern on the screen, so 'studioc trace' would find no name in any picture of this app.

Mend: Name the pocket that lays the tile over the content of an invited title, in PanelGate for example, and test one frame with ScreenMark.find. Until then take the sentence out of the door and the invitation.

**S05/6 · P57.09 · small** · platform/src/main/kotlin/studio/platform/seal/TitleSeal.kt:39 and 48

No test reads the list of trusted keys from the app, which is the only thing that decides whether a build is sealed.

Seen: Two breaks at once: the path changed from seal/keys.txt to seal/keyz.txt, and '?: TrustedKeys.NOBODY' removed so that a damaged list means 'no seal'. SealedSourceTest 5, DoorKeysTest (apart from another break), AssetPackSourceRoboTest 6 and PanelScreensTest 3 noticed neither. All of them hand the keys to TitleSeal directly. With the first change every sealed build is seen as damaged; with the second an app whose list is damaged takes unsigned folders. The code itself is right today, and the build-logic tests at e60a8b332 check only that the file is packed.

Mend: One test with TitleSeal.of(app) and an assets archive laid over it, as SealedSourceTest.bundle already does: a good list opens the sealed title, a damaged list refuses a plain folder, no list reads it.

**S05/7 · P57.12 · small** · panel/src/main/kotlin/studio/panel/PanelWatch.kt:239 (repliedTo)

The rule that a pin dropping under an open question is no wrong answer is not guarded by any test.

Seen: '&& first !is Item.PinDrop' removed: PanelWatchTest 8 and PanelSessionTest 3 stay green. The other break, the twelve hours removed, turned aNightIsAStopAndALunchBreakIsNone red. I do not confirm the pocket: S05's own ledger at e60a8b332 also says that a wrong proof on a question that closes at once is written as solved. I did not test that one myself.

Mend: Add a case to PanelWatchTest in which the first new thing under a question that stays open is a pin, and expect no miss.

**S05/8 · P57.14 · small** · script/cli/src/main/kotlin/studio/script/cli/PanelPage.kt, roads(): <p class=soft>${it.told}</p>

In the road of one player the text of an answer option goes into the page as markup.

Seen: Seen by reading, not run: PageRoad.told contains the option text from PanelSentences.missed ('chose ...') and is put into the page without safe(), while beside() escapes the same text. The named test looks at remarks: '<' left out of safe() turned hostileTextIsShownAsText red. The other break, a reply that quotes a later line let through, turned aReplyThatQuotesALaterLineIsRefusedAndTheLineIsNotPrinted red. S05's ledger already lists this place as waiting for a mend; script/cli/src/main has no such change at e60a8b332, so I do not confirm the pocket yet.

Mend: Write it.told.safe() in roads() and add an option text with '<' and '&' to the hostile text test, with a player who said yes to his road.

**S05/9 · P57.16 · small** · docs/book3/phase-57.md, P57.16, second line of 'Done when'; docs/book3/ledger/s05.csv

The [SHOT] check of this pocket, that a player who looks for the mark on a white and on a black screen does not see it, has not been run, so the pocket is not done.

Seen: The JVM part holds. SURE lowered from 8.0 to 5.0: twoHundredForeignPicturesNameNobody red. The shift of the rows left out: thirtyTestersAreNamedAfterJpegScalingAndACut red. ScreenMarkTest draws no picture for a person to judge, and the ledger at e60a8b332 says that the picture check is still to be run. I did not run it either.

Mend: Draw the tile over a white and a black phone screen, let somebody look at both, and record the result in the ledger.

## S06

**Confirmed:** P58.01, P58.02, P58.04, P58.05, P58.06, P58.07, P58.10, P58.12, P58.18, P58.20

**S06/1 · P58.17 (uses P58.07 'locked') · serious** · ui/phone/src/main/kotlin/studio/ui/phone/examine/ExaminedHost.kt:65 and ExamGate.kt:59 (mayShow); engine/src/main/kotlin/studio/engine/phone/ExamDesk.kt:28; ui/phone/src/main/kotlin/studio/ui/phone/shell/SurfaceRequests.kt

A seized phone that is still locked can be read, and reading it costs nothing. The lock stands only inside the unlock instrument. Behind the question bar the phone lies open, and no page asks whether it is locked.

Seen: Probe in apps/photos, a copy of PhotosPluginTest whose waiting question is the tool 'unlock' with a LockTable of Door.Phone(spare). Before any code: examination.locked = true, left = 2, and the grid says 'A gate, A yard, A shed'. Pressing 'A gate' opens the picture; afterwards locked = true and left is still 2. In the code: ExamDesk.looked returns null for a locked phone (no minute, no custody line), mayShow never asks 'locked', and openChat uses it only to skip the charge. SurfaceRequests.automaticRequest gives null for a TOOL question and InstalledQuestion draws the whole phone under the bar, so the player stands on the stranger's home screen. I tested the photos page; for chats and files I read the code only.

Mend: While examination.locked is true the whole phone shows only the stranger's lock and the pad: tapedPhone in ExaminedHost draws that instead of phone(), or the shell opens the unlock surface by itself and Back does not leave it for the phone behind. Add one test in ExaminedHostTest: locked phone, nothing of its pages in the spoken text.

**Second reader: it stands.** Shown at 171b52c07 with a photos probe (question = tool unlock, Door.Phone(spare)). Before any code: locked = true, left = 2, the grid says A gate, A yard, A shed; pressing A gate opens it, afterwards locked = true and left is still 2. Correction to the mend: do not draw the lock instead of phone() for as long as 'locked' is true. In ExamSample locked is true from the hand-over on, before the question, and the director then stands in WAITING_FOCUS with lines still to come on that phone (revealed 2 to 4). Hiding the whole phone could stop the story there. It would also remove the question bar and the list of reasons that must appear after three misses. Better: the shell opens the unlock surface itself when the question waits, Back does not lead to the pages behind it, the reasons stay within reach, and the pages and lists of a locked phone are empty (index 4 is one part of that).

**S06/2 · P58.03 · serious** · engine/src/main/kotlin/studio/engine/query/GalleryPictures.kt (view) and GalleryView.kt

The gallery of a locked phone gives out all its pictures. It knows locked albums but not a locked phone.

Seen: Engine probe with ExamSample.open(episode(lock = lock())): session.examination(...).locked is true, and session.gallery(frame, title).pictures holds [photo-one] although no code was entered. The test break in this pocket was noticed: with the bin of a locked album unfiltered, whatWasThrownAwayFromALockedAlbumLiesInTheBinWhenTheLockIsOpen went red.

Mend: Return an empty view (no pictures, albums, counts or bin) while a lock with Door.Phone of this phone is shut, and add the case to GalleryViewTest.

**Second reader: it stands.** Shown at 171b52c07: with a Door.Phone lock and no code entered, examination.locked = true and session.gallery(...).pictures = [photo-one]. view() asks only for closed albums. ADR-3058 point 5 says that what a lock closes is closed for everybody who asks: page, list, count, search and robot. The mend is right.

**S06/3 · P58.09 · serious** · engine/src/main/kotlin/studio/engine/phone/PhoneContents.kt:73-74 (the only place that asks Door.Folder); engine/src/main/kotlin/studio/engine/files/RevealedFiles.kt; script/compiler/src/main/kotlin/studio/script/compiler/check/LockCheck.kt (seen)

Files behind a locked folder appear in the files list although the lock was never opened. Once a file's own line has been played, nothing asks the folder's lock.

Seen: Engine probe: a lock before folder 'zip', the file 'hidden' in it revealed by the line after the question, wrong code 1111 with an answer of the writer. Then opened(lock) = false, and session.revealedFiles(frame) = [list, sheet, hidden]. The list, its count and the file search all start from this directory. LockCheck.seen refuses only what is visible before the question, so such a story compiles.

Mend: Take files whose folder stands behind an unopened lock out of the published directory (RevealedFiles or fileProjection), the way GalleryPictures does with closed albums. Test: wrong answer and time over, and name, count and search of the file stay empty.

**Second reader: it stands.** Shown at 171b52c07, and it is worse than reported. With a lock before folder zip, revealedFiles = [list, sheet, hidden] with opened = false already at the question, before any code, when the file in the folder has no line of its own (Always). After giving up through a reason it is the same. By reading, the compiler counts such a file as standing behind the lock (Showings.gated), so it lets the story through. One correction to the evidence: a wrong code that ends the question (COMMIT) is refused by LockCheck. The legal ways are a reason without a code, time running out, or simply an Always file. The mend is right. Put the filter where the frame is known (fileProjection / revealedFiles), and test the Always file before any answer too.

**S06/4 · P58.09 · serious** · engine/src/main/kotlin/studio/engine/phone/ExamSession.kt:58; engine/src/main/kotlin/studio/engine/phone/ExamDesk.kt:20; surfaces/src/main/kotlin/studio/surfaces/tool/ToolFeedback.kt:46

In a title without a table of phones, wrong codes at a folder or album lock are never counted. The list of reasons therefore never comes, and a player who does not find the code stands there for good.

Seen: Engine probe: one-phone title (no PhonesTable, no PhoneTurns), folder lock with resolve = retry, codes 0000, 0001, 0002, 0003 sent the way UnlockPlugin.send does it. Result: lockView.misses = 0, tried = [], recordedToolMisses = 0, localToolOptions gives 0 options where 2 should stand. Phones.inHand(frame) is null there, so looked() returns the view unchanged, and ToolFeedback counts nothing for 'unlock'. offerOptions has no time limit by default. LockCheck lets such a lock through (album() allows hand == null).

Mend: Store the try also when no phone table exists (PhotoTable.ONLY_PHONE as the phone, no start), or count it in ToolFeedback when Phones.inHand is null. Test the three misses on a title with one phone, also after closing and opening the app.

**Second reader: it stands.** Shown at 171b52c07 through routeAnswer plus Look, the way the pad sends it. Codes 0000 to 0003 on a title without phone tables: refused each time, then lockView.misses = 0, recordedToolMisses = 0, localToolOptions = 0. The same story with the phone tables gives 4, 4 and 2. ToolFeedback has UNLOCK -> Unit, so nothing else counts. This also breaks ADR-3058 point 3 (after three misses the reasons stand there). Of the two mends, take the one that stores the try in the looks: a count only in ToolFeedback is gone after the app is closed. Without an exam such a try must cost no minutes.

**S06/5 · P58.11 · serious** · surfaces/src/main/kotlin/studio/surfaces/unlock/UnlockPlugin.kt:105

A break stays green: when the pad never reports a refused code, no test notices. That one line takes the minutes, writes the custody line and leads to the list of reasons.

Seen: I replaced session.intent(Intent.Look(frame.playback, Target.Text(code))) by a line without effect. UnlockPluginTest 3 of 3, PadTouchTest 3 of 3, PadAgreementTest 2 of 2 stayed green; only PadStateTest was red, from the other break. With the line missing every wrong code is free and the reasons never appear.

Mend: In UnlockPluginTest or PadTouchTest enter a wrong code on the real pad and assert lockView(frame).misses == 1 and the spent minutes. After three wrong codes assert that the reasons are offered.

**Second reader: it stands.** Shown at 171b52c07: I replaced the Look line in UnlockPlugin.kt:105 by a line without effect and ran all of studio.surfaces.unlock: 21 tests, 0 failed (UnlockPluginTest 3, PadTouchTest 3, PadStateTest 9, PadAgreementTest 2, GlassLightTest 3, PadShotsTest 1). No test in :app opens this surface. I put the line back afterwards. The mend is right. To check the spent minutes, the fixture needs an examined phone with an ExamTable; the pack in UnlockPluginTest has only album doors, and there Look counts nothing (index 6).

**S06/6 · P58.14 · serious** · apps/chat/src/main/kotlin/studio/apps/chat/media/ViewerInfo.kt:32

In the picture viewer of the chat the sheet cannot answer a question that asks for a detail. The pocket promises the same buttons there, for all photographs in messages.

Seen: Probe in apps/chat: an open question whose answer is DetailTarget(wide, device), picture open, 'Info' pressed. session.fileAnswers(state).detail = true, the line with 'Rear camera' is there once, and 0 lines can be pressed. viewerInfo calls pictureSheet without 'answers', and DetailTarget occurs nowhere in the main code of apps/chat. In the photos app the same sheet gets its answers through StoryLinks. The sheet itself is well tested: making silent lines pressable turned PictureSheetStateTest and PictureSheetShotsTest red.

Mend: Give viewerInfo the same SheetAnswers as the photos app: move the 'sheet' part of StoryLinks to :ui:phone and use it in both. Test one detail question answered from a message.

**Second reader: it stands.** Shown at 171b52c07: the same sheet with the line 'Rear camera' has 1 pressable line when it is drawn with answers, as the photos app does, and 0 when viewerInfo draws it. viewerInfo has no parameter for answers, and DetailTarget and LocalArgumentLinks are not used in the main code of apps/chat. The work order of P58.14 promises the buttons for the picture viewer of the chat too. By reading, it is a dead spot rather than a dead end where the title has the photos app, because the same picture can be answered there. The mend is right. It must cover both callers of viewerInfo, PhotoViewer.kt:122 and AlbumControls.kt:52, and offer the attach to an open argument as well.

**S06/7 · P58.21 · small** · apps/files/src/main/kotlin/studio/apps/files/archive/BookSearch.kt:66 and :110; apps/files/src/test/kotlin/studio/apps/files/BookSearchTest.kt

Two breaks stay green: an older answer may land over a newer one, and one word can be counted as two finds.

Seen: (1) 'if (asked == words) shown.value = answer' changed to always write: BookSearchTest 5 of 5 green. Its two questions to one book finish in the order they were asked, so the late answer never comes last. (2) The line 'while (at < words.size && glyphs[at] == end) at++' removed: BookSearchTest 5 of 5 and all of ArchivePageTest but the one below green. A third break (first find after instead of at the page, > for >=) is seen only by ArchivePageTest.typingStaysAtTheFindAndAScrollOfTheReaderMovesIt, not by the named test.

Mend: Let the first question end after the second (two dispatchers, the first released last) and expect the words of the second. Add a line like 'ok' + emoji + 'ok' and expect one find for 'ok'. Ask from the very line that holds a find.

**S06/8 · P58.09 · small** · engine/src/main/kotlin/studio/engine/phone/ExamSession.kt:27 (tried)

When the same lock comes again in a later episode, a wrong code that the player tried there before costs nothing and is not counted.

Seen: Engine probe with a save and two episodes, both with lock 'glass', code 1111 (a wrong answer of the writer). After episode 1 the save holds 1 look; after the same code in episode 2 there is still no look of episode 2, although the story took it as a wrong answer. 'known' reads the looks of the whole season, while lockView and the purse count only this episode.

Mend: Read only looks that belong to the running episode (belongsTo(frame.episode)), or better of this visit, as during(episode, hand) does. Test the second episode with a real save.

**S06/9 · P58.12 · small** · apps/photos/src/test/kotlin/studio/apps/photos/PhotosPluginTest.kt:168

The only test of the whole photos app is red on the head of the branch.

Seen: On unchanged 8ceb0f107: 'The phone is gone, and nothing opened expected:<[]> but was:<[A gate, A yard, A shed]>', also on 858ffe3ca. My copy of the test shows why: since S02's merge the phone that is given back waits for one more Intent.Unlock (director.locked = true, left = 0). After that unlock the grid is empty and the examination is null, so the app behaves and the test is out of date.

Mend: Send Intent.Unlock() once more after the last swipe, as ExamSample.goOn does, and keep both assertions.

## S08

**Confirmed:** P62.01, P62.02, P62.03, P62.11

**S08/1 · P62.12 · serious** · media/src/main/kotlin/studio/media/bench/BenchPlayer.kt:56 and 127-129 (play, speak); surfaces/src/main/kotlin/studio/surfaces/bench/Page.kt:102 (unheard)

Once the headphones have been pulled out, every later press on Play runs the strip in full silence, and the screen neither says so nor shows the words. This lasts until headphones are plugged in again. A hearing player must conclude that there is nothing behind the voice.

Seen: Probe with the real TitleSound and the real BenchPlayer on the fake transport: unplug() gives PAUSED at 120 ms. play() then gives PLAYING up to 520 ms with every sample 0. After foreground(false), foreground(true) and play() it is again PLAYING up to 920 ms with every sample 0. Only headphones() brings the sound back. TitleSound.lease returns null because FocusPolicy.speakerBlocked stays true, and play() ignores the null. WordReasons.unheard knows titleSilent, broken and phone.silent, but not this case. An ordinary voice note refuses to start in the same state, so its key at least stays honest. BenchPair.play ignores the null in the same way (read, not run).

Mend: Let the player tell when it runs without the speech slot (a state such as mute, set when lease returns null) and count it in WordReasons.unheard, for the bench and for the two rooms; or let a press on Play lift the speaker block. Add a test: unplug, play, then the words stand there.

**Second reader: it stands.** Shown at 00a210eb4 with the real TitleSound and the real BenchPlayer on the fake transport. Before: PLAYING, loud. After unplug(): PLAYING, 0 loud samples, gain 0. After foreground(false) and foreground(true): the same. Only headphones() brings the sound back. WordReasons.unheard does not know this case. Running on without sound is meant (it stands in the comment of BenchPlayer); the fault is that nothing says so and the words do not come. Correction to the mend: take the first way only (a mute state that counts in unheard, for the bench and for the two rooms). Letting Play lift the speaker block would change the rule of FocusPolicy that a pulled plug never sends sound to the speaker, for the whole title, and that file is not S08's.

**S08/2 · P62.20 · serious** · surfaces/src/main/kotlin/studio/surfaces/bench/TwoRooms.kt:186 (seam) with BenchScreen.kt:75 (a new BenchDesk stands at 0)

The question about two rooms opens with an empty left half. Both recordings stand at place 0, and the left picture shows only what lies before its place. So the two hums do not touch at the line, which is the whole idea of the page, until the player happens to drag the left half.

Seen: I recorded roomsPage with two fresh desks (place 0) at 360 x 640: left of the seam is only bare background, on the right the picture begins. The same page at 8000 ms is filled on both sides. Every frame and test of the crew starts at 8000 ms, so nobody saw it. With both places at the end of the recording (seen on 65c897d6e) the right half is empty instead, and the words below disappear too: page(lengthMs, ...) is empty, while PairTape still plays the last two seconds there.

Mend: Open each room at a place with picture on both sides of the seam, for example a quiet second in the middle, and keep the place away from both ends. Record one picture of the page as it first opens.

**Second reader: it stands.** Shown at 00a210eb4: I drew roomsPage with fresh desks at 360 x 640. Left of the seam is only bare background, on the right the picture begins, and below both halves stands 'A low even hum'. If he has used that recording on the bench before, its place is remembered and the half is filled. Correction to the mend: RoomsDesk uses the reels of the bench desks themselves, and those keep the place of the recording. Moving them to the middle would make the bench of that note open in the middle as well. Give the two rooms places of their own, start those at a quiet second inside, and keep them away from both ends.

**S08/3 · P62.16 · small** · surfaces/src/main/kotlin/studio/surfaces/bench/WrittenSound.kt:78 and 93

Two breaks in the written sound stay green: the screen reader is no longer told at once when the words change, and the bar 'something behind the voice' is never drawn.

Seen: With 'if (aloud) liveRegion = Polite' removed and somethingBehind(false), all 64 bench tests give the same result as the clean tree: only BenchShotsTest fails, as it does without any break. If pictures were recorded, the missing bar would show in the five words-smudge and both words-two-sides pictures; the lost announcement would show in none.

Mend: Test on the composed screen that the written sound is a live region at rest and on a mute phone, and that the bar stands there when page.something is true. Record the pictures.

**S08/4 · P62.16 · small** · surfaces/src/main/kotlin/studio/surfaces/bench/Page.kt:35-38 with engine/src/main/kotlin/studio/engine/bench/Hearing.kt:62-65 (EDGE_MS = 120)

The short pause that docs/sound-bench.md recommends to authors gives a listener the hidden sound, but gives a reader practically nothing. In a pause of 250 ms the words stand for 10 ms, less than one frame.

Seen: Probe: voice 0-4000 and 4250-9000 ms, a sound behind it from 3000 to 6000, all faders up, strip running: page() shows its words only from 4120 to 4129 ms. A pause of 300 ms gives 60 ms, one of 500 ms gives 260 ms. At rest the reader would have to hit the same 10 ms. The card of P62.03 says of the pause 'both roads get that gift', and Page.kt says that words stay until they can be read.

Mend: While the strip runs, keep the words of a mark that was clear in a pause until they can be read, also when the voice has come back. Or tell authors how long a pause must be for readers.

**S08/5 · P62.16 · small** · surfaces/src/main/kotlin/studio/surfaces/bench/Page.kt:35-38

The words can tell a sound that no ear has heard. When a covered sound is already over and the player only then pulls the voice down, its words appear.

Seen: Probe: voice 0-12000 ms, a horn behind it from 5000 to 5400. With the voice up the page never shows the horn while running. With the voice at 0 set only after 5400 ms, page(at, runs = true, Mix(voice = 0)) shows the horn's words from 5400 to 7180 ms. The rule asks whether the mark was clear at its end with today's faders, not with those that stood when it sounded.

Mend: Remember what was clear while the strip ran over it and keep only those words, instead of asking the past with the present mix.

**S08/6 · P62.16 · small** · surfaces/src/main/kotlin/studio/surfaces/bench/WrittenSound.kt:74 and 235 (LINES = 4)

With large letters the line at the bottom, which is the sound behind and so usually the answer, is cut off, and nothing shows that the box can be scrolled.

Seen: At 360 dp and font 1.5, with 'A deep voice', 'A hum with a thin tone that rubs against it' and 'One heavy stroke of metal that rings out slowly' (texts of the crew's own fixture), the box ends in the middle of 'One heavy stroke of metal that' and the rest is hidden. In the crew's own frame words-two-sides at font 1.5 the last word of 'Something behind the voice' is cut in half. At font 1.0 everything fits.

Mend: Give the box more lines when letters are large, or begin with the bottom layer in view, and look at the 1.5 picture before it becomes the reference.

**S08/7 · P62.15 · small** · surfaces/src/main/kotlin/studio/surfaces/bench/Faders.kt:143 and 147

The card demands 'the screen reader moves in steps of ten and says layer and level', but no test notices when it cannot move a fader at all or hears no level.

Seen: With set(hands()) instead of set(hands().stepped(kind, to)), and with stateDescription removed, all 64 bench tests give the same result as the clean tree. FadersTest only tests the function stepped, not the fader on the screen.

Mend: Compose the faders in a test, call setProgress on each and read the state description before and after.

**S08/8 · P62.14 · small** · surfaces/src/main/kotlin/studio/surfaces/bench/TapeBrush.kt:137; Strip.kt:230

Two breaks in the strip stay green: a recording longer than 40 seconds is drawn with its first 40 seconds again and again, and the screen reader hears 'Second 0' at every place.

Seen: With srcOffset always 0 all bench tests stay green, and all 67 recorded bench pictures are identical pixel for pixel, because the test recording lasts 36 seconds and has only one row. So recording the pictures will not close this hole. The code itself is right today: my picture of a recording of 100 seconds had its marks at 45 s and 85 s under the line. With tenths fixed at 0 no test turns red either.

Mend: Add one frame or pixel test with a recording of more than 40 seconds standing in its second row, and one test that reads the spoken place after a move.

**S08/9 · P62.19 · small** · surfaces/src/main/kotlin/studio/surfaces/bench/HourRail.kt:150 and 175

No test notices when the beginning and the end of the recording are swapped, neither in what the reader is told nor in what is written on the strip.

Seen: With 'from' and 'to' swapped in the spoken span, and with the end time drawn at the start, all 64 bench tests give the same result as the clean tree. The beginning is exactly what the player is asked for. The drawing would show in the hours-laid pictures once they are recorded, the spoken span would not.

Mend: Check the spoken span of a laid hour as a whole sentence in HourRailTest, and record the pictures.

**S08/10 · P62.20 · small** · surfaces/src/main/kotlin/studio/surfaces/bench/TwoRooms.kt:186

No test notices when the two pictures are drawn away from the seam instead of up to it.

Seen: With the seam of the left and the right half swapped, all 64 bench tests give the same result as the clean tree. Only recorded pictures of the rooms would show it, and none are recorded.

Mend: Record the pictures, or test for a pixel of each hum directly at the seam.

**S08/11 · P62.13 · small** · media/src/main/kotlin/studio/media/bench/BenchThreads.kt:123-126; LayerDecoder.kt:84

The real threads and the decoder check have no test at all. Decoded recordings that are never closed, a closed bench that never wakes its sleeping thread, and a decoder that names a channel mask and is accepted anyway all stay green.

Seen: All three breaks together: 52 of 52 tests in studio.media.bench passed. The code itself behaves today: my probe with the real BenchThreads and a file that does not open left no thread and no cache file, both after a failure and after closing in the middle. The mask matters because ADR-3062 says that a swapped layer would tell the player something false.

Mend: BenchThreads runs on Robolectric with a source that does not open: test there that closing ends its threads and gives the file back. Make the check of the decoder's format a plain function and test it with a mask, with a wrong rate and with a wrong number of channels.

**S08/12 · P62.04 · small** · tools/assets/soundscape.py:200

The tool prints where each sound lies in the finished recording. No test notices when it forgets the pieces that were cut out. An author who copies these times into the marks would write the words of every later sound at the wrong second.

Seen: With the subtraction of the cuts removed from 'ends', test_soundscape.py passes 5 of 5. The click at a splice also stays green, but the crew's ledger already names that one.

Mend: In the test of a score with a cut, compare the printed start of a sound after the cut with where it begins in the made file.

**S08/13 · P62.05 · small** · tools/assets/soundprint.py:62 and 263-265

The gap that shows the cut to the eye in the picture of the hum can be missing or lie in the wrong place without any test turning red. It is the sign that a player who hears nothing looks for.

Seen: With the line that blanks the picture at the break replaced by nothing, no test turned red for it, and the same when the gap was moved about 200 ms later. A tolerance for --cut of 100 ms instead of 40 ms (NEAR) also stays green; 250 ms is noticed.

Mend: Export a room with a cut and check that the pitch rows are empty in the columns of the break and nowhere else; ask for --cut 60 ms beside the break and expect a refusal.

## S12

**Confirmed:** P67.02, P67.06, P67.21

**S12/1 · P67.03 · serious** · engine/src/main/kotlin/studio/engine/query/Timelines.kt:105 (stated facts) against :124-128 (sentBy); script/compiler/src/main/kotlin/studio/script/compiler/book/TimelineReader.kt:149-150 (lane)

A message from an unknown number that the book gives a place to lands on the thread of the real person, with his name. Only messages the book does not mention are guarded by senderName and NAMELESS.

Seen: Compiler probe: a thread '+44 001' whose contact kit has kind UNKNOWN_NUMBER, and in the book [[fact]] source = 'message(unknown, 21:30, "Do not open")' with place = "West Library" and no who. It is accepted with 0 problems and the table holds Lane(id=kit, contact=kit) with the fact on lane kit. Engine probe at aa9c3651e: such a fact on a message of the hidden thread, kept by the player, gives the board [Lane(id=guard, contact=guard, name=Guard)] with 'guard 20:50 Stop'. The same message without a fact in the book correctly gives [Lane(id=? guard, contact=null, name=••••)]. So one place written by the author tells the player whose number it is before the story does, and joins his messages with that person's other facts for silences and contradictions.

Mend: In board(), pass every stated fact whose source is a message through the same rule as sentBy: when senderName(thread, sender) is null, lay it on the nameless lane of that thread, keeping its place and clock. Add a test to TimelinesTest with a stated message of HIDDEN. In the compiler, refuse or warn when who names the owner of an UNKNOWN_NUMBER thread.

**Second reader: it stands.** Shown at aa9c3651e. Compiler: a thread of an unknown number, a fact with a place and no who: 0 problems, and the fact lies on lane kit. Engine: the message of the hidden thread without a fact gives the lane '? hidden' with the name masked; with a stated fact it gives lane guard with the name Guard. Correction to the mend: do not re-lay every stated message of a hidden sender. A tip from an unknown number about somebody else must stay on that person's lane. Re-lay only when the lane of the fact is the sender's own (lane.contact == the sender), on the nameless lane of that thread, with place and clock kept. In the compiler, ask for an explicit who when the sender is an unknown number and who is missing. An answer that names that lane would then no longer match, so it needs lane = null (any lane).

**S12/2 · P67.05 · serious** · script/compiler/src/main/kotlin/studio/script/compiler/book/TimelineBook.kt:57, :71 and :124 (told, since)

A clock whose learned sentence stands on only one road of an episode is written into the next episode as known to everybody.

Seen: Probe: in episode 1 the line of nell at 21:20, 'The gate clock runs seven minutes fast.', stands only inside a branch (% IF ASKED). The book has learned = 'message(nell, 21:20, "The gate clock")' and a clue with clock = "gate". The book gives 0 problems. The table of episode 1 has told=Message(nell, ...), the table of episode 2 has [Clock(id=gate, name=Gate register, offset=-7, told=null)]. Timelines.board lists every clock with told == null, so a player who took the other road and never read the sentence is offered 'Gate register, 7 minutes fast' in episode 2.

Mend: Carry a clock into a later episode only when every player must have read the sentence: refuse a learned source inside a branch, a choice outcome or an optional file while a later episode uses the clock, or require a clue (pin) that travels and keep told on it. Add the branch case to TimelineBookTest.

**Second reader: it stands.** Shown at aa9c3651e: the sentence about the clock stands only inside % IF ASKED in episode 1. Season problems [], book problems []. The table of episode 1 has the clock with told = the message; the table of episode 2 has the same clock with told = null. Timelines.board lists every clock with told == null, so a player who took the other road is given it. Of the mends, refusing is the simple one: a learned source that not every player has read, while a later episode uses the clock, or a clue that travels as the source. Do not simply leave the clock out of the later table without a word: the wrong printed time would then stand there as the true one.

**S12/3 · P67.05 · serious** · script/compiler/src/main/kotlin/studio/script/compiler/book/BookNames.kt:73, :124, :126 (PlaceId(Slug.of(written)))

Two Hindi place names with the same number are one place, against decision 59.

Seen: Probe C7: the script and the road know West Library and 'गोदाम 3' only. A fact with place = "थाना 3" is accepted without a problem, both facts get PlaceId("3"), and the pack names it {3=गोदाम 3}: the player is told the wrong place and the contradiction between the two places can never be found. Probe C6: a road from 'गोदाम 3' to 'थाना 3' is refused with '"गोदाम 3" and "थाना 3" are one place already'. Names without digits get different ids (xbb21f580, x9c4f5ac8).

Mend: Make the id so that no letter is lost: when Slug drops any letter of the name, append the hash that it already uses for names without Latin letters. If Slug.of belongs to another crew, compare the written names as well and report a name whose id is taken by another one. Test with 'गोदाम 3' and 'थाना 3'.

**Second reader: it stands.** Shown at aa9c3651e: Slug.of gives '3' for both 'गोदाम 3' and 'थाना 3', and xbb21f580 / x9c4f5ac8 without the number. A fact at the second place is taken without a problem and gets the place that the pack names after the first; a road between them is refused as 'one place already'. Correction to the mend: Slug.of also makes contact, thread and place ids in SpeakerResolver, ThreadResolver, ContextResolver, PhoneCast and Narration, and those ids are part of saves. A change in Slug itself is allowed only with proof that no id of the existing titles changes. The safe step now is the second one: compare the written names and report a name whose id is already taken by another, in BookNames and in Narration (the scenes make the same ids).

**S12/4 · P67.05 · small** · script/compiler/src/main/kotlin/studio/script/compiler/book/BookSources.kt:113 and :129-137 (twin)

The guard against two messages that read the same looks only at plain messages of the script, not at the replies and exchanges of a choice, so another message can stand as the witness.

Seen: Compiler probe: the script has nell at 21:20 'Good night.' and later in the same thread a reply whose exchange lets nell write 'Good night.' again. A fact on message(nell, 21:20, "Good night") with a place is accepted with 0 problems. Engine probe E3: the neighbour writes the same words again at 22:07 and the player keeps only that second message. The board shows 'guard 21:10 I saw him at ten past nine' instead of 'neighbour 22:07 ...'. The time and person of a message he did not keep stand on his line, and the kept one is missing.

Mend: Let twin() also walk the options of the choices in that thread, both what the player says and the lines of the exchange, and give the same error. Add one case to BookWordsTest.

**S12/5 · P67.03 · small** · engine/src/main/kotlin/studio/engine/query/Timelines.kt:128 (Lane(LaneId(NAMELESS + sent.thread.value), name = message.from))

Two unknown numbers in one group share a single thread, named after the group.

Seen: Engine probe E4: a group 'Room' with two contacts of kind UNKNOWN_NUMBER, each writes one message (20:52 'one', 20:55 'two'), both kept. The board has one lane [Lane(id=? room, contact=null, name=GROUP · Room)] with both entries, expected two. The line then measures a silence between two different people and can call them one person in two places.

Mend: Make the nameless lane from the thread and a number of the sender inside it (first, second unknown), so that the id tells nothing but keeps them apart, and name it with what the bubble shows for that sender.

**S12/6 · P67.03 · small** · engine/src/main/kotlin/studio/engine/query/TimelineSources.kt:123 (row)

A kept row of a call record stands on the line in the raw word of the file, not in the words of the paper or in the player's language.

Seen: Engine probe E6 with a log as CallRecordBook writes it (form calls, text "missed", cells 40114, –, –): the entry reads 'missed · 40114 · – · –'. The paper itself shows 'Missed' or 'छूटी' through P67Words.CALL_MISSED (CallRecord.kt:260). A Hindi player sees an English file word and two dashes, and a screen reader reads them out.

Mend: Translate the first cell of a log with form = calls through the same three words and leave out cells that are only a dash, in one function that both the paper and KeptThings use.

**S12/7 · P67.03 · small** · engine/src/test/kotlin/studio/engine/night/TimelinesTest.kt

The check 'the board of a rebuilt session equals the live one' of the card has no test.

Seen: No test in engine/src/test/kotlin/studio/engine/night or P67NightTest closes a session and opens it again to compare boards. My probe E5 did it (kept a line of a paper, a clue, a row and two messages, read the clock, closed, opened again from the save) and lanes, entries, clocks and gaps were the same, so the behaviour is right and only the guard is missing.

Mend: Add that one test: play, keep, close, open from the same save, compare lanes, entries, clocks and gaps.

**S12/8 · P67.05 · small** · script/compiler/src/main/kotlin/studio/script/compiler/book/TimelineReader.kt:161-175 (begin)

A time after midnight on a line of a paper silently falls on the morning before the evening.

Seen: Probe C5: a paper dated 28 Feb 2028, source = "line(note, 1)", at = "0:15" gives 28 Feb 2028 00:15 with 0 problems, almost a whole day before the evening it tells of. In the same probe a row of a register of the same day printed 0:05 below the late rows becomes 29 Feb 00:05, and until past midnight is read as the next morning.

Mend: When a time without a date lies ten hours or more before the evening of its paper, ask for the day: 'Write the day too: at = "29 Feb 2028 · 0:15"', or read it as the next morning like the rows do.

**S12/9 · P67.15 · small** · apps/files/src/main/kotlin/studio/apps/files/calls/CallLine.kt:100-102 and :147; CallPage.kt (marks[source.file])

The acts of a finger and of a screen reader on the paper have no test: five breaks at once left CallRecordTest and CallShotsTest green.

Seen: In one run I removed customActions, removed the onClick action, turned the 'Kept' state round, let every touched cell fold the first column and dropped the remembered folding of the page. CallRecordTest stayed 15 of 15 and CallShotsTest 3 of 3 green. The card asks 'a screen reader has the same acts', but aScreenReaderHasTheSameActs only asks the list from record.acts(), never the drawn row. My probe with real touches and the semantics tree shows that the unbroken code is right: acts Keep, Only Out, Only 4 0 1 1 4 ..., state Kept, a touch on the number leaves rows 7, 18, 41, 59.

Mend: Add one test in the way of TouchedBoard: mount callRows, read the custom actions and the state of a row, touch a number cell and the pin, then run one custom action. One more test that leaves the page and comes back.

**S12/10 · P67.15 · small** · apps/files/src/main/kotlin/studio/apps/files/calls/CallPage.kt:55-57 (TitleSession.keep), room = selectors.canSavePin()

'Keep these 4' keeps fewer rows without a word when the notebook has fewer free places than rows.

Seen: Probe on a real session: 57 of the 60 places are taken, three are free. The paper offers 'Keep these 4' for rows 7, 18, 41, 59. After the touch 7, 18 and 41 are kept, 59 is not, and the result false of setRowPin is dropped. The player believes that he holds all four.

Mend: Give the paper the number of free places instead of a yes or no and offer the act only when all rows that are left fit, or say after the act how many were kept.

**S12/11 · P67.21 · small** · ui/phone/src/main/kotlin/studio/ui/phone/shell/QuestionFrame.kt:118

The sign of the timeline in the question bar has no test.

Seen: With the line "timeline" -> Icons.Thread removed, QuestionBarTest, QuestionBarSemanticsTest, QuestionBarShotsTest and all tests of the pocket stayed green. Icons.Thread is named nowhere in the tests of the repository.

Mend: One line in a test of the question bar that a question with the tool 'timeline' shows Icons.Thread, or one picture of that bar.

**S12/12 · P67.22 · small** · titles/_fixtures/p67 (no book folder); sim/src/test/kotlin/studio/sim/P67NightTest.kt

The practice night is still not a practice title of the new book: its facts stand in the test. The crew's ledger knows this; it is the reason why I do not confirm it.

Seen: At aa9c3651e titles/_fixtures/p67 has README.md, cast.toml, files.toml, seasons and title.toml and no book/timeline.toml. Of its own merit the test is good: a register row moved by one or two minutes, a silent answer without its cost, a register opened too late and a wrong option made right turned 5 and then 4 of the 6 tests red; clean run 6 of 6.

Mend: Move the lanes, clocks, roads and facts of P67NightTest to titles/_fixtures/p67/book/timeline.toml when the mended P67.05 and the door of S01 are there, and let the test read the pack.

## S15

**Confirmed:** P72.08, P72.23

**S15/1 · P72.12 · serious** · engine/src/main/kotlin/studio/engine/session/History.kt:186 (EpisodeResult.tells), used by SeasonState.replay for the chat history and the chapters, and by ending/Cut.kt:84

An update that only renames or removes one flag makes a whole finished evening disappear from the chat and from the case file, and later exhibits get other numbers. This is against decision 52 (an update may never empty a finished chat).

Seen: Played p72 to the end taking the first reply, then read the same season with a pack of episode 1 in which the flag QUIET was removed, and once more with it renamed to SILENT; options and texts unchanged. Rows in the chat with olm per episode: before {1=8, 2=4, 3=7, 4=5}, after {2=4, 3=7, 4=5}. The case file went from 4 to 3 days, from 11 to 7 exhibits and from 2 to 1 proved. With tells() reduced to 'attempts == old.attempts', as it was before this branch, all 8 rows, 4 days and 11 exhibits stay, so flags.containsAll(old.flags) is the cause. The two tests of the rule (HistoryTest.anEveningThatTheScriptTellsOtherwiseIsNotShown, ChaptersTest.aPackThatTellsAnotherStoryNowIsLeftOut) only cover swapped options.

Mend: Compare only those old flags that some option or op of the new pack can still set: a flag the script no longer knows proves nothing. Swapped options are then still caught. Add a red test first: p72 with one flag renamed keeps every row, day and exhibit number.

**Second reader: it stands.** Shown at e85f3d5e3 with p72: QUIET removed or renamed in the pack of episode 1 gives chapters 4 to 3, days 4 to 3, exhibits 11 to 7, proved 2 to 1, and the chat with olm loses its 8 rows of episode 1. Decision 52 forbids emptying a finished chat and came after this rule (7aa0f5e2b, S02's file, already joined). One part of the claim is wrong: later exhibits do not get other numbers. The seven that are left are still 5 to 11; 1 to 4 are gone. The two tests also cover more than swapped options: in ChaptersTest the pack 'less' (all flags removed) and in HistoryTest the unknown flag ELSEWHERE expect that the evening is left out. Both go red with the mend and must be changed on purpose. The mend still catches swapped options, but a flag that has only moved to another option would go on emptying the evening; name that case in the decision. Cut.kt:84 uses the same rule.

**S15/2 · P72.13 · small** · engine/src/main/kotlin/studio/engine/casefile/Given.kt:65 (Chapter.given)

An answer that the clock gave stands in the case file as the player's own decision. The mark beside it is read out as 'You said' / 'Tumne kaha'. A player who cannot hurry gets a record of things he never chose.

Seen: Fixture p70, episode 1, the question with a deadline of 8 s and an onTimeout option: I let it run out (Input.Timeout(interaction=1), no other input). The case file shows the moment DECIDED 'Let her answer'. given() reads only pending.attempt(index).settled, which looks the same after a tap and after a timeout.

Mend: Let the chapter know how the question was closed (the journal has Input.Timeout) and leave a timed-out answer out of DECIDED, or give it a mark and word of its own that do not say 'you said'. Test: the same evening once tapped and once timed out.

**S15/3 · P72.16 · small** · apps/casefile/src/main/kotlin/studio/apps/casefile/CaseFileState.kt:95 (today = file.days.lastOrNull()?.date), shown in Tonight.kt:139

On a new evening the page calls yesterday 'Today' until the new day has its first message, paper or answer.

Seen: p72 cut at every reveal: in episode 2 with revealed 0, 1 and 2 the phone's date is 4 Mar 2031, but the newest day in the case file is 3 Mar 2031. The same happens in episode 3 (5 against 4 Mar) and episode 4 (6 against 5 Mar). The state marks the last day in the file as today, so the top sheet reads 'Today · Day 1 · 3 Mar 2031'.

Mend: Take today from the frame's story date and not from the last day in the file; when that day is not in the file yet, no sheet says 'Today'. Test with a file whose last day is before the phone's date.

**S15/4 · P72.16 · small** · apps/casefile/src/main/kotlin/studio/apps/casefile/{CaseFileState,CaseFilePlugin}.kt; tests CaseFileStateTest, TonightPlaceTest, TonightShotsTest

Four breaks stay green, two of them against the pocket's own promise that a new reveal moves nothing he reads. (Three other breaks are caught: the line of a folded day, four owed lines, one place for all faces.)

Seen: All tests of :apps:casefile stayed green with: (1) unfolded[it.date] = true instead of putIfAbsent, so a day he has folded springs open at the next reveal; (2) today taken from the filtered days, so with a face chosen an old day is called 'Today'; (3) CaseFilePlugin.kt:49 distinctUntilChangedBy { it.episode }, so the open page never shows anything new; (4) state.read(null, ...) in the plugin, so the place of one face is stored for all days.

Mend: In CaseFileStateTest: fold today, show a longer file, it stays folded; choose a face whose last day is older, no sheet is today. One test that composes CaseFilePlugin: a reveal adds a row, and the place comes back for each face.

**S15/5 · P72.07 · small** · surfaces/src/main/kotlin/studio/surfaces/grounds/CasePlugin.kt:87 (Cases.board(frame) without exhibits)

The papers on the real table never carry their exhibit number, although the approved pictures show 'Exhibit 1', 'Exhibit 2' and so on.

Seen: Cases.board gives numbers only when the exhibits are passed, and the plugin, its only caller in the main code, passes none. In the CasePluginTest set-up I laid a paper and printed all labels of the screen: 'Judge Sahab, Five names, one room', 'Take away: Five names, one room', 'Lay a paper here', 'Go and find it in the phone', and nowhere 'Exhibit'. The pictures come from CaseSample, where the numbers are typed in by hand.

Mend: Pass the exhibits of the case file into Cases.board from the plugin, or take the numbers out of the sample and the pictures. Test in CasePluginTest: the laid paper says its number.

**S15/6 · P72.07 · small** · surfaces/src/test/kotlin/studio/surfaces/grounds/{CasePluginTest,CaseTableStateTest}.kt

Two breaks stay green: the table is lost when the process dies, and the listener answers without thinking. (Caught: an errand that lands twice, two quick taps that say it twice.)

Seen: Reading the saved table under another key in CasePlugin.Table (the saved table is never found) left all tests of studio.surfaces.grounds green. The code itself is right: with a SaveableStateRegistry saved and handed to a new plugin, both papers I had laid were back. Removing delay(THINK_MS) also left twoQuickTapsSayItOnceAndOnlyAfterHeThought green; it only looks one frame after the tap. The crew's ledger already names the first gap.

Mend: One test in the way of ComparisonRestoreTest: lay two papers, performSave, new registry and new plugin, both papers are there. In the test of the two taps also look shortly before the 600 ms are over: nothing has been said or closed yet.

**S15/7 · P72.09 · small** · script/compiler/src/main/kotlin/studio/script/compiler/check/SealLeaks.kt:81 and :95; tests SealBindingTest, BadSeals

Two breaks stay green: widgets as a leak, and the player's own line in a sealed reply.

Seen: SealBindingTest stayed green when phone.widgets was dropped from the conditions in line 95 (a widget that tells the sealed answer would pass), and when reply() no longer left out the player's own Say in line 81 (every correct sealed REPLY would be refused, because the options differ in his own words). The crew already knows the widget gap; no test seals a valid REPLY.

Mend: Two tests: a widget whose condition reads a flag of the sealed answer is refused with its line; a sealed REPLY whose options differ only in the player's own words is accepted.

**S15/8 · P72.13 · small** · engine/src/main/kotlin/studio/engine/casefile/Envelopes.kt:31 and CaseFiles.kt:117; tests CaseFilesTest, CaseProofsTest

Two breaks stay green: a closed envelope that already tells its exhibits, and an answer in a group that counts as having met its first member. (Caught: late evenings, untold proofs, masked name, wrong order, wrong weights, a question with one way.)

Seen: All tests of studio.engine.casefile stayed green with a closed Envelope that carries exhibits = numbers(given), although a closed one may say its day and nothing else. They also stayed green with spoken.firstOrNull() instead of singleOrNull() in company(), which puts a person he never talked to alone among the people of that day.

Mend: Two asserts: a closed envelope in p72 has empty exhibits and no words at every reveal before it opens; a reply in the group on a day when only the player wrote adds nobody to that day's people.

**S15/9 · P72.13 · small** · engine/src/main/kotlin/studio/engine/query/CaseBoard.kt:179 (String.withoutKeyword), used by casefile/Given.kt:115 and by the board

A question of a tool that has ' · ' in its own text loses its beginning in the case file and at the table. Hindi words and times always count as a tool's keyword, because they have no capital letters.

Seen: Input and result of the function: 'रात · किसने देखा?' becomes 'किसने देखा?'; '18.45 · Who was still here?' becomes 'Who was still here?'. With 'CASE · ' in front the result is right.

Mend: Cut only a prefix that is one of the known tool keywords, or let the compiler store the prompt without its keyword.

**S15/10 · P73.06 · small** · titles/_fixtures/p73/seasons/s1/e4.story:25-28

On one road the last scene says something untrue about what the player did: he chose the last bus, and the ending says he did not come.

Seen: All 8 roads played, each with exactly one last scene. With KEPT=no, WROTE=no, BUS=yes ('Take the last bus' chosen in episode 3, and so written in the case file) the last scene is Fenn: 'I waited two minutes. I thought you might still'. It is the same scene as for the player who took the car, because the block asks only -KEPT-WROTE. Besides that, FourEndsTest, the test this pocket names, does not exist yet, so the pocket cannot be done (decision 23).

Mend: Split the block by BUS, or give the bus road a last scene that is true for it, and let FourEndsTest say for each of the 8 roads which end it reaches.

**S15/11 · P72.06 · small** · titles/_fixtures/p72/seasons/s1/e4.story:35, together with e2.story ('Olm removed Tarn')

On one road somebody who was removed from the group writes in that group two days later, and nothing reports it.

Seen: Played with second replies and 'Who could open' = 1: the group 'floor' in episode 2 ends with group.removed (actor Olm, target Tarn), and in episode 4 Tarn writes there 'So you were asked to look around. You could have said so.' No row brings him back in between. Besides that, sim/CaseMoves.kt and CaseMovesTest, the test this pocket names, do not exist yet, so the pocket cannot be done (decision 23).

Mend: Let Tarn write this in his own chat, or let somebody add him again on that road. Write CaseMoves and CaseMovesTest.

**S15/12 · P72.21 · small** · surfaces/src/main/kotlin/studio/surfaces/grounds/Nightly.kt:79; test NightPluginTest

That 'nobody yet' has no face is tested only in pictures with hand-made choices, not for the plugin. The query half with its named JVM check is not there.

Seen: With the exception for the last option taken out (every option gets a face, 'nobody yet' too) all tests of studio.surfaces.grounds stayed green, NightPluginTest and NightlyShotsTest included. engine/casefile/Suspicions.kt and a JVM check for 'you said so on day four' do not exist on the branch; the ledger says the same ('the screen half'). So the pocket cannot be done yet.

Mend: One assert in NightPluginTest that the last choice has no face. Then Suspicions.kt with its test: only for the right name, and with the first day he said it.
