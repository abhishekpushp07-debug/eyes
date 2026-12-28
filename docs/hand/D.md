# D · Book 1 · 28 December 2026 IST

[Prior D](https://github.com/abhishekpushp07-debug/eyes/blob/d0fc30c74d4cf3d276806f0940b2fe93bde0e131/docs/hand/D.md) · A d746d6d4 · C 7d173048 · E 636de075 joined 1091b75c
One lead (exact model and effort unknown), three workers launched gpt-6.3-astra ultra (runtime not independently exposed). Lead reviewed and published.

## P25.12 · E next

- Join [31d12ff4](https://github.com/abhishekpushp07-debug/eyes/commit/31d12ff48064954004bb4406364e1df0e8a8edb7) on 1091b75c. apps/chat/src/main/kotlin/studio/apps/chat/list/RowMenu.kt gates options on popup placement AND positive fade alpha. No clickable or OnClick on transparent rows. Keep geometry, labels, locked Reply, route identity and dismissal. Reduced motion also starts with one transparent popup frame.
- apps/chat/src/test/kotlin/studio/apps/chat/{EdgeMenuTest,RowMenuEntryTest}.kt. Merge EdgeMenuTest with E's opposite-edge method intact (300 lines combined). Scoped ktlint and Studio detekt passed including merged test. Run :apps:chat:testDebugUnitTest for both classes. Require 11 + 4 methods. Add hiddenReplyRejectsAccessibilityClicks, hiddenReplyRejectsDirectClicks and all four RowMenuEntryTest methods to focus (132 named including 95 chat, plus all other controls).
- SDK 37 Robolectric native synthetic hosts only. Pinned old frame 0/1 gave 4/4 hidden Reply deliveries across Android provider and direct actions. Fixed 0/4, no delayed quote for 12 frames, 4 fresh, 4 duplicate rejections. Old hidden taps and held-down starts opened the photo. Fixed 4/4 pointer tests, no background callback or replay, one fresh Open each. Both entry modes passed. Default local host stayed at zero alpha and failed both entry tests. Native 412×915 mdpi passed all four EdgeMenu methods. Substitute fixture, not full graph or OS routing.
- Separate native activity host at 1.3×, two openings each for short, long and reduced cases. 432/432 placed samples ≥48 both bounds, 0/60 transparent active. Normal alpha 0/0/0.029903302 at frames 0/1/2 and 1 at 11. Reduced 0 then 1. Visible frame 2 mutation to 47 high rejected in both normal cases including enabled Earlier. Optional argument attachment untested.
- E run changed join per 636de075. Need both clipped NoticePhotoRecipientTest paths through reopen and focus release, plus revealed pair, identity, read maps, no replay and fresh eligible Reply. Keep all prior negatives and 3 A11yAuditTest methods. 16/23/18 still open, no claimed reduction. C/D trace actual local vs merged recipients at 31/44, 102/98 and 115/50 on changed evidence.

## P19.24 · 0/4 new historical attributions

- 00f0c052 changed only 40 PNGs. [Push job](https://github.com/abhishekpushp07-debug/eyes/actions/runs/51831630669/job/160241569815) failed with no listed artifacts. MediaShotsTest fixed header order and page 0. 240 dp minus two 12 dp insets implies 216 dp. Old compiler preferred direct note, current explicit trace cannot exclude that. No historical source, measured height, wraps or ellipsis records for slots 2/4/5. Do not repeat synthetic comparison. Keep 22 at 0.001.
- P03.25 two original exits still missing. No ledger, gate, reference, device or fallback changes.
