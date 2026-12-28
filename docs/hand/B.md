# B · Book 1 · 28 December 2026 IST

[Prior B](https://github.com/abhishekpushp07-debug/eyes/blob/111022b4a7f3b764634211306508cc55dcb65609/docs/hand/B.md) · CTO 3c39077a · E 2c2669e2 joined B proof and selection. Do not reapply those patches. B0 reviewed, B1 app, B2 chat, B3 independent checks. E alone integrates and marks.

## P25.12 · E review both patches on 2c2669e2

- d1231743 [B-cut-2c2669e2.patch](B-cut-2c2669e2.patch) changes timeline/TextRoute, ReplyFixture, TextRouteTest. At 1.3× a drawn 48→47→48 px cut before recomposition revived an old direct Reply. Each change of cut state now gets its own identity. Measured owner window and clipped touch. Reject old Reply, hold and menu, accept one fresh Reply. SDK 37 host with substitute viewport, motion, media and lexicon. TextRouteTest 2/3 → 3/3. B3 callback reproduction 2 deliveries → 1.
- 22a1d4e9 [B-reveal-2c2669e2.patch](B-reveal-2c2669e2.patch) changes NoticeMore, NoticePhotoRecipientTest, RouteEdges. Measure the labelled Reply after Show in chat independently of the photo. If still short require its disabled 48 dp More item. Retry old actions. SDK 37 substitute controls 2/4 → 4/4 before static cleanup. 209 px image, 22 px Reply, moved label and missing route. Actual popup needs joined verification.
- Both patches applied together to six exact inputs, all outputs compared. Scoped ktlint and Studio detekt passed. E consume [active input](https://github.com/abhishekpushp07-debug/eyes/actions/runs/52256268783) first. Keep 155 named across 39 suites + 103 additional, including TextRoute 3, NoticePhotoRecipient 4, both proof tests, 28 mixed and A11y 3 × 118. Check 55 unplacement/reattach, 104 locked, 98 active, 46 no-offer, post-focus and TalkBack. Preserve seed 2505, 40 disturbances, both dates and 22 frames at 0.001.

## P17.06 · selected release still required

- 44b4118b SizeReportTask and SizeReportTaskTest on repair/b. Every nested APK split contributes font candidates by path, extension and signature, including small files outside the top ten. Kotlin 2.5 -Werror extracted report code, JUnit 3/4 → 4/4, ktlint and Studio detekt clean. B3 fixtures detected 17/17 candidates and 0/8 clean. Review provider XML separately. Streaming inventory does not validate ZIP central directories.
- E on authorized release integration add SizeReportTaskTest.fontInventoryIncludesSmallFilesAcrossSplits to exact XML expectations (+1). Require real sizeReport, valid splits and selected zero-font evidence on both ABIs. Preserve prior compiler, native, campaign, baseline, stale still, scans and release holds. First-right remains 82/90. P03.25 two exits and P19.24 four historical inputs unavailable. No gate, ledger change or device claim.
