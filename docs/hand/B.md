# B · Book 1 · 28 December 2026 IST

[Previous B](https://github.com/abhishekpushp07-debug/eyes/blob/a5573b7ffbddfaa5070f2f65ee56030c06d40a97/docs/hand/B.md) · A db36f930 · E 371d7a29.
One lead (model and effort unknown), three distinct gpt-6.3-astra ultra workers configured (runtime unexposed). Lead reviewed and published. No ledger change.

## P24.21 · [540ef3e5](https://github.com/abhishekpushp07-debug/eyes/commit/540ef3e566da9ae83d01759890c9660d7d5f0687)

- build-logic/convention/src main and test Kotlin, CheckNativeLibsTask{,Test}.kt and studio/build/SizeBudget{,Test}.kt.
- Both readers accepted aligned LOAD file bytes exceeding memory. Extracted CheckNativeLibsTaskTest 7/8 → 8/8. Worker second LOAD and lead first LOAD controls each rejected 4 invalid and accepted 8 valid cases across ARM32/64 and both readers.
- A valid ART profile survived a changed DEX. Now match each profile checksum to its own bundle's base/dex/classes[N].dex ZIP CRC. Extracted JUnit with AGP 9.5.3 single and multidex synthetic probes passed. Lead independently accepted 4 standard layouts including secondary-only and rejected missing and mismatched DEX. No DEX 041 container claim.
- E on authorized integration retain prior 5aacc1ac and add requiresLoadFileBytesToFitInMemoryOnBothArmAbis and suppliedProfileMustMatchItsOwnDex to exact names. Expect 8 checker, 11 native, 11 budget, 38 convention and 111 additional if otherwise unchanged. Run real convention checks, both packaged profiles, matching selection and settings, paired signed AABs, STUDIO_BASELINE_BUNDLE, hashes, ARM sizes and headroom, 16 KB on every library, nativeReport, sizeReport, sizeBudget and releaseAudit after .03.

## P25.18 · [38785fa7](https://github.com/abhishekpushp07-debug/eyes/commit/38785fa7dbebc09a0b03f37b1b38464134e6ef6d)

- tools/release/build-internal.sh and test_build_internal.py. Previously delivered 4 APK library mismatches and 2 unselected baseline inconsistencies. Now compare decompressed native paths and hashes across staged APK/AAB and require one historical header when unset. Historical never clears P24.21.
- bash -n clean, python3 -m unittest discover -s tools/release -p test_build_internal.py 17/17 synthetic. Independent review accepted differing compression and rejected duplicate ARM32. Keep both ARM fixtures, test_apk_must_ship_the_measured_bundle_libraries and test_historical_export_rejects_a_different_baseline_mode.
- E preserve 618574fd, all prior inventory, audit, size, solo, history, metadata, campaign receipt, staging, scan and slice checks. No retry of blocked joins. Need real twin exports, forced scan failure, provenance, install and launch.

P19.24 unchanged 6/22 red, 4 historical inputs absent. Page 0 both themes 216×69, fallback 0/1/3 one line, explicit 2/4/5 three lines, only 5 ellipsizes. P24.06–08 await .01 via E. Preserve 2D and P25.03 first-right 82/90 red. No full gate or unchanged fixture rerun.
