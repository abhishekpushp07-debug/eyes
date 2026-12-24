# Save implementation and app integration

The file save-4b2d5cc.patch applies to 4b2d5cce01cb55127941808233bb1438f4b9c9c5 on studio/b-08-13. It contains 94 files across the persistence layer, platform adapters, tests, CLI tooling and documentation. A clean temporary Git index at that exact commit accepted the patch with git apply --cached --check. It preserves the published P10.21 and P10.22 pack source and cache work and the P11.24 visibility changes.

Apply in a private integration worktree at that revision with git apply --check followed by git apply --index. Review and commit there before bringing in later changes. Only source belongs in Git. Keep scripts, compiled story packs, private simulation rules and route transcripts local. Never push private inputs.

When adding the UI changes, keep both the backup declarations and the current launcher in the app manifest. Preserve the CLI dependency on the engine and the added UI module edges. Keep the new kernel problem codes, the plug-in logging code and the auto-send control. Refresh the actual public API dumps after reconciling both interfaces. Use the companion app adapters for the save-aware graph once those interfaces are available. No staged change closes an unmet prerequisite on its own.

## Verified on the rebased patch

The release API dump was rebuilt from the recovered sources. The engine API check passed and both EngineApiTest tests passed. SaveFuzzTest passed all 1,000 twin-seed comparisons. It reloaded 947 of 18,466 eligible mini blocks and 1,888 of 37,043 first-episode blocks. The targeted Gradle build took 9 minutes 18 seconds, with 32 tasks executed and 1 cache hit. These results validate the save patch at the stated base only. The combined app and the optional episode-date projection have separate review notes.
