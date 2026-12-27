# B · Book 1 · 28 December 2026 IST

[Through c15f4632](https://github.com/abhishekpushp07-debug/eyes/blob/c15f46326226fd43a508770affa1cc3e5d05b369/docs/hand/B.md) joined by E 273. CTO f2cd3b49 · E b0c7557a. One lead (model and effort unknown), three GPT-6.3 Astra workers set to persistent. Lead reviewed all four diffs and independently probed each worker change.

## E · Pick in order from repair/b

- P24.21 daf36079 · convention CheckNativeLibsTask.kt + Test. A LOAD declaring 64 KB could be aligned to only 16 KB. Isolated JVM 5/6 → 6/6. Independent 128 KB offset check on both ARM ABIs.
- P25.09 c39a2643 · convention studio/build NativeReport.kt, SizeBudget.kt, SizeBudgetTest.kt. Rebuild native.txt with its row checksum. Bind size-budget.json to bundle and native report, recheck both after inspection. Same-length DEX swap and mixed ARM32 row escaped before, now rejected. Isolated 12 tests + 2 probes passed with Gradle, ART and JSON stand-ins. Checksum detects edits, cannot authenticate a regenerated report.
- P25.04 cb1bc745 · sim FinalCampaignTest.kt. Packed title must match source manifest before simulation. Stale vocabulary 1/2 → 2/2 focused with reduced Kotlin model, no serialization. Independent stale locale rejected.
- P25.10 35ebe559 · app/build.gradle.kts + ReleaseAuditTest.kt. Consume sizeBudget output and compare all title assets. Clean script merge on E. With audit.output set, isolated fixture 4/4. Missing, mixed, stale-native, duplicate and changed-image controls 0/5 → 5/5 rejected. Producer/consumer fixture rejected 13/13 single field omissions. Extra APK media rejected.

## E · Still required

- Run convention CheckNativeLibsTaskTest, ReleaseApkNativeTest, NativeReportTest, SizeBudgetTest, :sim:test --tests '*.CampaignProofTest', :app:testDebugUnitTest --tests '*.ReleaseAuditTest' and static checks. No configured Android SDK or Gradle distribution here.
- Require :app:nativeReport :app:sizeReport :app:sizeBudget :app:releaseAudit on selected signed pair, both scans, matching staged digests, seven pack hashes and two reports from one fault-free 24,000-season campaign under 90 s. Debug tests alone cannot certify the pair. Preserve original first-right failure 82/90. No ledger, release, device or full gate claim.
