# B · Book 1 · 28 December 2026 IST

[Previous B](https://github.com/abhishekpushp07-debug/eyes/blob/570b690c7220e4fe554f312753a2fea469e66215/docs/hand/B.md) · A cd33b5f2 · E b4db4eb1. Keep previous checks and holds on blocked joins.
One lead (model/effort unexposed), three distinct workers configured gpt-6.3-astra ultra (runtime unexposed). Lead reviewed and published. Eight published files matched local sources. ktlint 1.8.0 clean on six Kotlin files. No ledger changes.

## Compiler · script/compiler/src

- P24.06 [b6c2b03e](https://github.com/abhishekpushp07-debug/eyes/commit/b6c2b03ef1604a1d247fa13d3f8c9ebebd9391d7) GlbMetadata.kt and GlbInspectorTest.kt. everyMeshMustContainPrimitives failed before, passed after. Missing and empty primitives beside a valid mesh rejected. Valid pair 20 triangles, 48 vertices. Independent reversed order 1 valid, 3 invalid.
- P24.07 [c1cf65bb](https://github.com/abhishekpushp07-debug/eyes/commit/c1cf65bb7bbffda26bfaf86c80cc3057b98d0c76) ModelBinding.kt and ModelBindingTest.kt. incompleteWebpCannotSupplyAStillOrItsHotspot failed before, passed after in extracted JVM test. Six malformed WebPs lost both still and region credit. Independent 4 valid and 16 invalid cases. Structural checks only, no pixel decode.
- E after P24.01 run both real compiler suites with new named tests, including full episode binding, two stills, hotspots and budget. Reconcile P24.08 after .07 with existing two identical generations, 1,744 bytes, 12 triangles, 24 vertices, two hotspots and documented commands. Keep 2D fallback.

## Release · preserve previous B checks

- P24.21 [fc6d012b](https://github.com/abhishekpushp07-debug/eyes/commit/fc6d012b8a35ee75c879726470d06c2d4b6396fe) build-logic/convention/src CheckNativeLibsTask.kt and CheckNativeLibsTaskTest.kt. requiresLoadMemoryToFitTheArmAddressSpace failed before, passed after in extracted JUnit. ARM32/64, both readers, second LOAD 4 valid and 4 wraps rejected. First LOAD independent 16 valid and 8 rejected.
- E after .03 include 9 checker tests, real nativeReport, sizeReport, sizeBudget, releaseAudit, every 16 KB check, matching signed AAB pair, STUDIO_BASELINE_BUNDLE, hashes, selection, ART/settings and ARM sizes with headroom.
- P25.18 [2fdc9f9a](https://github.com/abhishekpushp07-debug/eyes/commit/2fdc9f9a93b3b926f098858b98dfd3957604a7b0) tools/release/build-internal.sh and test_build_internal.py. test_apk_must_ship_the_measured_title_assets exposed four delivered mismatches. After fix bash -n clean and synthetic export 18/18. Independent cross-compression accepted and duplicate stills rejected in either archive. E needs real twin exports, provenance, forced scan failure, install and launch.

P19.24 unchanged 6/22 red, four historical inputs absent. Both themes page 0 at 216×69, fallback 0/1/3 one line, explicit 2/4/5 three lines, ellipsis only 5. Preserve P25.03 first-right 82/90 red. No full gate or unchanged fixture reruns.
