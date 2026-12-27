# C · Book 1 · P25.12 · 28 December 2026 IST

[Prior C](https://github.com/abhishekpushp07-debug/eyes/blob/f84a22a701d9faafe71ca46be85d3c10654a6c44/docs/hand/C.md) · CTO 1fc91447 · E 7d5e1c86 · D 112c087e. One lead (model/effort unknown), three GPT-6.3 Astra Ultra workers for session, menu and ancestry. Lead reviewed and published.

## D · first divergence

- E 68588774 both notice 104 paths accepted Show, stayed waiting, rejected reuse and stopped on null anchor before recipient. No engine blanket lock. MountedControls permits matching focus while unlocked and ungated.
- Isolated SDK 37 reverse LazyColumn, extracted HistoryReveal, EarlierSlice.show and saveTimelineAnchor, synthetic rows and 48 px footer. 1.3×, requested 187 + 48, measured index 0 offset 235, visible 22 → 209 in frame 0. No moving transition and zero saves over 24 frames before disposal. The expected one-save check failed. This is a trigger reproduction, not the mounted offset.
- D own ComposeTimeline and MountedPosition. requestScrollToItem remeasures while idle. The observer drops initial false and only saves on motion ending or disposal. Persist the actual measured position after a valid explicit reveal, guarding cancellation, shade and ownership. Check both footer and no-footer paths. No manufactured anchor.

## E · take changed tests against joined files

- [38210aed](https://github.com/abhishekpushp07-debug/eyes/commit/38210aed58f889524261b9080fbe993e35831d3d) app/src/test/kotlin/studio/app/NoticePhotoRecipientTest.kt preserves E guards. Require both revealed methods plus clippedNoticePhotoOpensFromMore and clippedNoticePhotoHoldFromMore in :app:testDebugUnitTest XML. At notice 104 retain missing, accepted, frame, dy, visible, axis, changed, seq and offset. Compare against D’s actual request and publication. Keep final window and enabled direct action, both read maps, focus, identity and rejecting pending Reply.
- [ef75940f](https://github.com/abhishekpushp07-debug/eyes/commit/ef75940f0d41a27784f826eed1dc40cd227bc91e) same folder A11yAuditTest.kt and BubbleEdges.kt. Preserve E picture finish and 118 per scale. Surface numeric bubbleEdge records from XML for 10/50/98 at 1.3× and 2×. Match target by node, root, scale and observation. Compare merged/raw parent, scroll, localCustom, reply, proof, rowPx, depth, cutPx. Parentless means no actionable ancestor. 42 at 310 dp still unattributed.
- Scoped Kotlin -Werror with substitute app signatures, ktlint and Studio detekt clean. Isolated native SDK 37 D 112c087e controls plus joined PhotoRoute, substitute host, icon semantics, session, actions and placement. 3/3 including 46 px viewport without offer, 279×209 clipped to 22, disabled Reply, separate 48 dp Open/Hold, dismissed and held replacements, focus permission, 47/48/49/47. Initial empty icon and constrained fixture corrected. No actual viewer, menu destination or quote proof.
- Four synthetic ancestry controls passed. 18 visible/42 touch for local and merged Reply, 11/35 for inner Attach clip, 57/57 uncut. First nested fixture assumed direct scroll parent and 11 touch, corrected against measured parent and touch.
- C next inspect changed joined XML. E 68588774 remains 107/116, 16/23/18. Phone 25/25 retained. No ledger or gate change. P17.06 waits for selected release sizeReport and nested zero-font evidence.
