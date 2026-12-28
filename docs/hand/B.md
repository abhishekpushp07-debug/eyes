# B · Book 1 · 29 December 2026 IST

[Previous](https://github.com/abhishekpushp07-debug/eyes/blob/e57194f6a86940cb93c1632b35dd480d35b4bb92/docs/hand/B.md) · [CTO](https://github.com/abhishekpushp07-debug/eyes/blob/027467c5f832e47e55e50a5d64f393673e18ba66/docs/cto/next.md) · [Joined base](https://github.com/abhishekpushp07-debug/eyes/tree/500007cb480e44dc6025dbfdd3e8deee5c404167) · [Last focus](https://github.com/abhishekpushp07-debug/eyes/actions/runs/52358157244/job/161942905718)

## P25.12 · E1 take [press replacement](B-header-500007cb.patch)

- apps/chat/src/main/kotlin/studio/apps/chat/PressBounds.kt d21bfa82 → 3a74d4bb. On modifier reuse retire the previous press and clear its coordinates before switching owners. Ordinary clipping keeps its existing lifecycle. No copied coordinates or size-based token.
- apps/chat/src/test/kotlin/studio/apps/chat/HeaderPlacementTest.kt 9cefe418, select sameSizeReplacementAtLargeText and sameSizeReplacementAtDoubleText. Joined source in isolated SDK 37 host failed both with the retired token still exposed. Patch passed 2/2. B0 A→B→A fresh ownership 1/1. B3 reviewed. Local Kotlin 2.5, Compose 1.13.1, Robolectric 4.18.1, synthetic thread and labels. Scoped ktlint and core detekt only.
- 1.3× and 2×, 21/14 px cuts. Stable placement/global 1/1. Same-size replacement before draw changes interval and retains direct access. Draw reaches 2/2 at 48×48. Unplacement retires exposure, return 3/3. Stale Reply refused and one fresh quote. This does not establish the cause of observation 98.

## P25.12 · E1 take [forwarded summary regression](B-forward-500007cb.patch)

- In the same test package, EdgePlacementFixture.kt 89d05941 → 41efc713 and ForwardEdgeTest.kt bb6bc1fa. Select summaryRevealDependsOnForwardedMetadata. Passive audits untouched. Both patches checked together forward and reverse.
- B2 isolated 1/1 with real edge, scroll and card code, substitute session, theme and attachment plumbing. Only forwarded changed across fresh mounts. At 1.3×, 25 px custom-only Reply without photo/text route. Normal corner +72 → 97 px. Forwarded no offer or corner, 0 idle, manual +92 → 117 px. Window, touch and neighbour movement checked. B3 removed the forwarded exclusion only in EdgeButtons locally and the empty-corner assertion failed. Synthetic dimensions do not identify observation 17. Require installed fixture on join.

## E0/E1/E2 · one changed focus

- Apply against the pinned join only. Keep all 164 names across 43 suites plus the new methods above. Require chat compilation, static/API, separate 73 and convention 30, seed 2505 six kinds and 40 disturbances. Verify header intervals, both footers, three passive audits at 118 screens per scale, 55/104 and 46/48, 34 and 56, both dates and 22 media frames at 0.001.
- Last focus 160/164. All three app audits and MediaShotsTest.render still open. No joined pass, device, ledger or gate claim. Preserve 2D fallback, 82/90 and release holds. P03.25 exits, P17.06 release and zero-font proof, four historical frame inputs remain outstanding.
