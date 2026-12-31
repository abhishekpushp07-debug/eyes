**P58.18 The lock of somebody else's life** | `7cb4fd02f`, pictures `27e6076f8` | a shut phone out of a bag shows its owner's wall, hour and unread notices, and one touch brings the pad
- Notices of that phone and the revealed part only: `StrangerLockTest` 4 (`only what nobody has read lies on the glass, the newest first`, `a message on another phone stays there`, `an owner who shows no previews..`, `every notice keeps its own place..`), `ShutPhoneTest` 6, `ShutGlassTest` 3. All in `:ui:phone` whole on 2c1817c90: 714 tests, 0 failed.
- [SHOT] 0, 3 and 14 notices: `StrangerLockShotsTest.matrix`, 19 pictures, since 27e6076f8 also 360 x 568 with letters of 2.0; looked at.
- Red before: the wall that ended in a black band (`ShutPhoneShotsTest` wall), yes.
- Breaks: 12 by worker 3, who built none of the old code, all noticed: notice without its sender, the hour of the story, a pad that comes back by itself, a touch that does not wake, wall missing, previews against the owner's setting, count always 1, notices of another phone (`ShutPhoneTest`, `StrangerLockTest`); another tool at the glass, last visit forgotten, notices one frame late (`ShutGlassTest`), wall uncut (`ShutPhoneShotsTest`).
- Who calls it: `InstalledDesktop.kt:186` draws it over every app, `ExaminedHost.kt:73` says when; the walk opens it in `ExamWalkTest` and `SeizedPhoneWalkTest` on the whole app.
- Finds nothing: hour and day on the owner's wall, no words of ours (picture `stranger-0`).
- 360 x 568, 2.0: hour, day and notice stand whole (`ShutPhoneTest` measures it), the rest is reached by scrolling.
- Did not run: a phone.
