# Session A app adapter

Use a private integration worktree with the Phase 13.25 app and the persistence changes described in [the save integration guide](../save-patch-guide.md). Preserve both the save-aware `Loader` and `TitleSession.setAutoSend` when reconciling engine changes. This overlay contains no engine files.

Copy the contents of `app/` and `platform/` here over the matching project directories, keeping unrelated files. The sole platform change exposes `SettingsStore.open(FileSpace, CoroutineContext)` to the app tests. The hub bridge belongs in `app/src/hub`. Keep the existing hub and solo libraries, activity, first-frame deferral, motion host and root screen. Only the debug probe reads the active save for diagnostics. A completed episode has no active journal to inspect.

Reconcile the public API dumps and run `./gradlew :app:testDebugUnitTest` with both installed packs. Review the saved midpoint median from `SavedBootBudgetTest`, the startup and holder tests and the restored activity flow. Run `./gradlew -Pstudio.solo=mini :app:assembleDebug` separately. The overlay has had a source review only. Its combined build and timing results remain unverified.
