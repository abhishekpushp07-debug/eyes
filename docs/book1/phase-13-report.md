# Phase 13 verification · blocked

## Local Android checks

These results come from the private draft with the proposed 59-type engine API. The published branch is still waiting for P11.25 and the design kit. The draft includes a library and a solo launcher. A dedicated debug installation is required for the phone tests.

| Behavior | Test | Passed / run |
| --- | --- | --- |
| Manifest and launch configuration | `ManifestTest` | 1/1 |
| Lazy startup and catalog access | `AppGraphTest` | 2/2 |
| Startup dispatcher order and readiness | `StartupTest` | 1/1 |
| First composition and storage access | `StartupFrameTest` | 1/1 |
| Root transitions | `RootStateTest` | 2/2 |
| Missing and incompatible packs | `TitleBootTest` | 3/3 |
| Mid-episode save restore | `InstalledBootTimingTest` | 1/1 with a median of 72.801 ms over 9 opens after 26 inputs |
| Session changes and cancellation | `SessionHolderTest` | 3/3 |
| Startup with real packs | `InstalledPlaybackTest` | 1/1 |
| Settings during playback | `SessionSettingsTest` | 1/1 |
| Debug player and checkpoints | `DebugAdapterTest` | 4/4 |
| Crash guard | `CrashGuardTest` | 3/3 |
| Redaction in the debug view | `RecoveryDetailsTest` | 1/1 |
| Resize and rotation | `WindowPolicyTest` | 1/1 |
| Keep-awake and device facts | `SystemHooksTest` | 2/2 |
| Link validation | `LinksTest` | 2/2 |
| Hub, title, return, links and recreation | `BootFlowTest` | 6/6 |

The JVM boot target is under 120 ms. An earlier isolated run before the engine API reduction measured 99.575 ms across nine opens following two warmups at a 26-input save point. Only the integrated draft's measurement is shown in the table. Neither measurement represents device startup.

With the outgoing writer held open, the first loading screen appeared before either file-space factory ran. After release, settings opened once and at least one title directory opened, all off the main looper. These counters cover those two factory calls. The activity also kept StrictMode active.

All 46 distinct app tests have passing results across the app run and focused checks. The five app reference images matched. The Compose compiler reported 26 of 26 app functions and 23 of 23 hub functions as skippable, with zero unstable parameters.

## Packaging and size

The placeholder application ID and icon tripped both release checks in the original configuration. The shipping identity is still pending.

A dedicated packaging check used a temporary application ID, test icon and one-use signer. The package contained no playable title assets. Bundletool targeted Android 35, 420 dpi and English.

| Architecture | Total download in bytes | Base without titles in bytes |
| --- | ---: | ---: |
| ARM64 | 1,166,522 | 1,157,934 |
| ARMv7 | 1,166,268 | 1,157,680 |

The signed APK measured 1,284,030 bytes. Its certificate and identity were verified. The scanner accepted the clean package and rejected an unrequested development fixture in a second package. Shrinking retained the save validation path and left zero debug or gallery classes. Six scanner and five size tests passed. The test signer and package outputs were removed afterward. The 15 MB base limit is met on this configuration. The eventual media and 3D budgets still need measurements with their production inputs.

The independent solo debug APK measured 11,086,690 bytes. Its only activity was the launcher. It contained four sample payload files and one catalog, with no hub classes. The earlier solo run passed 8/8 tests and reported 29 skippable Compose functions with zero unstable parameters. Android debug lint reported 0 errors, 0 icon warnings and 6 other warnings. Two recommend version catalog aliases and one recommends a Kotlin extension. The others concern a split trace, the provider removal directive and a string used by the generated launcher shortcut. The trace closes when the coroutine yields. The merged manifest contains no provider.

## Fresh checkout

710/713 test cases passed, 1027 Gradle tasks. Failed tasks included `:ktlintCheck`, `:detekt`, `:app:testDebugUnitTest`, `:engine:test`, `:sim:test`, `:platform:generateDebugUnitTestLintModel`, `:platform:lintAnalyzeDebugUnitTest`. The app result was 7/8, the hub result was 16/16, and the engine result was 256/257.

The initial app test stopped in the lifecycle teardown of a deep-link case. Seven tests passed and one case was incomplete at that point. The test now restores the original launch intent before AndroidX matches the final activity event. The first affected check cleared both Gradle asset dependencies, the three crash guard cases and all 763 Kotlin files under ktlint and Detekt. It exposed a dispatcher type mismatch in the app. The corrected debug worker keeps the title's cancellation job and runs the inspector off the main thread.

The next app run passed 43 of 45 cases. Two tests inherited the previous activity’s thread policy on the shared Robolectric scheduler. Restoring the original policy after the activity closed kept StrictMode active during startup. All 9 affected tests then passed, including the two failures. An additional first-frame test then passed alongside the original startup test. The scoped style checks passed on the final edits. The latest results across runs cover 749 of 751 distinct test cases, with no skips. The full gate remains blocked.

The same clean checkout passed the three API comparisons. The kit, hub, phone and test kit passed all 45 tests, with 187 matching images. The compiler passed 176/176. All six packs met the JVM limit, with 12.204 ms for Episode 1 against a 15 ms budget. The ledger check covered 299 existing rows. The 24,000-play benchmark took 20.833 seconds. Both 400-season simulations finished with zero faults, soft locks, rule failures or invariant violations.

Two assertions still fail.

- P09.25 measured 665,161 ms at NORMAL against the 840,000 ms minimum. The longest gap of 11,790 ms covered active composition. All 500 focus runs retained order and final state. The timing contract reserves tuning for P25.23.
- The simulator passed 74/75. The 400-season digest differs from the committed reference on both available Linux JDKs, including the public-source control with these inputs. The original episode binding is missing from the package. A local reconstruction reproduces the opening timeline and durations, but its provenance is unverified. Compare the original input set and per-seed results before attributing the difference. The published digest and budgets are unchanged. P01.16 and the first green hosted matrix remain outstanding.

## Pending device work

| Evidence | Floor | Reference | Samples |
| --- | ---: | ---: | ---: |
| Cold launch to the hub | 700 ms | 400 ms | 0 of 10 |
| Mini title ready | 900 ms | 500 ms | 0 of 10 |

Run the draft cold-start script on a dedicated benchmark installation. Record both medians, the model and Android version. If a median exceeds its floor by more than 20%, record the three largest startup trace sections before tuning. The script's seven host checks cover command handling and aggregation only.

The debug installation still needs a launch check, ten launches under StrictMode, the launcher gallery shortcut, a review of both visual profiles and a complete scripted mini playthrough. The storage tests need a private-directory check, backup and restore, and 20 restarts. The physical results are pending-device.

## Checkout compatibility

This checkpoint stores public assets directly in Git. All six former LFS
patterns now disable filtering. A plain Git checkout still needs the local
input package for content checks. Keep the private data outside GitHub.
