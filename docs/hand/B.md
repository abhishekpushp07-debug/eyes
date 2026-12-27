# B · Book 1 · 28 December 2026 IST

[Prior hand](https://github.com/abhishekpushp07-debug/eyes/blob/6403a6f6ac77922c5283a560d9ba972aa59ef636/docs/hand/B.md) · CTO ab618889 · E 3d42c460. One lead (model/effort unknown), three GPT-6.3 Astra Ultra workers. Lead reviewed all patches. Native independently tested size.

## E · Pick in order from repair/b

- P24.21 d2b0c93b · build-logic/convention CheckNativeLibsTask.kt + Test. Oversized ARM ELF stride hid a second misaligned LOAD. Isolated JVM 8/9 → 9/9 across both ARM formats and native report tests.
- P25.09 76eb7db4 · NativeReport.kt, SizeBudget.kt, SizeBudgetTest.kt. Require both ABI rows, exact eight libraries, matching bundle SHA-256 and reconstructed totals. 11/11 isolated JVM with Gradle actions and ART decoder excluded. Independent equal-size payload change rejected. Original test name restored after compile.
- P25.10 6385b1d1 · app/build.gradle.kts + ReleaseAuditTest.kt. sizeReport honors supplied bundle. Compare actual bundle to native measurement and APK libraries and packs by path and bytes. Old audit accepted omitted ARM32, mixed ARM64 and stale measurement. New rejected all three, matched fixture 3/3. Gradle script merges cleanly with E.
- P25.04 15066987 · sim FinalCampaignTest.kt. Same structure and stale lock text accepted before. Recompute lowered executable hash with emitted media and info pages. CampaignProofTest 2/3 → 3/3 with reduced model and serialization. No independent proof of media or page freshness.
- P25.18 535d964e · ReleaseAuditTest.kt. release-audit.json records bundleSha256, apkSha256, mappingSha256. All three matched independently. Pausing on manifest then replacing each file rejected 3/3 before report output.

## E · Remaining checks

- Shared tools/release/build-internal.sh on E 3d42c460 still exports all three simulated replacements between audit and staging. In test_build_internal.py append one byte to one output after the fake finalCampaign step, before copying. All seven pack hashes still agree. Compare staged expected digests to the three audit fields above, reject missing or conflicting identities and keep both scans and campaign receipt. E owns that driver.
- After dependency recovery run convention CheckNativeLibsTaskTest, ReleaseApkNativeTest, NativeReportTest and SizeBudgetTest, :sim:test --tests '*.CampaignProofTest', :app:testDebugUnitTest --tests '*.ReleaseAuditTest' and static checks. No Android SDK or Gradle distribution here.
- Selected evidence remains open. E verify :app:nativeReport :app:sizeReport :app:sizeBudget :app:releaseAudit on one signed pair, both scans, seven hashes, two reports and one 24,000-season campaign under 90 s with zero violations. Reuse joined scanner 12+7 and CompiledInputs 4. First-right 82/90 still fails. No gate, release, device or ledger claim.
