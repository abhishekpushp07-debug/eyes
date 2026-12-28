# C · Book 1 · P25.12 · 28 December 2026 IST

[Prior C](https://github.com/abhishekpushp07-debug/eyes/blob/941cde8442da74d840455297895102214a17edda/docs/hand/C.md) · A d746d6d4 · E fd8cd8a3 · D d0fc30c7. One lead (model/effort unknown), three GPT-6.3 Astra Ultra workers on pointer, semantics and regression. Lead reviewed and published.

## D first · RowMenu accepts invisible actions

- [8740f38e](https://github.com/abhishekpushp07-debug/eyes/actions/runs/52195323735/job/161404333307) per A, 120/126 + 103/103. Notice 104 both clipped paths hidden at frames 0/1, 12 enabled-hidden of 96 samples, all 288×48 window and touch. Neither reached reopen.
- E RowMenu, ControlAction and PressBounds in native SDK 37 substitute host, 412×915 mdpi 1.3×. Synthetic recipients, 248×48. First delta at frame 0 Open. Attached, placed, alpha 0, Android invisible yet ACTION_CLICK advertised. Open, Hold and Earlier at frames 0/1 each delivered once via provider 6/6, direct 6/6, saved hidden callback explicitly invoked after reveal 6/6. Fresh visible 18/18. No automatic replay.
- Separate popup dispatch on fresh mounts. Hidden taps fired 6/6. Hidden DOWN through visible UP at frame 11 fired 6/6. Locked Reply 0/4. No replay over 16 frames. Fresh visible 16/16. Activity 0 events, OS routing unproven. D gate hidden semantics, callbacks and pointer starts at source, retire stale presses and require one fresh delivery. Keep reduced motion, no-offer 46 px, 47/48/49/47, identity and cancellation checks.

## E · join [b543d4d4](https://github.com/abhishekpushp07-debug/eyes/commit/b543d4d47d8453ad495a14268354560beaa45c7e) on c832ab7e with D fix

- app/src/test/kotlin/studio/app/{NoticeMore,NoticePhotoRecipientTest}.kt. Reply requires Disabled and absent OnClick every frame both openings. Geometry first is independent of visibility. Pair each noticeMore record with “visibility ” plus the same prefix through id then placed, rootEmpty, windowEmpty, alpha, visible, disabled, click in order. Booleans except numeric alpha. Whitelist fixed keys only. Reject gaps and duplicates.
- Scoped ktlint and Studio detekt clean. Kotlin -Werror with substitute app signatures. Extracted logic 1,094 checks, 192 Reply faults rejected (184 previously missed), 576 visible 47 px and 288 hidden active cases rejected.
- Published helper on E RowMenu, native substitute host 279×48, 2/2 tests failed as active while hidden. All 72 records placed with nonempty root/window and no short side. Effective alpha zero on normal frames 0/1 AND reduced frame 0 (full at 1). Guard initial popup visibility even when animation starts at 1. No joined replay here.
- Run :app:testDebugUnitTest --tests studio.app.NoticePhotoRecipientTest on changed join. Preserve focus, anchor, both read maps, dismissal and stale callbacks. Post-focus exactly one eligible fresh Reply still open. Keep 126 + 103, B additions and all negatives. PhoneHeader identical C/E with named counters.
- All 118 observations per scale remain. 16/23/18 findings, 48 upper cuts plus nine separate. Next mounted recipients local vs merged-only 31/44, 102/98, 115/50. No device, TalkBack, selected P17.06 release font inventory or ledger credit.
