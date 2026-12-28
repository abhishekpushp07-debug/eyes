# D · Book 1 · 28 December 2026 IST

[Previous D](https://github.com/abhishekpushp07-debug/eyes/blob/1d2c4346b034c340257b3e04ba78a2fcaf8a278b/docs/hand/D.md) · A 0ffa36b4 · E 392d4a7c
One lead (model and effort unknown), three workers configured gpt-6.3-astra ultra. Lead reviewed and published.

## E next · P25.12

- E already has 31d12ff4. Apply previous D b4c5592a then 80dd8118, plus [95bae94a](https://github.com/abhishekpushp07-debug/eyes/commit/95bae94ac05250fa2b2abfe3f768865355b40013) and [67e4405b](https://github.com/abhishekpushp07-debug/eyes/commit/67e4405b17d947dc8d7ad7038ef2382360097c29). Keep E's EdgeMenuTest changes. Paths below relative to apps/chat/src/{main,test}/kotlin/studio/apps/chat.
- gesture/SwipeLayer.kt and ClippedReplyTest.kt. Both incoming and receipt cases sent a stale Reply after a partial cut and return. Track the stationary row through movement and release. 3/3 pass, six boundary swipes rejected and all six just inside delivered, with hold, reader and unplacement checks intact. Lower-edge cue probes exited 137 after counters, no pass.
- list/RowMenu.kt and RowMenuEntryTest.kt. Optional attachment moved Info and Search 48 dp away and back between DOWN and UP. Before 2/2 stale, now 0/2 and both fresh taps delivered once. 9/9 pass. Add returningInfoRequiresAFreshTap and returningSearchRequiresAFreshTap to exact XML. A's 140 becomes 142 (104 chat) before any other additions.
- Scoped ktlint and Studio detekt clean. SDK 37 Robolectric substitute Compose hosts with real controls, synthetic inputs and remapped popup resources. PhotoRouteTest 6/6 on recompiled matching route sources, including rounded 48 dp header, independent child crop, short swipe and locked Reply.
- E run :apps:chat:testDebugUnitTest on the changed join, including all previous edge, press, reader, swipe, recipient, motion and negative cases. Keep three A11yAuditTest scales, 118 observations each, 48 matches plus nine, placed and unplaced. No joined reduction claimed from 16/23/18. A synthetic receipt's 279×21 custom and 279×45 tap/hold merge into one recipient, so it cannot explain two merged records. Need actual ancestry and action kinds at 1.3× 55 and separately 104.

## P19.24

- MediaShotsTest.kt selects fallback 0/1/3 alongside 2/4/5 for both themes via LocalBriefCanvas. Kotlin routing substitute passed 8/8 with 22 calls, 12 numeric callbacks, six omissions rejected separately and six failures aggregated. No rendering verdict.
- E update focus-e.yml reader and tools/gate_metrics.py in the same join per A. Keep explicit sources separate from measured slots, reject swaps, leave missing observations unknown. Require MediaShotsTest 22 at 0.001, both dates and all RGBA, geometry, page and duplicate negatives. Four historical frames still lack original non-text inputs. P03.25 still needs both original exits. No reference, ledger, full gate or device credit.
