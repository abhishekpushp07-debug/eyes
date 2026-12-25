9 repaired, 1 open

Interim (17:23): what stands here is certain; the rest of the lives follows. Checked at `c9b6f2c4` of `studio/d-20-25`.

- 40 · P10.10 · repaired · my 117 real saves of `c1f140d8`: 117 open (35 were refused), the hub reads all, 128 bookmarks in the right episode, 1 in a wrong one, none lost.
- 41 · P10.10, P10.16 · repaired · the same saves with their own packs: 34 of 214 finished episodes without messages, before 105. The 34 showed or submitted a bookmark of an earlier episode, which repair 12 forbids: they cannot be placed, as decided. Running episodes that only removed such a bookmark open at the same place.
- 42 · P10.02 · repaired · real bytes of versions 1 and 2, opened through `Loader`. A saved name changed on purpose without a new version, twice: `HistoricalSaveTest` sees both (before: nobody).
- 43 · P10.08, P10.09 · open · `engine/src/main/kotlin/studio/engine/session/Restore.kt:77`. The four title updates of my report open now, but only one side is checked: a saved place behind the end. When an update makes the replay longer, the place lies before the last step. Then the title opens and the app dies a moment later, at every start. See the first entry below.
- 44 · P10.07 · repaired · 2,880 taps in Episode 1 at NORMAL and FAST: all shown at once, none waits (before: 14 % over 100 ms).
- 45 · P10.19 · repaired · read: the line comes after 30 s of failure and goes when a write succeeds; leaving with a failing disk ends at the storage card. `SaveRecoveryFlowTest` does both through the real activity with a full disk. Not run by me.
- 46 · P10.25 · repaired · read: the robot plays on without `flush` and pause, the script kills it while it plays and compares inputs, hash and the reveal of two seconds ago. Not run by me.
- 47 · P10.04 to P10.15 · repaired · the eight rules broken again in nine places (sync, answer of the second rename, reveals every 60 s, fault at the end of a replay, rewind, another title's save, playing time forgotten and counted twice, a newer save in the library): 9 of 9 seen, each by a test that is meant for it.
- 48 · P10.14 · repaired · read: a failure of its own for a save that cannot be read, "Start over" with the question in both editions, "Cancel" keeps both files. Not run by me.
- 49 · P08.15, P09.23 · repaired · in the lives 15,578 bookmarks were saved or removed while the last messages still came; all were there after a kill, a restart, in the carry of the next episode and in the old chats.

New, found by the lives

## P10.08, P10.09 (43) · engine/src/main/kotlin/studio/engine/session/Restore.kt:77 and director/RestorePlayback.kt:61
What is wrong: an update can make the app crash at every start of the title. `valid` accepts every reveal position from 0 to the end of the replay. If an update adds a message to what the player has already done, everything moves by one: the first message of the last step is then not the next one after the saved place, or `completedEmits` jumps over a message that was never shown. `Playback.revealItem` then fails its `check` (Playback.kt:130) in the session's coroutine, which nobody catches. The save is not changed by it, so the next start dies too. In the library "Restart episode" still helps; the edition with one title has no such door.
Seen by: saves in all episodes, player just after an answer. `showActions` switched on: 92 of 119 in the season and 7 of 11 in mini crash. In lives with changing content (a message more or less, another chat, other words, order of answers, rules of proof) 4 of 15 seasons died of it. The content changes this repository has made between `c1f140d8` and today do not trigger it (they restart the episode), so nobody can have met it yet; the next small change of `title.toml` can.
Smallest repair: what comes next must be the very next message. In `valid`, after the check of `completedEmits`, in place of the range of `revealed`: the first `ItemAdded` in `step.emits.drop(completedEmits)` with `seq > revealed` has `seq == revealed + 1`, and when there is none, `revealed == step.world.seq`. Otherwise the episode restarts with the notice, as decided for 43. Tried (9 lines): 6,511 lives with 1,631 updates, no crash and no title that does not open; 448 engine tests green; 4,310 lives without updates, no episode restarted by mistake. The range check alone is not enough, I tried that first.

## P22.16, P10.09 · engine/src/main/kotlin/studio/engine/session/UpdatePolicy.kt:51
What is wrong: an update that restarts the running episode throws away the notebook pages that the player saved from earlier episodes, while the notice says that he kept everything from them. When he restarts the episode himself they stay (`ViewState.starting`).
Seen by: a saved page of Episode 1, Episode 2 changed: `pagePins` is empty afterwards; the coach marks stay.
Smallest repair: `view = file.view.starting(current.key)`. Tried, 448 engine tests green.

What holds so far, on `c9b6f2c4`: 50,051 lives of the app with 187,596 inputs and everything Phases 14 to 22 bring into a save (search, clock, file, comparison and argument answers, pages with half-written words, read marks, places in chats, saved pages), through whole seasons: killed at any moment and at any single file operation, by a power cut that loses what was not synced or by the end of the process, with a full disk, half-written and damaged files: no input, bookmark, ending, page or old chat lost beyond what the order allows. 150 real saves of the owner's first app `35e68c62` and 177 of `1a2d73ae` all open, those of `35e68c62` at the same message, on the same screen, with every old chat.

Not run here yet: a second launch into a title that is open, an ending while the app is away, the app's own boot and library, everything that needs a phone or a real power cut.
