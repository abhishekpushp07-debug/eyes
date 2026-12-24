# Phase 09 · Episode 1 in virtual time

The scripted player finished in **11 minutes 5.161 seconds** at NORMAL. The longest wait was 11.790 seconds while composing and sending. Both runs ended in the same world as the independent route. The pacing profile and the story are unchanged.

## From lock screen to ending

`TareekhE1VirtualPlayTest` starts `TitleSession` with the compiled episode, the title's pacing profile and a virtual clock. The run starts at the initial lock and ends when the session first publishes `EPISODE_ENDED`, including the final lock hold.

| Pace | Duration | Share of NORMAL | Reveals | Notices | Chat changes |
| --- | ---: | ---: | ---: | ---: | ---: |
| NORMAL | 665,161 ms | 100% | 222 | 40 | 37 |
| FAST | 387,528 ms | 58.26% | 222 | 40 | 37 |

FAST met the 60% limit. The two runs ended with the same world hash. A chat change counts a switch between different threads after the first chat opens. Opening an app or entering a scene adds no chat change.

The player follows each notice after 1 second, including the unlock, and taps Send 1 second after composition finishes. Other responses take 2 seconds. The reference route selects the first correct option at each reachable choice, accepts the available pin and completes the page correctly. It submits 17 sends, 17 choices, one pin and one page.

An additional check varied the correct options across all 18 definitions, including one recovery choice the route bypasses. The 384 combinations produced 128 distinct NORMAL durations from 650,188 to 669,995 ms. All of these durations are inside the approved range.

## Five longest gaps between reveals at each pace

Line numbers refer to `titles/tareekh/seasons/s1/e1.txt`. The sequence number identifies the item that ended the gap. Each interval includes the player's response, any story-time gap and any typing or hold before the next reveal.

| Rank | NORMAL | Sequence | Line | Cause |
| ---: | ---: | ---: | ---: | --- |
| 1 | 11,790 ms | 59 | 92 | Player composition and send |
| 2 | 10,262 ms | 65 | 99 | Scripted four-minute silence, compressed |
| 3 | 9,331 ms | 61 | 94 | Player composition and send |
| 4 | 7,261 ms | 69 | 112 | Change of focus and contact typing |
| 5 | 7,239 ms | 7 | 15 | Change of focus and contact typing |

| Rank | FAST | Sequence | Line | Cause |
| ---: | ---: | ---: | ---: | --- |
| 1 | 6,844 ms | 59 | 92 | Player composition and send |
| 2 | 5,466 ms | 61 | 94 | Player composition and send |
| 3 | 4,618 ms | 65 | 99 | Scripted four-minute silence, compressed |
| 4 | 4,183 ms | 109 | 160 | Player composition and send |
| 5 | 4,177 ms | 69 | 112 | Change of focus and contact typing |

## Replay checks

All 500 FAST runs with focus seeds 0 through 499 revealed items 1 through 222 in order and ended with the scripted NORMAL world hash. The player visited other chats and the home screen before following notices and could leave during typing.

The separate opening-minute golden starts with a 2-second unlock. Its 117 entries cover 23 reveals, 19 cues, 4 notices, 10 typing starts, 59 composition updates and 2 ready states. Increasing the maximum typing time by 10% changed that timeline.

## Recovery and profile assumptions

The scripted hash also equals the independent BEST route from Phase 8. The mini fixture resumed from 50 seeded instants with 0 final hash or subsequent cue differences. The test compares the sequence of state changes from the next reveal and relative timing outside player polling. Skippable waits restart. A 2,000 ms fixed hold interrupted after 740 ms resumed for 1,260 ms. A restart during the ending does not replay the ending cue.

The existing profile defaults scale ordinary waits by 0.45 and typing by 0.55. Tests also cover an explicit 0.5 factor. The profile has no separate fields for several waits. This implementation uses the minimum typing interval for hesitation and media, the two read bounds for delivery and online read, the upper read bound for automatic send and draft rest, the lock hold for both ending intervals, the gap ceiling for recap and the silence interval for a nudge.

A carried bookmark contains the thread and sequence only. The selector requires that item to be visible in its own thread. A later episode reusing both identifiers cannot be distinguished from the original bookmark with the existing schema.

## Approved measurement

The owner revised the NORMAL range from 14–22 to 10–22 minutes on 24 December 2026. The longest wait at each pace must stay within 15 seconds and be explained by a hold, a silence or the player's draft, composition or send. A contact typing alone does not qualify. The FAST ceiling remains 60% of NORMAL. The tables above record the five longest observed intervals per pace.

The integrated gate passed in 14 minutes 24 seconds. All 325 ledger rows were verified. The independent replay reproduced the two durations and all 500 focus seeds.
