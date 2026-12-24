# Phase 13 · Studio hub and startup

## Edition 9 verification

The library controller now belongs to the root host. The default app compiles its library from `src/main/hub`. Single-title builds omit that directory and the hub module. An independent compilation of the single-title sources produced 186 classes without hub references.

All five activity walks passed. A malformed episode returned to the same library, where tapping Try again opened the repaired pack. After a story fault, Go back one step restored the unsent message. Recovery from the backup showed its notice once. Three root tests also checked that closing the failed session releases it and that a repaired slot reopens without the notice. Six separate mutations broke these checks and restoration passed.

The six failure images moved from the hub module into app tests. They exercise the production components, including their mappings from boot failures and session notices. All six matched the existing references byte for byte. The watcher found no clipped or obscured text. These are component captures. The activity walks cover the surrounding screen and actions.

The first gate found an unstable input on the boot card and a ledger entry still looking for the pictures under the hub. The card now keeps its hint by title ID and message. The P13.14 index requires all three app suites, `ProblemsShotsTest`, `BootFlowTest` and `RootRecoveryTest`. The same six images and all nine checks passed. All 18 app composables are skippable with zero unstable parameters.

The corrected local gate passed in 3m 18s. The XML results contain 833 distinct tests including eight timed checks. The ledger verified 325 rows. Simulation completed 400 runs per title without a fault, soft lock, invariant violation or failed rule. All files assigned in repair 39 are accounted for. The B-only scan lists three shared kit files whose callers must be confirmed in the joined app. See [B's open questions](../questions/B.md).

[The first hosted attempt](https://github.com/abhishekpushp07-debug/eyes/actions/runs/51672047945) stopped in 7 seconds. Ubuntu 26.04 could not locate `sdkmanager`. The gate now requests Ubuntu 24.04 and calls the SDK manager by its full path. Both supported SDK locations passed a shell check. Restoring the old command reproduced exit 127.

The corrected hosted check on [`gate/b` on `1a2d73ae`](https://github.com/abhishekpushp07-debug/eyes/actions/runs/51672422477) passed in 14 min 41 s including the release library scan. This closes P01.16. The nine phone checks in Phases 8–13 still require a device.

## Original Phase 13 measurements

The reviewed app opens the library with both installed titles. The mini flow enters the locked phone, returns to Continue, and reconstructs a separate reader after restoring the saved title ID.

All 32 app checks passed on the merged branch. Combined with the focused hub, plugin and platform checks, 50 distinct checks passed across 29 suites. All 32 screenshots matched the reviewed references. The expanding cover was the one new recording. The integrated phase gate passed in 3m 15s after naming three expected read counts in the controller test. The 325 ledger entries verified. The earlier integration failures and retests remain in this report’s history at `17197c6f`.

| Check | Result |
| --- | --- |
| First composition | Zero main-dispatcher file calls |
| Application manifest | One exported activity, zero permissions, providers, receivers or services |
| Catalog | Two titles available on a fresh installation |
| BootFlowTest | Four walks passed, including backup acknowledgement and retry after a story fault |
| WindowPolicyTest | Same activity, route and session at 412 × 915, 840 × 900 and 412 × 915 dp |
| Auto-send | Setting reached the running director within one 16 ms frame |
| Android lint | Zero errors, zero icon findings, 5 other warnings, 2 hints |
| Debug APK | 11,270,842 bytes |
| Solo mini debug APK | 11,050,280 bytes, one title, 16,184 class definitions, zero hub classes |
| App and hub images | Five app and 27 hub images, 640,489 bytes in total |

### Evidence by pocket

Bold filenames identify this Phase 13 pass. The other files already implemented the feature at `17197c6f`. The Phase 10 cache and save changes are recorded separately. Shared tests appear beside each relevant pocket and count once in the totals.

| Pocket | Implementation and checks | Acceptance evidence |
| --- | --- | --- |
| P13.01 | `AndroidManifest.xml`, `StudioActivity.kt`, `BundledCatalogTest.kt` | 2/2 checks, 1 exported launcher, 0 permissions. Phone installation pending. |
| P13.02 | `AppGraph.kt`, `AppGraphTest.kt` | 1/1 passed, 0 reads during construction, 1 catalog instance. |
| P13.03 | `DeferredStartup.kt`, `StrictModeSetup.kt`, `StartupTest.kt` | 1/1 passed, 0 first-frame file calls. Phone launches 0/10. |
| P13.04 | `AppPlugin.kt`, `SurfacePlugin.kt`, `Plugins.kt` | 2/2 passed. Rejected 1 duplicate, used 1 fallback and omitted 1 unknown app. |
| P13.05 | `PluginWiring.kt`, `PluginWiringTest.kt` | 1/1 passed across 3 sources, 6 apps, 2 surfaces and 5 pending kinds. No omissions. |
| P13.06 | `RootState.kt`, **`RootHost.kt`**, `RootHostRestoreTest.kt` | 3/3 passed across 3 states and 4 events, including process restoration. |
| P13.07 | `HubScreen.kt`, `HubShotsTest.kt` | 2/2 passed, 10/10 images matched across 2 themes and 0, 2 or 6 titles. |
| P13.08 | `TitleScreen.kt`, `HubBridge.kt`, `TitleShotsTest.kt` | 3/3 passed, 5/5 images matched for 3 progress views and 2 confirmations. |
| P13.09 | **`HubController.kt`**, **`HubControllerTest.kt`** | 4/4 passed. Two taps opened one title. A queued return waited for a concurrent write and its own fresh read. |
| P13.10 | **`TitleBoot.kt`**, **`TitleBootTest.kt`**, `SavedBootBudgetTest.kt` | 7/7 passed on the merged code. Median 98.635823 ms over 9 reads, limit 120 ms. |
| P13.11 | `SessionHolder.kt`, `SessionHolderTest.kt`, `RootHostRestoreTest.kt` | 5/5 passed, 1 live reader and a 500 ms stop budget. |
| P13.12 | `SettingsScreen.kt`, `HubBridge.kt`, `SettingsSessionTest.kt` | 2/2 passed, 4/4 images matched. Auto-send updated within 1 frame of 16 ms. |
| P13.13 | `DebugMenu.kt`, `DebugIntents.kt`, `Robot.kt`, `DebugRobotTest.kt` | 1/1 passed, 0 debug or gallery classes among 2,977 release definitions. Phone autoplay runs 0. |
| P13.14 | `Problems.kt`, **`RootScreen.kt`**, **`TitleUpdate.kt`**, **`SessionRecoveryTest.kt`** | 6/6 images matched, 3/3 engine checks and 2/2 new recovery walks passed. Additional files below. |
| P13.15 | `CrashGuard.kt`, `Recovery.kt`, `CrashGuardTest.kt` | 4/4 passed. Two quick crashes enabled safe mode, with 0 story text leaks. |
| P13.16 | `WindowPolicy.kt`, **`ActivityFrames.kt`**, `WindowPolicyTest.kt` | 1/1 passed, 2 resizes and 0 activity, session or route replacements. |
| P13.17 | `SystemHooks.kt`, `ScreenWake.kt`, `SystemHooksTest.kt` | 2/2 passed. Repeated idle updates preserved the 120,000 ms cutoff. |
| P13.18 | `Links.kt`, `LinksTest.kt` | 2/2 passed, 17 malformed links rejected. |
| P13.19 | `ic_launcher.xml` for API 26 and 33, `strings.xml`, `CheckIdentityTask.kt` | 0 icon findings, 5 other warnings. The release guard rejected the placeholder. |
| P13.20 | `app/build.gradle.kts`, `SoloRoot.kt`, `SoloRootTest.kt` | 1/1 passed, 1 title, 16,184 class definitions and 0 hub classes. |
| P13.21 | `app/proguard-rules.pro`, `CheckReleaseContentsTask.kt` | A signed test APK of 1,298,563 bytes passed. One build containing 3 unrequested fixture packs was rejected. |
| P13.22 | `SizeReportTask.kt`, `SizeReportTaskTest.kt`, **`docs/size-budget.md`** | 3/3 passed. Base download of 1,187,519 bytes on arm64 and 1,187,253 on v7a. |
| P13.23 | **`BootFlowTest.kt`**, `HubFlowShotsTest.kt` | 4/4 walks passed, 5/5 images matched across 2 titles. |
| P13.24 | **`HubMotion.kt`**, **`RootScreen.kt`**, **`Library.kt`**, `HubMotionShotsTest.kt` | 2/2 strips, 6 samples. Expanded reference updated and reviewed. Both launch modes and the return movement passed the live-frame review. |
| P13.25 | `tools/device/cold-start.sh`, **`docs/book1/phase-13-report.md`** | 32/32 app checks, 18/18 other focused checks, 32/32 images and 20 offline script checks passed. Phone samples 0/20. |

P13.14 also changed **`Library.kt`** and **`SessionProblems.kt`** in both the hub and solo source sets. Backup handling changed in **`AtomicStore.kt`**, **`Loader.kt`** and **`UpdatePolicy.kt`**. Retry handling changed in **`Intent.kt`**, **`SessionActor.kt`**, **`SessionPublication.kt`**, **`SessionState.kt`**, **`RevealLoop.kt`** and **`SendPlayback.kt`**. The lead regenerated **`engine/api/engine.api`**. **`ADR-0021-session-recovery.md`** records the contract.

### Boot and recovery

The first median JVM boot was 91.235111 ms. The broad run recorded 151.665284 ms during parallel build work. This timing was the sole failure among 32 app checks. A serial retest measured 41.686024 ms. The integrated app after the motion fixes measured **98.635823 ms** across nine reads after three warm-ups. The limit is 120 ms. The saved title was at operation 146 of 253 after 26 inputs. Each read checked the restored world hash and accepted input count.

In the first pass, Robolectric ran real APK reads on the virtual main looper. StrictMode detected a disk write while Android prepared its file directory. The test graph now sends those reads to an IO worker. The production policy and test deadlines remain unchanged. Android lint and unit test asset merging now both depend on the test pack generator.

An independent run on the combined changes passed all 14 tests across BootFlowTest, TitleBootTest, WindowPolicyTest and SessionRecoveryTest. These overlap the focused checks above.

The focused engine run passed 28 checks in 11 suites. The recovery checks cover a missing or damaged save, an already completed episode and a failed automatic send. Both restored backups remain readable after closing and reopening. A failed action leaves the last accepted world and journal untouched. The player may retry or leave. The design is recorded in [ADR 0021](../decisions/ADR-0021-session-recovery.md).

### Compose review

The Phase 13 review used the Jetpack Compose performance checklist across the hub, solo and title host. The compiler report counted 12 skippable hub composables out of 12, with zero unstable parameters. The library grid supplies keys and content types for each item. It reads shared state above the cards. The cover caches drawing geometry and reads moving values while drawing. The single cover anchor stores a plain coordinates reference and reads the bounds on tap, avoiding a layout feedback loop. The recovery host observes just the notice and fault for presentation. No legacy composed modifier was found.

The checklist covers state, measurement, lazy layout, animation, effects, graphics and custom modifiers. Phone startup and frame times remain unmeasured. Check cover movement and scroll smoothness on a benchmark device before changing the anchor.

### Joined player check

The checker launched the real debug activity against the two bundled titles in a private test copy. All seven walks passed, including three extra probes for a physical-style hold, cancellation and tap, and round trips with normal and persisted reduced motion. The watcher reviewed the 32 reference images and all 138 final frames, including 106 that matched the preceding review byte for byte. Phone haptics remain unmeasured.

Frame capture on the test host exposed a 128 ms delay in a scrolling grid, an abrupt switch to another screen during launch and a stale shelf before Continue. The corrected press was already visible at the first sample. The selected page stays behind the moving cover. At 192 ms the initial was fading. At 224 ms it had gone before the phone text appeared. No old text returned. The reduced transition settled by 128 ms. The first returning shelf showed Continue in both runs. Only the normal progress bar animated.

Three deliberate regressions in private copies were detected. The old grid press left its first frame unchanged. Clearing the selected page before boot lost the title ID. Routing Retry to Leave prevented the return to the unsent message.

### Packaging

On the ordinary branch, `:app:bundleRelease` stopped at “replace the placeholder icon”. The private packaging check used the code at `7ed961e0`, a test name, application ID and vector icon, and a disposable key. The shipping identity, artwork and signing settings remain unchanged. No builds or key material were published.

The release content check accepted the signed APK of 1,298,563 bytes. The signed bundle measured 3,348,048 bytes. APK Analyzer read the R8 mapping. The single 2,271,548-byte DEX contained 2,977 class definitions and zero debug or gallery classes. The negative trial added three unrequested release-mode mini packs to a separate 1,305,526-byte signed APK. The task rejected it for an unrequested fixture. Both APK signatures and the bundle signature verified. The rejected APK measured 6,963 bytes more. All original ZIP entries retained the same contents.

Bundletool measured title-free downloads for API 35, 420 dpi, en-US. Base and total were 1,187,519 bytes on arm64 and 1,187,253 on v7a. Both tables listed the ten largest files. The arm64 budget is 15 MB with 6.5 MB reserved within it for 3D. Earlier trial results remain in Git history. The solo debug robot reached the locked phone directly with one title, then exited on Back.

## Device measurements

The host script passed Bash syntax validation and 20 offline assertions. These cover launch counts, medians, cache handling and stale or wrong-process log records. They supply no device timings.

| Measurement | Floor target, ms | Reference target, ms | Median of 10, ms |
| --- | --- | --- | --- |
| Cold start to hub | 700 | 400 | Pending device |
| Cold start to mini ready | 900 | 500 | Pending device |

Run `tools/device/cold-start.sh` on a benchmark phone. The mini timer includes cold process startup through the title-ready log. Treat the title-open targets as references for this broader timing.

Pending device checks include installing and opening the debug hub, checking ten launches for StrictMode violations and confirming debug autoplay reaches the end.
