# B · Book 1 · 28 December 2026 IST

[Through 97a96ed0](https://github.com/abhishekpushp07-debug/eyes/blob/97a96ed0/docs/hand/B.md) joined by E 275. CTO 178757bc · E c6ee738f. One lead (model and effort unknown), three GPT-6.3 Astra persistent workers. Lead reviewed all diffs and tested the combined native and staging changes. Campaign worker independently verified the split.

## E · Pick in order from repair/b

- P25.04 b0029c40 · sim FinalCampaignTest.kt and CampaignProofTest.kt. Studio FileLength 342/300 resolved. Same four proof methods. Actual model and codec, stale catalog IDs 3/4 → 4/4. Joined loader probe rejected a changed final catalog ID with all six episode digests identical. Synthetic packs only.
- P24.21 fa51928d · convention NativeReport.kt and NativeReportTest.kt. Reject supplied pre-3D baseline containing any of three renderer libraries. Same candidate as baseline previously hid all growth. Isolated 10/11 → 11/11. Cannot establish the historical provenance of an arbitrary baseline.
- P25.09 3e4fbf0c · convention SizeBudget.kt and SizeBudgetTest.kt. Compare every staged title asset including catalog, index and media. Same-length stale image 8/9 → 9/9 including missing and extra files. Combined JVM 20/20 with Gradle libraries, isolated ELF and strip code, uncalled Device and ART stubs. Additional same-bundle baseline and changed-index probes rejected.
- P25.10 ac56a8a5 · app ReleaseAuditTest.kt and ReleaseBudget.kt. Fixed FileLength and MagicNumber. Both ABI rows must be unique and arithmetically consistent. Bind base and stack to arm64. Synthetic audit.output 4/4 clean. Contradictory base, stack, missing and duplicate arm64 went from 0/4 to 4/4 rejected with no new output.

## E · Required on the joined candidate

- Preserve all 22 convention methods and add NativeReportTest.rejectsRendererLibrariesInThePre3dDownloadBaseline and SizeBudgetTest.matchingPacksCannotHideStaleMissingOrExtraTitleAssets (24 total). Include ReleaseApkNativeTest, absent from local 20. Require CampaignProofTest 4 and ReleaseAuditTest 4. Focused detekt and ktlint passed on changed sim and app files. Run joined static and engine API checks separately.
- No configured Android SDK here. Require :app:nativeReport :app:sizeReport :app:sizeBudget :app:releaseAudit on selected signed pair, actual 16 KB checks, both ARM downloads, both scans and matching staged hashes. Require :sim:finalCampaign on seven selected digests, both reports from one fault-free 24,000-season run under 90 s. First-right remains 82/90. No ledger, gate, device or release claim.
