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

**S05/2 · P57.13 · serious** · panel/src/main/kotlin/studio/panel/PanelReport.kt:130 (Player.yes), with PanelFile.kt:37 (lineFor)

A player who takes back his yes to being counted is still counted, and his single road is still shown to the writer.

Seen: PanelFile.text() leaves out every record once counts is taken back, so the newer file he hands in has no day (lastDay = Int.MIN_VALUE) and no records, and the older file with the old yes wins. Probe on the untouched source: old file with promise, counts and road and two records, new file = PanelFile.read(old.copy(yes = PanelYes(1)).text()). PanelReport.of(old, new).roads still holds his road with 2 records. With five players of whom one has withdrawn, the line still says '5: {ANY=5, SAID_SO=5, SILENT=5}', where four remain and it should say nothing. PanelBook.heard uses the same rule. The existing test covers only a withdrawn file that still carries its records, which the phone never writes. S05's ledger at e60a8b332 names the same fault as open.

Mend: Give the yes line its own day, or let a file without a counts yes that arrived later win over every earlier file of the same mark. Test with a file that went through text() and read().

**S05/3 · P57.06 · serious** · script/cli/src/main/kotlin/studio/script/cli/PackWords.kt:112 and 133-148 (LaterRows.left, goes, onlyLater); script/cli/src/main/kotlin/studio/script/cli/TitleCut.kt:172 (notes)

The names of the season's endings stay in a build released through episode 1, and the writer is not told.

Seen: Probe: the practice title with the real table type EndingTable ('endings', after = 2) and one ending with an invented name, released through s1/e01. Row with a flag only: the ending with its name stands in title.pack, 'rows of tables 0', and no note mentions it. Row that names a choice in episode 1: the same. Only a row that names a choice in episode 2 is cut. The work order says a table another crew adds next month is covered without a change here, and TitleCut says that what it cannot decide it counts in its notes. No compiler fills this table yet, so no build leaks today; P73.02 will write book/endings.toml, and its own example begins with a row of one flag. The breaks on this pocket were noticed: withoutLaterPins switched off turned nothingOfALaterEpisodeIsInAnyByte red, and old messages of later days kept turned anOldMessageOfALaterDayGoes red.

Mend: Cut the endings table by type: it goes when its 'after' lies behind the last released episode. Count every row of an unknown title table that names neither an episode nor a known thing in the notes, so that the writer is asked. Do both before P73.02 is joined.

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

**S06/2 · P58.03 · serious** · engine/src/main/kotlin/studio/engine/query/GalleryPictures.kt (view) and GalleryView.kt

The gallery of a locked phone gives out all its pictures. It knows locked albums but not a locked phone.

Seen: Engine probe with ExamSample.open(episode(lock = lock())): session.examination(...).locked is true, and session.gallery(frame, title).pictures holds [photo-one] although no code was entered. The test break in this pocket was noticed: with the bin of a locked album unfiltered, whatWasThrownAwayFromALockedAlbumLiesInTheBinWhenTheLockIsOpen went red.

Mend: Return an empty view (no pictures, albums, counts or bin) while a lock with Door.Phone of this phone is shut, and add the case to GalleryViewTest.

**S06/3 · P58.09 · serious** · engine/src/main/kotlin/studio/engine/phone/PhoneContents.kt:73-74 (the only place that asks Door.Folder); engine/src/main/kotlin/studio/engine/files/RevealedFiles.kt; script/compiler/src/main/kotlin/studio/script/compiler/check/LockCheck.kt (seen)

Files behind a locked folder appear in the files list although the lock was never opened. Once a file's own line has been played, nothing asks the folder's lock.

Seen: Engine probe: a lock before folder 'zip', the file 'hidden' in it revealed by the line after the question, wrong code 1111 with an answer of the writer. Then opened(lock) = false, and session.revealedFiles(frame) = [list, sheet, hidden]. The list, its count and the file search all start from this directory. LockCheck.seen refuses only what is visible before the question, so such a story compiles.

Mend: Take files whose folder stands behind an unopened lock out of the published directory (RevealedFiles or fileProjection), the way GalleryPictures does with closed albums. Test: wrong answer and time over, and name, count and search of the file stay empty.

**S06/4 · P58.09 · serious** · engine/src/main/kotlin/studio/engine/phone/ExamSession.kt:58; engine/src/main/kotlin/studio/engine/phone/ExamDesk.kt:20; surfaces/src/main/kotlin/studio/surfaces/tool/ToolFeedback.kt:46

In a title without a table of phones, wrong codes at a folder or album lock are never counted. The list of reasons therefore never comes, and a player who does not find the code stands there for good.

Seen: Engine probe: one-phone title (no PhonesTable, no PhoneTurns), folder lock with resolve = retry, codes 0000, 0001, 0002, 0003 sent the way UnlockPlugin.send does it. Result: lockView.misses = 0, tried = [], recordedToolMisses = 0, localToolOptions gives 0 options where 2 should stand. Phones.inHand(frame) is null there, so looked() returns the view unchanged, and ToolFeedback counts nothing for 'unlock'. offerOptions has no time limit by default. LockCheck lets such a lock through (album() allows hand == null).

Mend: Store the try also when no phone table exists (PhotoTable.ONLY_PHONE as the phone, no start), or count it in ToolFeedback when Phones.inHand is null. Test the three misses on a title with one phone, also after closing and opening the app.

**S06/5 · P58.11 · serious** · surfaces/src/main/kotlin/studio/surfaces/unlock/UnlockPlugin.kt:105

A break stays green: when the pad never reports a refused code, no test notices. That one line takes the minutes, writes the custody line and leads to the list of reasons.

Seen: I replaced session.intent(Intent.Look(frame.playback, Target.Text(code))) by a line without effect. UnlockPluginTest 3 of 3, PadTouchTest 3 of 3, PadAgreementTest 2 of 2 stayed green; only PadStateTest was red, from the other break. With the line missing every wrong code is free and the reasons never appear.

Mend: In UnlockPluginTest or PadTouchTest enter a wrong code on the real pad and assert lockView(frame).misses == 1 and the spent minutes. After three wrong codes assert that the reasons are offered.

**S06/6 · P58.14 · serious** · apps/chat/src/main/kotlin/studio/apps/chat/media/ViewerInfo.kt:32

In the picture viewer of the chat the sheet cannot answer a question that asks for a detail. The pocket promises the same buttons there, for all photographs in messages.

Seen: Probe in apps/chat: an open question whose answer is DetailTarget(wide, device), picture open, 'Info' pressed. session.fileAnswers(state).detail = true, the line with 'Rear camera' is there once, and 0 lines can be pressed. viewerInfo calls pictureSheet without 'answers', and DetailTarget occurs nowhere in the main code of apps/chat. In the photos app the same sheet gets its answers through StoryLinks. The sheet itself is well tested: making silent lines pressable turned PictureSheetStateTest and PictureSheetShotsTest red.

Mend: Give viewerInfo the same SheetAnswers as the photos app: move the 'sheet' part of StoryLinks to :ui:phone and use it in both. Test one detail question answered from a message.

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
