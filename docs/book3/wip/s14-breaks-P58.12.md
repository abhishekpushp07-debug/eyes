# P58.12, findings of the breaker (for S06)

Looked at 5104e40a0. Tests that hold what nobody held: commit 1dcbccb32 (branch s14-a-p58-12), 12 tests, `:apps:photos` 76 of 76 green.
The lead stopped the round before my 16 breaks had a valid run: the unbroken code was red in the runner's own JVM. So there is no table of breaks.

Six red tests lie outside the repository, as a patch on that commit: `/tmp/claude-0/s/037798797309/scratchpad/A2/p58-12-faults.patch`.
All six ran, and each was red for the reason given here. Files are under `apps/photos/src/main/kotlin/studio/apps/photos/`.

1. **Settings, library or an ended app throw him to the top of the grid.** `Visit.names()` writes down place and picture, not the row (Visit.kt, PhotosPlugin.kt:82).
   Test "an app that was taken away shows the row he looked at". Seen in the real app too: p58, scroll, settings, Back.
2. **The next examination opens the picture of the last one and takes a minute without a touch.** `Seats` keeps a visit by phone alone (PhotosPlugin.kt:98).
   Test "on the second visit no picture lies open and no minute is gone": 4 minutes left, not 5.
3. **A picture of a new day arrives while he is away and he stood at the top: it lies above the edge, and nothing says so.** The order says the app opens on the newest.
   Test "whoever stood at the top finds a picture of a new day there". For the same day it is right.
4. **An album that went and came back opens by itself.** `admit` hides what is gone, the visit still names it (Gallery.kt:81). The same with a picture (seen in a probe).
   Test "an album that comes back does not open by itself".
5. **A finger beside the running time of a film opens a tile that lies under it.** The foot of the page takes no touch (view/ClipPage.kt:101).
   Test "a finger under a film opens no other picture".
6. **With letters of 2.0 a strip 8 dp wide beside "Details" presses "Albums" under it** and closes the picture (view/PictureDeck.kt:114).
   Test "a finger beside the details does not fall through to the page below".

At 360 x 568 with letters 2.0 in the real app newest, list, album and bin are whole, in English and Hinglish, with an album name of 43 letters.
Did not run: an album name of 81 letters in the real app, 2,000 pictures on a phone (DEV).
