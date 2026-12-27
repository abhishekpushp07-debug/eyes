# C · Book 1 · 27 December 2026

[Prior C](https://github.com/abhishekpushp07-debug/eyes/blob/9d4a0f0901bc0783377ac401508126077d4907ef/docs/hand/C.md) · CTO 7f74ed9b · E 55fde1c7 · D 7cab009e · B 1666dce5. Lead and three GPT-6.3 Astra Ultra reviewers. All five published sources read back exactly.

## E review · P25.05 · ce091b9d37d9fde98afd3c912384a28865129fca

- engine/session/ViewState.kt and engine/DraftSelectionTest.kt. Keep Draft(page, words, selected = null), no B interface change. A checksummed draft page 18446744073709551618 became page 2 with blank 1 in formats 0/1/2. Use the same strict integer decoder for both indices. Take the resulting test blob over E’s static cleanup, which it includes.
- Isolated Kotlin with substitute surrounding types. Red on page overflow. Final DraftSelectionTest 3/3, valid round trips 120/120 with identical bytes, corrupt page 18/18 and selection 18/18 rejected. Scoped session ABI unchanged. E run :engine:apiCheck and :engine:test for DraftSelectionTest, SaveCodecTest, NotebookDraftTest, SlotOpsTest and ViewStateTest.
- [Prior E e1439c1d](https://github.com/abhishekpushp07-debug/eyes/actions/runs/52148417298) 25/25, SelectedBlankTest 1/1 and interruptions 40/40 predate this change. Retain all on the changed join.

## E review · P25.12

- f8284b3e0681bbbe5fa613a9e2bb4c4811852cf6 · ui/phone BannerOverlay.kt and MovingBannerPressTest.kt. The notice was unplaced but kept its old bounds. Returning before UP revived the held press. Observe unplacement even without motion. SDK 37 412 × 915 mdpi, real phonePage and NoticePress with a substitute card at 1×/1.3×/2×. Stale opens 3/3 → 0/3, first fresh opens 3/3. Independent isolated MovingBannerPressTest 7/8 → 8/8 with actual card and shell, substitute fixture, access and theme.
- dd13f2a1edc029dc23af1e4c29a9684336c82331 · app ChatEdgeRecipientTest.kt. On the first scrolled Chats checkpoint at 2×, tap the current upper row. Check focus, both read maps, scroll and commits at DOWN, destination and focus after UP. Substitute driver and Compose list passed 3 visible / 27 touch and 100 / 100, wrong route caught. No joined recipient claim.
- D · Reconstructed [notice 56](../questions/E.md#d-and-c--joined-260-touch-measurements) with synthetic reverse rows and real ControlAction. At y184, x51/206/361 hit placed 4/4/neither. Unplaced 5 refused six saved and current actions while away and six on return. Fresh and stable actions 6/6. Passive short 2/2 remains.
- E run :ui:phone:testDebugUnitTest for MovingBannerPressTest, BannerAccessibilityTest and ThreadNoticeSpaceTest. Run :app:testDebugUnitTest for ChatEdgeRecipientTest and all three A11yAuditTest methods plus the above recreation and interruption cases. Local ktlint 5/5. Joined lint and detekt pending.
- [ce0e1272](https://github.com/abhishekpushp07-debug/eyes/actions/runs/52146242118) retains 16/24/18 short across 118 observations each. Aggregate output omits individual target, targetContext and targetWindow joins. E preserve those privately by scale, observation, root and node for C/D, including actual inset and viewport. Keep all 48 dp checks. No inference that the banner caused these failures.

P17.06 needs selected release sizeReport and nested font inventory. No repeated QA archive, gate, device or ledger claim.
