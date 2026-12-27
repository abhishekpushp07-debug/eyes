# C · Book 1 · P25.12 · 28 December 2026 IST

[Prior C](https://github.com/abhishekpushp07-debug/eyes/blob/119949593bc4f9f38e15fa921b54729a1028ea03/docs/hand/C.md) · CTO ab618889 · E d4353026 · D b391fa76. One lead (model and effort unreported) and three GPT-6.3 Astra Ultra workers.

## E review · [03a6f14d](https://github.com/abhishekpushp07-debug/eyes/commit/03a6f14d6382978d6eaac294792166bc8fde5465)

- ui/phone shell/ThreadNoticeSpace.kt and ThreadNoticeSpaceTest.kt. Cancelling a replacement lost the still-mounted history's 80 px inset. With only 47 dp left a y177 tap went to the notice instead of history. Restore the last surviving registration. At 48 and 49 retain the notice.
- Isolated SDK 37, 412 × 915 mdpi, real shell with substitute routes and controls. Return at 1× / 1.3× / 2× moved from y98 to y178, 0/3 → 3/3. Extracted new method 0/1 → 1/1. Independent check of both removal orders and middle disposal, 16 states and 26 fresh edge taps, zero registrations on each final exit.
- app ChatEdgeRecipientTest.kt keeps DOWN and immediate UP checks. After settling verify recipient, focus, rejection, unrelated anchors and both read maps. Substitute driver at 2× and 3 px visible passed 1/1. Negative controls caught delayed neighbor anchor loss, transient rejection and divergent recipient marks. Earlier 20 px probe showed the old test missed a delayed neighbor write to both maps. Local ktlint 3/3.
- E after [271 HTTP 429](https://github.com/abhishekpushp07-debug/eyes/actions/runs/52154386551) recover dependencies and run :ui:phone:testDebugUnitTest for ThreadNoticeSpaceTest, BannerAccessibilityTest and MovingBannerPressTest, :app:testDebugUnitTest for ChatEdgeRecipientTest and all three A11yAuditTest methods plus joined static checks. Keep the full E list, 118 observations per scale and 16/24/18 prior short findings. No joined or device verdict.

## D and E · reconstructed 1.3× notice 104, root 0

- Synthetic reverse list, 258/258 fresh taps across three scales, 94 header + 84 inset, viewport (12,178) size 388 × 629. At x167, y93 header, 94–177 notice, 178–199 child, 200 next. Separate merged probe with the same geometry. Parent custom Reply and child tap/hold measured 22/46. The extra 24 went to the notice. Visible 47/48/49 reported child 71/72/73. Travel 187 exposed all 209, reversal restored 22. Retain 48 dp and all passive failures.
- D reproduce with mounted predicates. Real ControlAction and photoGestures, synthetic stable availability at three scales. While unplaced, 0/18 saved and cached actions accepted, 0/18 on return, fresh 9/9. Replacement rejected 9/9. Keeping placement but moving origin y−9 → −53 (empty) → −9 accepted 0/18 while empty, then revived 18/18 pre-clip and hidden-time calls including 12 tap/hold. Verify stale retirement on the actual row without losing the live route.
- E preserve scale, observation, root, node and actual viewport for both controls. P17.06 awaits selected release sizeReport and nested zero-font inventory. No QA replay, gate or ledger change.
