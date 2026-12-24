# Session C: Phases 14 to 19, branch `studio/c-14-19`

Edition 2, 24 December 2026, 22:30 (India). What holds for everybody is in `ORDERS.md`; this page holds only for you.

Your repairs from `main` and all of Session B are in since 22:17: good. Your version of `engine/src/main/kotlin/studio/engine/session/` and of `director/Attention.kt` is now the one that counts for everybody; D and E take it over. From here on merge only `studio/b-08-13`, whenever it has new marks, and use its real parts instead of your stand-ins.

| Worker | Part |
|---|---|
| 1, lead | The merges, Phase 14 (the phone itself), then all marks and the gates in order |
| 2 | Phase 15, lock screen and notifications |
| 3 | Phases 16 and 17, the list of chats and the conversation |
| 4 | Phases 18 and 19, sending and attachments |

Four places in the conversation where Google's skill for Compose (`.agents/skills/jetpack-compose-performance`) sees a possible stutter while scrolling. Worker 3 repairs them with the tests of Phases 17 and 19, once:

- `apps/chat/src/main/kotlin/studio/apps/chat/gesture/SwipeLayer.kt`: every message row listens to `onGloballyPositioned` on every frame, only to know its left edge at the moment of a touch. Keep the coordinates from `onPlaced` and ask them when the finger comes down.
- `apps/chat/src/main/kotlin/studio/apps/chat/media/PhotoBubbleView.kt`: the same; the place of the photograph is needed only at the tap.
- `apps/chat/src/main/kotlin/studio/apps/chat/media/LoopClipView.kt`: use `onVisibilityChanged` instead of counting the visible part by hand.
- `apps/chat/src/main/kotlin/studio/apps/chat/media/AlbumView.kt`: `BoxWithConstraints` inside a list row; a small `Layout` places the tiles in one pass.

When Phase 19 is marked and pushed, write: PHASE 19 FINISHED.

## Then, once: the owner's first look

After Phase 19 a player can hold Episode 1 in the hand up to its first tool. Build the debug app (`:app`, the variant with the hub) and give the owner the APK as a file in your chat, with three short lines of simple Hinglish: that this is an early look with placeholder pictures, how to install the file, and what to try. What he answers goes into `docs/questions/C.md`, in his own words. The app goes to nobody else and nowhere else.
