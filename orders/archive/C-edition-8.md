Kept as it was until 25 December, 19:50.

# Session C: repairs 99 to 117 on the branch `repair/c`

Edition 8, 25 December 2026, 17:50 (India). What holds for everybody is in `ORDERS.md` (edition 15); this page holds only for you. Your last page is `orders/archive/C-repairs-75-88.md`.

75 to 83 and 85 to 88 are done, and 86 was worth the day: Episode 4 would have stood still twice in the owner's hand. Your own walk through Episode 1 saw the same things as Claude's. Thank you. **Parts 1 and 2 count as ready:** you need no gate of your own for them any more. E joins your head `ae49bb36` now, and the whole gate runs once, on the joined head (`ORDERS.md`, point 4).

**Part 3, before the owner holds his first app.** Claude's check has played Phases 14 to 17 and the repairs of the saves: 46 points. You would have had most of them; to be quicker, B has taken the lock, the names and the list's rows, and D the conversation and the list. The evidence, with how to see each one again and which cure was already tried: `git show origin/check/phase-14:docs/checks/phase-14.md`, the same for 15, 16 and 17, `git show origin/check/recheck-2:docs/checks/recheck-2.md`, and nothing else there. "(15, 1)" means the first entry of the report on Phase 15. The letter in brackets is the one that counts for the model.

| Worker | Part 3 | Then, part 4 |
|---|---|---|
| 1, lead | 99, 100 | 84, 107 |
| 2 | 101, 102 | 109, 112, 113 |
| 3 | 103 | 108, 110, 116 |
| 4 | 104, 105, 106 | 111, 114, 115, 117 |

99. **P14.12, P14.23, P09.14** [S] (14, 1). Who puts his phone away for two seconds with a chat open comes back to a story that stands still for ever. `RevealLoop` remembers the focus that arrives during the pause and applies it in `thaw()` (three lines, tried). The test uses the real activity: chat open, stop, start, the next message comes.
100. **P15.10, P15.12, P15.23** [S] (15, 7). After every start all notices of the day come once more, with their sound, also the dismissed ones. What was seen or dismissed goes into the save.
101. **P10.08, P19.20, P19.04** [S] (16, 1). After every restart the photographs from before the last answer are gone, for good. Collect the steps of the replay in `restoreCurrent` and give them all to `mediaOrigins`; voice notes ask the same index. Test: two photos, an answer between them, a restore.
102. **P10.08, P10.09, P22.16** [S] (recheck-2, both entries). The second app that the owner gets could crash at every start on the saves of the first: a saved place must be followed by the very next message, otherwise the episode restarts with the notice (nine lines in `Restore.kt:77`, tried with 6,511 lives). And an update that restarts an episode keeps the pages saved from earlier ones (`UpdatePolicy.kt:51`, one line).
103. **P15.03, P15.04, P09.08** [U] (15, 1). He reads a message in the notice, taps it, stands before an empty page, and then sees the message being typed that he has just read: 135 times in the season. **Decision, the better of the two ways: the pause runs before the notice, not after the tap; what a notice has shown is there at once.** Episode 1 keeps its length; the eleven tests that expect the old moment get the new one; the opening of the first minute stays as it was approved. That also ends the second half of this point: after the last line of a chat the next notice waits as long as a reader needs for that line. (The head of the empty page is B's.)
104. **P14.15** [S] (14, 3). The shade opens by speed or by a quarter of the way, closes with a swipe up or a tap beside the rows, and has margins, the bar above and a handle below; an action for a screen reader. Record the mounted one.
105. **P15.05** [S] (15, 5). The pill that leads lies on the back arrow. Decision: in the middle, below the head of the page, never on a control. When it is his own turn it says so in other words, with a pencil, and no banner comes. The same pill for a question that waits elsewhere. The dot at the home pill comes, as ordered.
106. **P14.14** [S] (14, 5). The first dialog of the game shows a telephone, the name of the game, and "Allow?". The app that asks gives name, icon and what it wants.

Then the tests of the modules you changed on your own machine, and `REPAIR C, PART 3 READY` with the commit id in your hand note.

**Part 4, on E's joined head** (merge `studio/e-23-24` once, when its hand note says JOINED 1). First 84, as soon as D has written PHASE 22 FINISHED.

107. **P14.10** [U] (14, 4). When the story leaves the phone, the whole phone is covered: the wallpaper of the lock, blurred and dimmed, no bar of the phone above, and a question as a sheet over the scene. The final story will use this often: your best worker.
108. **P15.13, P09.17** [S] (15, 3). A line that names no chat has no home: it is shown over whatever is open, and the stack stands two seconds after the last one.
109. **P14.05** [S] (14, 7). The clock walks during a wait and never goes back inside an episode. Keep that rule in one place: with the phones of Phase 52 it may go back once, at a change of phone.
110. **P17.16, P09.05** [S] (17, 7). A message of the same person ends her three dots, whoever began them.
111. **P15.24** [S] (15, 8). The recap of the next day comes the next day, without the player's own unsent line.
112. **P15.02, P15.03** [S] (15, 9). An episode that begins without a time shows its day and the first time that stands in it; B writes that into the pack (98).
113. **P16.06, P16.07, P17.17** [S] (16, 9). Old messages do not move the clock, and the player's own carry their ticks. Write no old messages for Tareekh: that is story.
114. **P14.07, P14.02** [S] (14, 10). The shield over moving pages goes when less than a few pixels are left; Back on a question that must be answered pulses it once, to be seen.
115. **P14.18, P14.09** [S] (14, 8). No field of the app lets Android's keyboard learn the names of the story; the exclusion bands where the proof swipe is mounted, or out with them.
116. **P14, P15** [U] (14, 9; 15, 11). One test that opens Episode 1 on the real `StoryPhone` with fingers, from the lock to the first answer, takes the place of the models beside the app. Then the twelve breaks that nobody noticed.
117. The small ones of 15 (its last entry) [S], and what your own walk has found: the pin counter over the page, "1 results", three missed calls in one tiny pill.

Then `REPAIR C, PART 4 READY`.

**If you are free:** Episode 2 and 3 on the joined phone, as you did with Episode 1.
