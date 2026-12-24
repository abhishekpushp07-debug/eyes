# Session C: Phases 14 to 19, branch `studio/c-14-19`

Edition 3, 25 December 2026, 03:19 (India). New: how to merge B's repairs of the session and the director (below), and the owner's first app comes from E now. Your running points stand in `ORDERS.md` under "Repairs, by owner". What holds for everybody is in `ORDERS.md`; this page holds only for you.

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

## Merging B's repairs 27 to 30: your shape, B's behaviour

B has repaired four faults of the session and the director on its own branch (02:16 to 02:42): P09.23 (the player may act while his own line waits), P09.08 (a question or a scene line tells the player where it is), P09.13 (the lock in the middle of an episode), P07.10 and P07.20 beside them. They are the most important repairs of the night: without the first, the one thing Episode 1 asks of the player cannot be done.

Your versions of these files count, and they have another shape than B's: 27 files differ, `RevealLoop.kt` is 179 lines shorter with you and `Playback.kt` is new. So this merge cannot be "ours" and it cannot be "theirs". **B, who wrote the repairs, prepares the join for you** on a branch `merge/b-into-c`: your head plus B, in your shape, with B's tests green. When B's hand note says `JOIN FOR C READY`, merge `merge/b-into-c` in place of `studio/b-08-13`, look at what it did to your files, and run your own tests on it. Until then do not merge B. Should you have to do it yourself after all: keep your shape, and bring B's change of behaviour into it by hand: `accepts` in `Navigation.kt`, the focus before a question, `attention` when no scene is running, the test in `LockPlayback.kt`, the notice that names its chat. B's new tests are the judge: they come along unchanged and must pass on your branch. If one of them cannot pass on your shape, write why into `docs/questions/C.md` and leave the test red; never take it out.

## The owner's first look

It comes from Session E now, which holds the whole app. You give no app file.
