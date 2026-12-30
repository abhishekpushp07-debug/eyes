# What is remembered in the code of S06 (decisions 151 and 161)

Read on 6790a3ffd: every `remember`, `rememberSaveable`, `derivedStateOf`, `produceState` and every scroll in apps/files,
apps/evidence, apps/photos, apps/chat/media and info, surfaces/unlock and search, ui/phone/examine and media,
shell/OpenQuestion and ToolMemory. "Read" means that nobody has shown it with a test.

## Remembered without asking again (161)

| No | Place | What he would see | State |
|---|---|---|---|
| 1 | apps/evidence board/BoardClue.kt:168 | The board is drawn while the story is still paused, and the clue he had open is lost | patch `s06-w1-clue-scope.patch`, see below |
| 2 | apps/chat media/LiveAttachment.kt:158 and :175 | A picture stays "unavailable" at a wrong height until its row is made anew | left, see below |
| 3 | apps/chat media/SessionLoops.kt:80, SessionVoice.kt:79 and :108 | A moving picture or a voice note stays dead | left, see below |
| 4 | ui/phone examine/ExamGate.kt:67 | A page that was refused once stays shut on a later visit | left, see below |

**2.** `photos.pages` is empty while the phone is locked, stands at a gate, or the frame was overtaken. The shell draws no app
under a lock (`InstalledDesktop`, `ShellLayers`), but it does draw one at a gate. What is left in the app is the moment between
a frame and its drawing. A chat mounted under a lock would show it red, but that is a phone which does not exist. If the lost
row of S14's kill-3 turns out to be this, begin here: the key that is missing is whether the media origin is known.

**3.** The same question, but the line above it leaves when the story does not play. Only a pause and a return between two
drawings gets through. No test can stand there without a hook in the code.

**4.** The gate is no key, and the comment there wants a refused page to stay shut. It would be wrong only if the page never left
the screen between two visits, and I found no road to that.

Asks something without a key on purpose: apps/chat info/DevicesPlugin.kt:30 (its comment says why), and `takes` in
shell/OpenQuestion.kt (documented there). Read and right: ToolMemory, PictureAnswers, surfaces/unlock, search/SearchPlugin.

## Kept under too much: it closes under his hands

| No | Place | What he would see | State |
|---|---|---|---|
| 5 | apps/evidence board/ReadingSources.kt:67-68, GroupOrigin.kt:64 | He reads the paper or the group page behind a clue, anything happens in the story, and the page closes | mended, BoardBookmarksTest and GroupOriginTest |
| 6 | apps/chat media/LiveMediaGrid.kt:75 | A picture opened from "Shared media" closes with the next message of that chat, not only with a new picture as I first wrote. By reading, a message of any other chat does it too: the pages of the grid never equal the old ones | mended, DetailsRoadsTest |
| 7 | apps/chat info/GroupFilter.kt:86 | Somebody joins the group, and his place and his search in that page are gone | left, see below |

**7.** It is meant so. `GroupInfoArtifactTest.clearingAndReplacingThePageCannotRestoreAWordingFromAnOlderProjection` demands that the
search closes when the page is replaced, so that no wording of an older page can be found. To keep his place would mean to loosen
that test. If the lead wants it, the place alone can be kept (`rememberScrollState` outside `key(page)`), and the search goes on
closing.

## A scroll that is not remembered by what is shown (151)

| No | Place | What he would see | State |
|---|---|---|---|
| 8 | surfaces search/ConversationSearch.kt:217 | New results open in the middle, the best ones lie above | S09's file: `s06-for-s09-scroll.patch` |
| 9 | apps/evidence board/Board.kt:30 | Another tab of the board opens at the place of the last one | mended, BoardInteractionTest |
| 10 | apps/files list/FileListing.kt:123 | The search in Files, like 8 | mended, FoundFilesTest |
| 11 | apps/photos view/BurstStrip.kt:43 | From one long burst to the next the chosen frame is out of sight | mended, PictureViewTest |
| 12 | apps/chat media/MediaGridView.kt:63 | Voice notes and documents share one place | mended, MediaGridCompositionTest |
| 13 | apps/files paper/LiftedPaper.kt:62, doc/DocumentScreen.kt:110, log/LogScreen.kt:133 and :174, log/NightBook.kt:80, calls/CallRows.kt:174 | Only after the process was killed: the next file he opens gets the place of the last one, or lies there already lifted | worker 2 |

`apps/chat/media/ClipPage.kt:116` was the lead's and is done.

## The other way round: a place that is lost when he comes back (read, not proved)

| No | Place | What he would see |
|---|---|---|
| 14 | apps/evidence EvidencePlugin.kt, `EvidenceScreen` | He opens a clue far down on the board and goes back: the board is at its top again, on the tab "All". The board leaves the screen while a clue is open, and with it goes what it remembered |
| 15 | apps/files EpisodeFiles.kt, `Screen` | He types a word in Files, opens the first hit and goes back: the word is gone and the list is at its top. The same cause |

The lead wants 14 mended, and 15 after worker 2 has committed EpisodeFiles.kt. 14: the test is in `s06-w1-board-place.patch`, there
is no mend. It has to keep the tab and the place above the branch in `EvidenceScreen`, and S12 changes that very line
(`return BoardContent(...)` becomes `return boardPage(...) { ... }`). So I would mend it on top of S12 and not before.

## Other crews in the same files (`git merge-tree`, S07 at d7c0071c8, S12 at 4848fbcb7)

What is committed here (5, 9 to 12) meets both without a conflict. 1 had one with S07: they changed `BoardClue.restore(...)`
inside `rememberBoardClue`. The mend is now an effect of its own under that block, so their line stays as it is.
`merge-tree` still names one conflict in that file, among the imports: both of us add lines at the same place, and both sets
are wanted. S12: no conflict.

## Beside it

In a chat only words, a single photo and a film can be held (`attachmentEntry` in media/LiveAttachment.kt). An album, a moving
picture, a paper, a voice note and a place get no message sheet, so no reaction either.
