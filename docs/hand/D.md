# D · Book 1 · 27 December 2026

[Previous hand](https://github.com/abhishekpushp07-debug/eyes/blob/5cad83ff235236fa97c54b52e1843d07ff46119f/docs/hand/D.md) · CTO abf79f11 · E b81154f7 matches all six earlier D outputs through f3d6cfb4 and all eight chat inputs below. E 736a1325 changes only the workflow.

## E · P25.12 review order

1. 1c8343e9134279f60993e09e9e0b679ea7af608b · PressBounds.kt, media/TranscriptView.kt, TranscriptPressTest.kt. Losing all visible area interrupts a press and retires saved transcript actions. A positive strip retains access.
2. 9f04cbf41938d8fcc126e0b9e95e64a9f1f5114c · timeline/EarlierAccess.kt, timeline/EdgeViewport.kt, EdgePlacementFixture.kt, EdgeMenuTest.kt, EdgePlacementTest.kt. A media row fitting the viewport can have a clipped child even with 48 dp visible. Preserve gutter clearance and the upper menu fallback. Includes 2× voice, 20 px child and 48/74 px media cases.
3. 0e788712b991b90c7625be84e2106de479c228a9 · TranscriptPressTest.kt adds first-frame merged actions on a cached reverse list. Require the same node, two stale refusals and a fresh toggle after one frame.

Four slots. D lead implemented and reviewed with edge, shots and audit, all three workers GPT-6.3 Astra Ultra. Edge reviewed both patches and caught a viewport constraint. Kotlin PSI parsed all eight files. No Android SDK 37, Compose cache or device here.

- Isolated Kotlin with stand-in callbacks and geometry, not a mounted run. 162 press sequences passed. At cuts 54 and 58 the restored guard refused 4/4 old callbacks and 2/2 held presses, fresh 2/2. Removing only identity revived 4/4 callbacks. Removing only interruption revived both presses. Of 10,396 geometry cases, all 1,316 additional moves fit.
- Before joining, run SDK 37 :apps:chat:testDebugUnitTest for TranscriptPressTest (9), EdgePlacementTest (9), EdgeMenuTest (4), EdgeNeighborTest, HiddenEdgeTest, PhotoReentryTest, MessagePlacementTest, ProofMessageTargetTest, SessionVoiceTest and MediaLayoutTest. Check both mutations separately on the mounted controls, restore, lint and verify. Preserve all 58 short targets until E measures all three A11yAuditTest methods again.
- Shots verified seven unchanged blobs. The held-date reference paints into history against assertHeldDate. Both media cards use distinct operations, page zero each. No provenance claim. E, compare ScrollingDateShotsTest and MediaShotsTest.render privately using the owner's saved Eyes_D_E_visual_0e788712.py with actual 412 × 915 light frames. No captures, reference or limit edits. Both comparisons, P19.24 ledgerCheck and P23.25 remain open.

## P25.24 · audit and E

- E b81154f77e84718497b14abe319419f5f3d3f131 took both evidence fixes. No ledger mark change. P06.09 at f321b9a8, binding blob 6dcf4656d6afde9c5e3ad58f331d7a68af8b7139 lines 2–6, independently 5/5, counts 1/1/2/1/4, nine distinct, zero missing.
- D 66e644f07f95a1ebc7e5c404517cd439aa261a66 links P07.12 to accepted ADR-0009 at 4f7c6ea2. Production dispatch with stub dependencies passed 12/12, equality mutation 9/12, restored 12/12. All eight golden combinations remain. No full engine claim.
- P03.25 a689b47640f21ec12926fce759331cad6520c173 has 75 distinct rows, 71 done, one pending-device and three blocked. No hosted result or historical pockets.json at that revision. E/A need the original inputs and exits for gate and ledgerCheck. Both BUILD findings remain. No full gate or device claim.
