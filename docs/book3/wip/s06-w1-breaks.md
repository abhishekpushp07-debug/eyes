# The breaks of a5f2e2786 (P66.04, the details of a photo)

Written on 5a682bb96. **None of these was run.** "Notices" is what I expect from reading the tests, not a result.
One edit at a time, then undo it with `git checkout -- <file>` and look at `git diff`.

One run for all of them: `python3 tools/book3/shards/shards.py <scratch> :apps:chat,:apps:photos DetailsRoads PictureRead PhotoDetails`

Files, short: READ = `ui/phone/src/main/kotlin/studio/ui/phone/media/PictureReading.kt`,
CHAT = `apps/chat/src/main/kotlin/studio/apps/chat/media/PictureRead.kt`.

| No | Edit | Notices |
|---|---|---|
| 1 | READ:25 `listOf(Details(file), file)` becomes `listOf(file)` | DetailsRoadsTest, all roads that answer (wants the panel); PhotoDetailsTest "the photo the story asks for answers it"; PictureReadTest.aStoryThatStandsStillHearsNothing, the line "control" |
| 2 | READ:25 the same becomes `listOf(Details(file))` | DetailsRoadsTest (wants the file); PhotoDetailsTest the same; PictureReadTest.openingDetailsReportsOnlyTheOfferedRevealedFileOnce |
| 3 | READ:25 `firstOrNull { it in offered }` becomes `first()` | PictureReadTest.aDifferentFileTargetCannotBeConsumedByThisPhoto (a refusal appears); DetailsRoadsTest (wants the file) |
| 4 | READ:28 `setOf(DirectorMode.PAUSED, DirectorMode.ENDED)` loses `DirectorMode.PAUSED, ` | PictureReadTest.aStoryThatStandsStillHearsNothing; PhotoDetailsTest "a story that stands still hears nothing" |
| 5 | READ:28 loses `, DirectorMode.ENDED` | I expect **nobody**: an ended story has no question, so READ:23 returns anyway |
| 6 | READ:22 loses `director.locked \|\| ` | I expect **nobody**: no test opens details on a locked phone |
| 7 | READ:22 loses `director.gate != null \|\| ` | I expect **nobody**: no test opens details at a gate |
| 8 | CHAT:37 delete the whole line `if (!list && focus != ...) return` | PictureReadTest.aPageHeHasLeftIsSilent |
| 9 | CHAT:36 becomes `val list = false` | DetailsRoadsTest.thePicturesOfTheChatFromTheList |
| 10 | CHAT:36 `it.id == thread && ` deleted | I expect **nobody**: the fixture has one conversation. It would let the list of another app through |
| 11 | CHAT:40 `pages.getOrNull(selectedPage)` becomes `pages.firstOrNull()` | DetailsRoadsTest.onePictureOfASet and .anotherPictureOfTheSetIsNotAnAnswer |
| 12 | `apps/chat/.../media/AlbumControls.kt:47` `readPicture(thread, item, index)` becomes `readPicture(thread, item)` | DetailsRoadsTest.onePictureOfASet |
| 13 | `apps/chat/.../media/RegionListener.kt:46` `readInfo = { ... }` becomes `readInfo = {}` | DetailsRoadsTest.thePictureInItsMessage, .thePicturesOfTheChat, .thePicturesOfTheChatFromTheList |
| 14 | `apps/chat/.../timeline/MessageActions.kt:134` `{ host.readPicture(it.thread, row) }` becomes `{ }` | DetailsRoadsTest.theSheetOfItsMessage |
| 15 | `apps/photos/.../view/PictureDeck.kt:98` delete `table.links.read(frame.asset)` | PhotoDetailsTest "the photo the story asks for answers it" |

5, 6, 7 and 10 are the open ones. If a run confirms that nobody notices them, 6 and 7 want a test (a question with
the phone locked, and one at a gate); for 5 the word can go instead, because the engine already says it.
