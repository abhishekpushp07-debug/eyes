Kept as it was until 25 December, 19:50.

# Session E: the joined head, the owner's first app, Phases 23, 24 and 25. Branch `studio/e-23-24`

Edition 8, 25 December 2026, 17:50 (India). What holds for everybody is in `ORDERS.md` (edition 15); this page holds only for you. Your last page is `orders/archive/E-edition-7.md`.

You waited for two hand notes that only GitHub's machine kept from being written. That is over: the parts of B and C that are done count as ready, and Phase 20 is green. **From now on your branch is the head of the whole project:** everything is joined on it, and the whole gate runs on it and nowhere else.

**1. JOINED 1, now.** `studio/d-20-25` at `3ae8ec05` (the code of `c9b6f2c4`, and all marks to Phase 22), then `repair/b`, then `repair/c` at `ae49bb36`. For B begin with `9eed5b8d`; five small cures follow it (18:15), and its hand note names the commit in the line `FOR JOINED 1`: merge that as well before you push. The planner has tried it: D comes in clean; B clashes with your work in thirteen files (`HubBridge`, `Library`, `PlayPhone`, `RootHost`, `RootScreen`, `SessionHolder`, `Settings`, `Sheets`, `Glass`, `SettingsScreen`, two tests, the list of tools); C in four (`VoiceBubbleView`, `InstalledQuestion`, `ShadePanel`, `StoryPhone`). Take no side by habit: both changes have a reason, and both hand notes name the break that a test noticed. Both tests must notice it afterwards too. `mounted.py` is your quickest check: your branch has 0 today, and the planner's trial, which took one side only, had five (`PhoneFeedback`, `ViewerMedia`, `WindowWallpaper`, `FrameHistory`, `SoundSettings`); whoever shows up there has lost his connection in a clash. The join is U. Then the tests of what both sides changed, the pictures that changed recorded once (a watcher looks at one sheet; the nine comparison pictures as C has them), push, and the line `JOINED 1 <commit>` into `docs/hand/E.md`. Then the same commit to `gate/e`: GitHub's machine works again since 18:05. A red step that is not yours goes into `docs/questions/E.md` with file, message and smallest repair.

**2. The marks of Phases 23 and 24,** when `docs/hand/D.md` on `studio/d-20-25` says PHASE 22 FINISHED and that gate is green: take D's marks, prove what is not proven yet, set yours, write PHASE 24 FINISHED. One gate serves P23.25 and P24.25.

**3. The owner's first app** is the next goal of all four sessions. Until now he has seen pictures, and he gets one first impression. Claude's check has played Phases 14 to 17 and found what he would meet in his first hour: a story that stands still after the phone was put away for two seconds, photographs that are gone after every start, a lock that does not open where the thumb begins, a conversation that jumps with every message, a last line that is cut off. So:
- You wait for `PART 3 READY` in `docs/hand/B.md` on `repair/b`, `docs/hand/C.md` on `repair/c` and `docs/hand/D.md` on `repair/d`. Take each one as soon as it is there; do not wait for the third to begin with the first.
- Then JOINED 2, the same way, and its gate. `mountCheck` may name files of Phases 23 to 25 and nothing else.
- Build the debug app with the hub (`:app`). Before he gets it, one of you goes the way he will go, on whatever you have that comes nearest to a phone: install, open, play Episode 1 to its last line, put the phone away with a chat open and come back, leave in the middle, turn the phone, press Home at the end and return, begin Episode 2.
- Give it to him as a file in your chat, with three short lines of simple Hinglish: that this is an early look with placeholder pictures and sounds, how to install the file, and what to try first. Ask him for a screen recording of his first ten minutes. What he answers goes into `docs/questions/E.md` in his own words. The app goes to nobody else and nowhere else, and never into the repository.

**4. Phase 25** beside it, on JOINED 1, with the workers as before:

| Worker | Part |
|---|---|
| 1, lead | the joins; P25.01, P25.15, P25.23, P25.24, P25.25; all marks |
| 2 | Playing it: P25.02, P25.03, P25.05, P25.22 |
| 3 | Measuring and packing it: P25.06 to P25.10, P25.18, P25.19 |
| 4 | Looking at it: P25.12, P25.13, P25.14, P25.20, P25.21; then P25.04 and P25.11; the two books P25.16 and P25.17 last |

- What can be built and tried on JOINED 1 is built now. The runs that prove the whole app come once, when `PART 4 READY` of B, C and D is joined as well (JOINED 3): run earlier, they would have to be run again.
- A fault in another session's phase goes into `docs/questions/E.md` with the file, what you saw and the smallest repair; the planner routes it. Only a missing connection is yours.

**5. The end of Book 1.** When Phases 1 to 25 are all `done` or `pending-device` on your branch and JOINED 3 is green: merge it into `main` so that every file of `main` is yours, remove the folder `.studio` from `main`, and put the link of the green run into P01.16 and P11.21 (a run on `gate/e` counts). Then write into `docs/hand/E.md`: PHASE 25 FINISHED, and where the owner finds the newest app file.

**If you are free** while you wait: the sounds and the 3D of Phases 23 and 24 on the joined phone, as a player would meet them; one line for each thing that a careful studio would not let pass.
