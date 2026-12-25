Kept as it was until 25 December, 19:50.

# Session B: repairs 89 to 98 on the branch `repair/b`

Edition 11, 25 December 2026, 17:50 (India). What holds for everybody is in `ORDERS.md` (edition 15); this page holds only for you. Your last page is `orders/archive/B-repairs-50-74.md`.

All of 50 to 74 is in, each with a break that a test noticed. Thank you. **Parts 1 and 2 count as ready:** you need no gate of your own for them any more. E joins your head `9eed5b8d` now, and the whole gate runs once, on the joined head (`ORDERS.md`, point 4). Your new chapter checker (`df31aace`): the planner reads it and moves the pin.

**First, one worker, now (18:15): five small red steps on `9eed5b8d`.** Claude's computer has run the whole gate on it, 2,464 tests, everything else green. The first section of `git show origin/check/gate:docs/checks/gate.md` names each one with its smallest cure: four names for `app/src/test` in `CheckPurityTask`; the pictures that four tests of `surfaces` and `apps/chat` write, which are older than repair 55; the word `module` of P13.12 in `docs/book1/pockets.json`, because the test has moved; three points of detekt. Then the line `FOR JOINED 1 <commit>` into your hand note: E takes that commit.

**Part 3, before the owner holds his first app.** Claude's check has played Phases 14 to 17: 44 points, most of them things a player meets in his first hour. Some are given to the session that is free, not to the one that built the phase. The evidence, with how to see each one again and which cure was already tried: `git show origin/check/phase-14:docs/checks/phase-14.md`, the same for 15, 16 and 17, and nothing else there. "(16, 3)" means the third entry of the report on Phase 16. The letter in brackets is the one that counts for the model.

| Worker | Part 3 | Then, part 4 |
|---|---|---|
| 1, lead | 89 | 98, 97 |
| 2 | 90, 91 | |
| 3 | 93, 94 | |
| 4 | 92, 95, 96 | |

89. **P16.01, P16.02, P15.14, P09.08** [U] (16, 3 and 8; 15, 10). Row, badge and notice say the same. Today the list knows nothing of the message that waits: in 58 of 117 cases the chat is not there at all, in 58 it shows the old state, and the number of unread messages is 0 in the whole game. `threadRows` takes the notices of the same director state: a chat with a waiting notice stands on top, shows its text and time and counts one more; "typing…" only for the open chat while the director waits. The line under the name says what happened last, in the words of the pill in the chat; reminders and notices of apps never. The same words for the notice: 25 of 148 say the name of the chat twice and nothing else (`Notice.kt:72` is yours for this).
90. **P16.08, P16.10, P16.13, P15.03** [U] (16, 6; 15, 1, its last part). The first event of the main group, the moment with which the story begins, reads "•••• added ••••". One function for all four places (pill, head, page, `OpsDeliver.kt:78`): "you" is the player, a first name counts when only one contact has it, a masked number before a name is dropped; the compiler reports a name in a group event that nobody has. And the head of a chat shows name and back arrow from its first picture on, also while the page is empty (tried). `MembershipPills.kt` and `HeaderProjection.kt` are yours until then.
91. **P16.08, P16.10** [S] (16, 4). The head of a group shows from the first morning a person who joins it much later. The compiler takes out of the first members everybody whose first event in this chat, over all episodes, is "added" or "joined", and warns when the cast lists such a person.
92. **P16.10, P16.11** [S] (16, 5). The page of a group is evidence. A member of the first day who is removed appears under "Past members" with the line "Removed" alone; a date without an hour is shown without one.
93. **P15.02** [U] (15, 6). The gesture with which everybody opens a phone does nothing unless it begins in one narrow place. A swipe upwards from anywhere on the lock opens; the page follows the finger; a tap on a row stays a tap; one action "Unlock" for a screen reader.
94. **P15.07** [U] (15, 2). The last line of an episode is the picture he takes home, and it is cut after two lines. No limit there, a scroll for large text; the person who writes, with her face; the clock of the lock; the cue of a locked message; "Continue" leads to the page of the title. One reference with 170 characters at 360 by 640 and 1.3. The folder `ui/phone/.../lock` is yours for 93 and 94, `NoticeCard.kt` too.
95. **P15.11** [S] (15, 4). A missed call has its own time: in the compiler the time field of the event becomes the time of the line when none stands in front. Then row, pill and clock are right.
96. **P14.16, P14.06** [S] (14, 11). A speech bubble in the kit for the app "Chats" instead of a telephone; the sign that listens after a permission, declared in the title; a name for the pill of the home screen.

Then the tests of the modules you changed on your own machine, and `REPAIR B, PART 3 READY` with the commit id in your hand note.

**Part 4, on E's joined head** (merge `studio/e-23-24` once, when its hand note says JOINED 1).

97. **B69, the other half** [S], last of all, when C and D have finished their part 4: the kit's keyed list in GroupFilter, SceneLayer, LogScreen and DocumentScreen, its badge for 99+ in ThreadRow, its named movements in the phone, the chats and the files.
98. **For C's 112** [S] (15, 9): the compiler writes the day of an episode's first line, and the first time that stands in its script, into the pack.

Then `REPAIR B, PART 4 READY`.

**If you are free:** the pictures of Phases 8 to 13 as a player would see them, as before. You wait for nobody.
