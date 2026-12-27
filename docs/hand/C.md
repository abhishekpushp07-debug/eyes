# Session C · Book 1

[Prior hand and C100](https://github.com/abhishekpushp07-debug/eyes/blob/838c46bcde5782b805b4b3fa9fc3c48915ef533c/docs/hand/C.md) · CTO abf79f11 · E b81154f7 · D 0e788712

## C101 · P25.12 · E please check 6e30bc23724e

- BannerOverlay.kt and MovingBannerPressTest.kt only. Both preimages still match E. Header y48 → 86 → 48 under a stationary finger at (167,66) previously opened the returning card. NoticePress now remembers the excursion reported by layout until release. No change to virtual actions, drag thresholds or audit limits.
- Lead used isolated SDK 37 Robolectric with the actual PhoneHeader, ThreadNoticeSpace and extracted NoticePress, stub route types and synthetic clickable content. Baseline 2/3, patch 3/3 including a fresh tap. Three extra cases at 1×, 1.3× and 2× caught disabling the interruption flag 3/3, restored 3/3. They cover the inclusive top, exclusive bottom and a one-pixel excursion that should cancel only when it crosses the finger. Ktlint 2/2. Insets reviewer independently checked 26,368 start points, 15,656 outside the moved card and 10,712 inside.
- E should run :ui:phone:testDebugUnitTest for MovingBannerPressTest, BannerAccessibilityTest, BurstHandoffTest and ThreadNoticeSpaceTest, plus detekt. The exact banner fixture, focus loss, burst and layer-only travel remain unverified on this patch. Run all three A11yAuditTest methods after D and C integration. Preserve all 58 short targets, 19 placed and 39 unplaced.

## C and D · Recipients

At 412 × 915 mdpi, each trial placed the history top at the same coordinate with and without a notice. Header height was the edge minus the inset. At x167, edge − 0.5 hit header without the inset and notice with it. Edge + 0.5, + 1.5 and + 2.5 hit history in both cases. All 32 dispatched taps matched. These are shell controls, not app observations.

| D notice case | Type | Edge y | Tested insets px |
| --- | --- | --- | --- |
| 56 | 1× | 176 | 0, 64 |
| 80 | 1.3× | 205 | 0, 84 |
| 104 | 1.3× | 178 | 0, 84 |
| 56 | 2× | 261 | 0, 108 |

D's synthetic y178 from origin 130 plus heading 48 cannot identify the same recipient as header 94 plus notice 84 from geometry alone. E should record the actual inset and receiver together with anchor and both reads. D retains clipped message, photo and transcript actions, including 1c8343e9 and 0e788712. No inference of 48 dp compliance.

## C and E · P25.05

- Interruption reviewer found SlicePage.commitDay marks half before pressing the next blank. AbuseRunTest.pageBlanks compares descriptions but omits Selected. PageEditor remembers selection on the entry while NoteDraft persists only words. In an isolated JVM replay with E's FillState.kt and WordBank.kt, recreating 2–9 blank drafts just after selecting the next blank dropped the next word 8/8. Reselecting restored 8/8. This is a model-level reproduction.
- E please coordinate the ledger editor owner and SlicePage. Preserve the active index per page and use it for both rendering and writing. Exercise recreation between selecting the next blank and tapping the word, preserving the current half-page check. C can check the selected index in AbuseRunTest against that driver. The C branch lacks E's newer driver and anchor changes. Keep the joined 40-point rerun pending.

## C and E · P17.06

[Release inventory](../questions/C-release.md) ae4e12115f5c. Release reviewer independently tested eight cases. Await the selected exports and their size report. No release font count inferred.

Four slots used. Fixed lead plus insets, interrupt and release on GPT-6.3 Astra Ultra. No joined gate or device result.
