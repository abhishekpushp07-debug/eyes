# Phase 13 · Studio hub and startup

**Full build gate** — Pending.

## JVM results

No verification XML was supplied for ManifestTest, AppGraphTest, StartupTest, PluginsTest, PluginWiringTest, RootStateTest, HubControllerTest, TitleBootTest, SavedBootBudgetTest, SessionHolderTest, SettingsSessionTest, DebugRobotTest, CrashGuardTest, RecoveryTest, WindowPolicyTest, SystemHooksTest, LinksTest, SoloRootTest, RootHostRestoreTest, BootFlowTest, HubShotsTest, TitleShotsTest, SettingsShotsTest, ProblemsShotsTest, HubFlowShotsTest, HubMotionShotsTest.

Mid-episode JVM boot median is pending. The target is under 120 ms.

## Visual verification

| Module | Stored images | Bytes | Verified unchanged |
| --- | --- | --- | --- |
| app | 0 | 0 | Pending |
| ui/hub | 0 | 0 | Pending |

## Build checks

| Gradle task | Outcome |
| --- | --- |
| `:checkModuleGraph` | Pending |
| `:checkGenericity` | Pending |
| `:composeReportCheck` | Pending |
| `:app:compileBenchmarkKotlin` | Pending |
| `:app:lintDebug` | Pending |
| `:app:verifyShots` | Pending |
| `:ui:hub:verifyShots` | Pending |
| `:ui:phone:verifyShots` | Pending |

## Packaging and size

| Release or solo check | Evidence |
| --- | --- |
| Placeholder icon rejected | Pending |
| Signed release and package scan | Pending |
| Unrequested mini fixture rejected | Pending |
| Solo debug APK without hub code | Pending |

| ABI | Download bytes | Base bytes without titles |
| --- | --- | --- |
| arm64-v8a | Pending | Pending |
| armeabi-v7a | Pending | Pending |

The arm64 base download budget is 15 MB, including 6.5 MB for the 3D stack.

## Device measurements

| Measurement | Floor target, ms | Reference target, ms | Median of 10, ms |
| --- | --- | --- | --- |
| Cold start to hub | 700 | 400 | Pending device |
| Cold start to mini ready | 900 | 500 | Pending device |

Run `tools/device/cold-start.sh` on a benchmark phone. Mini timing includes cold process startup. The title-open budget applies to reaching the lock screen.

Pending device checks include installing and opening the debug hub, checking ten launches for StrictMode violations and confirming debug autoplay reaches the end.
