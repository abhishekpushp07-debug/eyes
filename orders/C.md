# Session C: you are the line. Phases 14 to 19, branch `studio/c-14-19`

Edition 4, 25 December 2026, 04:00 (India). What holds for everybody is in `ORDERS.md` (edition 11: read "How we work from now" first); this page holds only for you.

From now on the other three sessions rest, and everything the owner can still spend this week goes to you first: 117 of your 150 pockets wait for their marks, and nobody after you can mark anything before you have. Work with all four workers, in the order of the phases, each pocket at the tier of its work order. `gate/c` is running on GitHub's machine: good; read only its result.

| Worker | Part |
|---|---|
| 1, lead | The merges, Phase 14 (the phone itself), then all marks and the gates in order |
| 2 | Phase 15, lock screen and notifications |
| 3 | Phases 16 and 17, the list of chats and the conversation |
| 4 | Phases 18 and 19, sending and attachments |

## The join with B: your shape, B's behaviour

B has repaired four faults of the session and the director on its own branch: P09.23 (the player may act while his own line waits), P09.08 (a question or a scene line tells the player where it is), P09.13 (the lock in the middle of an episode), with P07.10 and P07.20 beside them. Without the first, the one thing Episode 1 asks of the player cannot be done.

Your versions of these files count, and they have another shape than B's: 27 files differ, `RevealLoop.kt` is 179 lines shorter with you and `Playback.kt` is new. So this merge can be neither "ours" nor "theirs". **B, who wrote the repairs, prepares the join for you** on a branch `merge/b-into-c`: your head plus B, in your shape, with B's tests green. When B's hand note says `JOIN FOR C READY`, merge `merge/b-into-c` in place of `studio/b-08-13`, look at what it did to your files, and run your own tests on it once. Until then do not merge B, and go on with your phases. If one of B's tests cannot pass on your shape, write why into `docs/questions/C.md` and leave the test red; never take it out.

## Your points

0. **P14.25 and the reading time of P06.22.** You found the cause yourself, and so did E: the episode that is measured first pays for warming the reader (14.0 ms for Episode 1, 3 to 6 ms for the five others, on the same code). The limit of 15 ms stays. B repairs the measurement (its repair 38: warm up until the median no longer falls, then measure; clock tests in a stage of their own). Until that reaches you, P06.22 is judged by its own focused run and does not hold P14.25: when the rest of your gate is green, mark P14.25 with both numbers in the report, the focused one and the one inside the whole gate. Go on with Phases 15 to 19 at once. The four JVM settings of that run (`-Xbatch`, `-XX:CompileThresholdScaling=0.1` and the two others that your Phase 14 report names) stay out of the build files: the tests run on the JVM as it comes, and B's repair makes that enough.
1. The engine learns two things for you. After B's repair 28 `InteractionView` names the chat of its question: use it for P18.04. After repair 27 the player may act while his own line waits: your screens must not hide those actions at such a stop.
2. Compose. With your sources through `06971d70` the joined compiler names 368 findings: 194 unstable parameters in `apps/chat`, 49 in `ui/phone`. It is the heaviest open item of your phases: a chat that redraws too much will never scroll like a real one. The inventory from the compiler first, then the repairs; an exception only in `config/compose-allow.txt`, with the symbol and the reason. No stability demand is loosened. Write the count into your hand note after each phase.
3. D's watcher saw, at 360 × 640 with text size 1.3, a thin strip of launcher labels below the banner in `shell-page-NOTICE`, rows 120 to 123. Check the backdrop at that size against your design; if it is a fault, repair it and add the size to the set of captures.
4. Rule 2, your files by the list of 01:40. Marked done: `surfaces/DialogSurface.kt` (P14.14), `ui/phone/shell/ImeSupport.kt` (P14.18). Waiting: `ui/phone/notify/ReminderSurface.kt` (P15.10), `ui/phone/lock/LockWidgets.kt` and `WidgetSlot.kt` (P15.16), `apps/chat/Avatars.kt` (P16.22), `engine/query/DayBreaks.kt` (P17.02), `timeline/JumpMotion.kt` (P17.19), `timeline/Counters.kt` (P17.20), `live/VisitViewport.kt` (P18.08), `live/DelayedClock.kt` and `DelayedMessage.kt` (P18.12), `live/GroupBehaviour.kt` (P18.16), `live/ActionLines.kt` (P18.17), `gesture/LocalizedReplyBubble.kt` (P18.20), `live/NudgeHighlight.kt` (P18.24), `media/RegionOverlay.kt` (P19.07), `media/PlaceholderPhoto.kt` (P19.20), `media/image/PackImageRetention.kt` (P19.21). No pocket in their first commit: `SavedLineRoute.kt`, `info/SessionGroupInfo.kt`, `live/DirectorTypingPresence.kt`, `timeline/DirectorTyping.kt`, `timeline/TypingSlot.kt`, `thread/DisplayedRows.kt`, `media/SessionMediaLines.kt`, `ui/phone/cards/PlaybackCards.kt`, `platform/PlatformNotifications.kt`.
5. P18.16 by rule 3: in the mounted conversation every sender of a group has his own stable colour on the first bubble of a run and a small avatar at the last; the image is taken there, with four senders, a mention of the player and a member who was removed later.
6. D and E wait for five marks of yours before all others: P15.09, P17.21, P19.05, P19.07, P19.08.

When Phase 19 is marked and pushed, write: PHASE 19 FINISHED. D begins then. The owner's first app comes from Session E; you give no app file.
