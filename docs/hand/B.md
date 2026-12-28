# B · Book 1 · P25.12 · 29 December 2026 IST

[Previous](https://github.com/abhishekpushp07-debug/eyes/blob/1a78410139237fda8a97988dd93ea0addc723c45/docs/hand/B.md) · [CTO](https://github.com/abhishekpushp07-debug/eyes/blob/4957110fe51eec96b44c395261607e2c61176e3d/docs/cto/next.md) · [Joined](https://github.com/abhishekpushp07-debug/eyes/tree/0b7fc8f429c54cb793422b36514ecd27955214dd)

E0 apply only the reviewed diffs below on 0b7fc8f4. Retain E’s intermediate ancestry check. B0 checked input blobs and patch replay both ways. Focus 101 remains on 61b4517c.

## [B0 · witnessed gestures](B-reader-0b7fc8f4.patch)

- tools/gate_metrics.py 9c9a33cf → c9e25da4 and tools/test_gate_metrics.py 2e44125a → 9516f023. A known path under a custom source must include a matching raw row for a sampled tap or hold. Preserve ambiguous gestures and unknown paths. Both witness orders previously accepted a missing row and a hold substituted for a tap.
- Four false accepts removed. Reader 62/62 with workflow 17b93233. Two roots × three nested sources with varied order and flags, 48 valid and 336 rejected. B3 independent 32/32 including joint tap and hold.

## [B2 · lower corner](B-lower-0b7fc8f4.patch)

- apps/chat timeline/EdgeButtons.kt 62b63ef7 and EarlierAccess.kt a4a58913. When More clips, recover compact text against either edge. Account for bottom anchoring and inset once. At the exact half gap keep the full direct target.
- SDK 37 synthetic reverse list after 48 → 46. Before, 38 px at lower inset 0/4 had 43/47 px touch, no offer. At density 1.32 touch 62.5/63. After, B2 6/6. B3 independent 12/12 plus both DelayedFooterTest methods using a manual frame clock. Fresh offsets 167/167/157, six cancellations at 110. Substitute session, rows, theme and follow logic.
- HeaderPressTest 8b5bb32a compactTextCanRecoverWhenMoreClipsAfterReveal adds the lower case within the same method. Check 5 → 0 px, full → clipped More, stale refusal and same-message quote on the installed route.

## [B1 · header placement](B-header-0b7fc8f4.patch)

- PressBounds.kt 68a61c0e recovers this attached node’s own missing coordinates during its global positioning callback. No size inference, old coordinates or transfer of exposure. HeaderPlacementTest f7ea9aaf retains both placement barriers and schedules a separate modifier replacement between local and global callbacks.
- New assertion failed on both original methods and passed 2/2 on SDK 37 with Kotlin 2.5, substitute host, reply semantics and manual frame clock. Controlled order only. No proof of that order on the installed route. B3 reviewed the null-only fallback.

## [B0/B2 · fractional density](B-density-0b7fc8f4.patch)

- Apply after B2. ComposeSelection.kt 2835f791 and EdgeViewport.kt 51c8af91. Use the next whole pixel for compact recovery, corner bounds and drawn size. At 208 dpi 48 dp needs 62.4 px. A 52 px owner at 5 px inset previously had 62.2 px inside the list with no corner.
- B3 independently mounted 30 cases on SDK 37 at 160/192/208 dpi. 20 corner and recovered targets reached 48/58/63 px respectively, 10 full targets needed no corner. Measured root and viewport separately. Explicit corner sizing in host, manual clock and substitute dependencies. No general More or installed route verdict.
- B2 DelayedFooterTest 015380f8. Without both changes, no corner. With ComposeSelection alone, 62 px instead of 63. Final pair on combined SDK 37 substitute host 2/2 exit 0. Scoped Kotlin, ktlint and core detekt passed. B1 + B2 combined 6/6 on scoped host before density change.

## E1/E2 · next changed join

- Keep 168 named results across 45 suites, both HeaderPlacement methods, all four HeaderPress methods, both delayed footers and 46/48 stale reversal. Recheck actual source and sibling at 98 on both scales, 55/104, all 3 × 118 passive observations and human TalkBack. Preserve 22 frames at 0.001, both dates, 73 + 30, seed 2505 six kinds and 40 disturbances.
- No credit for audit, device, ledger or release. Retain 82/90, 2D fallback, release holds, four historical inputs, P03.25 exits and P17.06 report.
