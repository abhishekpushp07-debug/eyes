Kept as it was until 25 December, 16:20. All of it is repaired except 81 and 84.

# Session C: repairs 75 to 85 on the branch `repair/c`

Edition 7, 25 December 2026, 13:55 (India); new is only the next paragraph. What holds for everybody is in `ORDERS.md` (edition 14); this page holds only for you.

**New at 13:55.**
1. **C79, the nine pictures: yes, as you propose.** Record exactly those nine again on `repair/c`, a watcher over one sheet, then the gate, then `REPAIR C, PART 1 READY`. D keeps its own nine; E records the whole app once at the end.
2. **86** [U], found by E (`git show origin/studio/e-23-24:docs/questions/E.md`, last part): a grant inside a scene, followed by a question that needs a tool, can leave the player in front of a scene that never ends. When such a question waits, release the scene after its last reading time (77). Test: a scene with and one without a name; a tap, an idle minute and a restart each lead on. Play Episodes 1 to 6 for it first: if it can happen there, it belongs to part 1, because a dead end is the worst thing the owner can meet in his first app; if not, to part 2.
3. **87** [S], part 2, found by E, same place: an introduction of a tool that was dismissed comes back over the open viewer after the phone was turned or the app was restarted. Keep the dismissal in the saved state, under title, episode, playback and interaction.
4. **88, P17.11** [S], part 2, found by E in the night and not passed on by me (same file, "Seven events leave the conversation blank"): an event without words and without a row to update shows an empty line in the chat. A fixed text for each kind in the registry; real words always win.

PHASE 19 FINISHED at 09:09, six green gates on GitHub's machine, no unstable parameter left in the chat, and the whole line free again: that was the work of the night. Thank you.

Claude's check has now looked at the joined phone and found eleven things in your files. Seven of them the player meets in his first hour.

**Begin like this.** `git fetch origin && git switch -c repair/c origin/studio/d-20-25`: it holds your branch and D's work on top. From here on you work only on `repair/c`; `studio/c-14-19` rests. Your files: `ui/phone`, `apps/chat`, `engine/.../session`, `engine/.../director`. The rest is B's.

**The evidence** stands in the reports, with files, lines and what was tried; for these you may read `git show origin/check/phase-12:docs/checks/phase-12.md` (called 12 below), `origin/check/phase-13:docs/checks/phase-13.md` (13) and `origin/check/recheck-1:docs/checks/recheck-1.md` (R), and nothing else there.

| Worker | Part 1 | Then, part 2 |
|---|---|---|
| 1, lead | 75 | 84, 81 |
| 2 | 77, 78 | 83 |
| 3 | 79 | 82 |
| 4 | 76 | 80, 85 |

## Part 1: before the owner holds his first app

75. **P12.23, P14.05, P14.24** [U] (12, first entry). The story's clock, carrier and battery lie behind the real status bar and the camera hole during the whole game. As the orders say, the story's bar stands below the real one: one `safeTop()` around the content inside `PhoneFrame`, the ground painted to the edge; `safeBottom()` in `OverlayContent` and on the pages without a home pill; the tool sheet clears three real navigation buttons (48 dp). Test: the assembled shell with the insets of `InsetsTest`, story clock and first control clear. And from now on the pictures of the mounted phone are taken with real insets (48 px above, 120 px below), one of them with a cutout.
76. **P15.07, P13.06** [U] (13, second entry). Who puts his phone away at the end of an episode comes back to a dead phone. Restore the ending from the last `Op.Lock` with `endsEpisode`, as tried in one line of `Restore.kt:60`.
77. **P09.08, P14.10** [U] (R, `SceneBeats.kt:60`). A scene that has only a place opens and closes in the same moment, and the last words of every other scene are gone after 0.3 seconds. Decision: after the last row of a scene, whatever its kind, the scene stands as long as a reader needs for that row (`ceilMs`), at least 2.5 seconds; a tap goes on at once. `ScenePlaybackTest` gets the new number. In the final story people meet face to face in every chapter, so this has to feel right: the watcher plays all scenes of Episodes 4 to 6 in a row.
78. **P14.10** [S] (R, `StoryPhone.kt:247`). A scene without a place shows the bare word "scene", and Episode 4 can open on an empty page. No heading where the place has no name; an event in a scene is drawn like a line of narration.
79. **P12.15** [S] (12, `Icons.kt:14`). The head of every chat writes letters of the system font for back, call and video; so do the voice note, the ticks in the list and the clock of a bubble. The kit has an icon for each.

When these are done: merge the newest `studio/d-20-25` once, gate on `gate/c`, and write `REPAIR C, PART 1 READY` with the commit id into `docs/hand/C.md`.

## Part 2

80. **P08.15, P09.23** [U] (R, `Navigation.kt:25`). A message saved while something is still being revealed is kept only in memory: up to 67 seconds without a sign, and lost when the app is closed. It goes into the save beside the reveal position, and `SessionState` shows it as saved at once.
81. **P13.12** [S]. A small gear in the shade, where every real phone has one; it opens the settings that B hands you (61).
82. **P12.16** [U] (12, `TextCache.kt:14`). One cache of 600 texts in place of two of 128 behind each other; `RowLayoutsTest` with the sizes of the app and only different texts.
83. **P09.13** [S] (R, `LockPlayback.kt:9`, `Restore.kt:88`). Two locks in the middle without an input between them.
84. **P12.11** [U] (12, `Sheets.kt:147`). Nine overlay hosts lie inside one another, so a screen reader reads and opens what lies above a required question. One slot in the shell, handed down as a composition local. It touches files of D: begin when D has written PHASE 22 FINISHED.
85. **P09.08** [S] (R, small ones). Who sends his line and leaves the chat within two seconds gets a notice from himself.

Then `REPAIR C, PART 2 READY`, the same way.

**P17.13, your question about deleted messages:** right, leave it as it is. The final story will write the old words into the event (`Ravi deleted a message · "..."`, `Ravi edited a message · "..." → "..."`), and a later phase builds the change in place on your `Item.Deleted`.

**If you are free:** play Episode 1 on the joined phone from the first notice to the last line, slowly, as somebody who has never seen it, and write down every moment at which you would know that this is no real phone. You wait for: `PHASE 22 FINISHED` in `docs/hand/D.md` on `studio/d-20-25` (for 84), 61 on `repair/b` (for 81).
