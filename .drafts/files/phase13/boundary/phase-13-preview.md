# Phase 13 · Studio hub and startup

**Full build gate** — Pending.

This report separates the hub test run, the restored-save integration and the signed release trial. A passing individual task does not establish that its surrounding build passed.

## JVM results

The hub test run passed 39 of 39 checks in 26 suites. Failures or errors 0. Skipped 0.

| Test suite | Passed | Run | Failures or errors | Skipped |
| --- | --- | --- | --- | --- |
| ManifestTest | 1 | 1 | 0 | 0 |
| AppGraphTest | 1 | 1 | 0 | 0 |
| StartupTest | 1 | 1 | 0 | 0 |
| PluginsTest | 2 | 2 | 0 | 0 |
| PluginWiringTest | 1 | 1 | 0 | 0 |
| RootStateTest | 1 | 1 | 0 | 0 |
| HubControllerTest | 3 | 3 | 0 | 0 |
| TitleBootTest | 3 | 3 | 0 | 0 |
| UnavailableLibraryTest | 1 | 1 | 0 | 0 |
| SessionHolderTest | 2 | 2 | 0 | 0 |
| SettingsSessionTest | 1 | 1 | 0 | 0 |
| DebugRobotTest | 1 | 1 | 0 | 0 |
| CrashGuardTest | 3 | 3 | 0 | 0 |
| RecoveryTest | 1 | 1 | 0 | 0 |
| WindowPolicyTest | 1 | 1 | 0 | 0 |
| SystemHooksTest | 2 | 2 | 0 | 0 |
| LinksTest | 2 | 2 | 0 | 0 |
| SoloRootTest | 1 | 1 | 0 | 0 |
| RootHostRestoreTest | 1 | 1 | 0 | 0 |
| BootFlowTest | 2 | 2 | 0 | 0 |
| HubShotsTest | 2 | 2 | 0 | 0 |
| TitleShotsTest | 2 | 2 | 0 | 0 |
| SettingsShotsTest | 1 | 1 | 0 | 0 |
| ProblemsShotsTest | 1 | 1 | 0 | 0 |
| HubFlowShotsTest | 1 | 1 | 0 | 0 |
| HubMotionShotsTest | 1 | 1 | 0 | 0 |

The first hub composition completed with zero file-space calls on the main dispatcher.

Both Robolectric walks passed, including activity restoration with a new reader.

## Save integration

The separate save integration passed 24/24 tests across 10 suites. Its activity and boot checks repeat some of the hub coverage and are counted separately.

| Restored-save suite | Passed |
| --- | --- |
| AppGraphTest | 1 |
| BootFlowTest | 2 |
| ManifestTest | 1 |
| SessionHolderTest | 3 |
| StartupTest | 1 |
| TitleBootTest | 3 |
| AutosaveTest | 2 |
| InputDurabilityTest | 5 |
| TitleSessionTest | 5 |
| SaveFuzzTest | 1 |

The midpoint run under load failed the JVM boot budget of under 120 ms. The median was 137.727910 ms across 9 reads. The save was at operation 146 of 253 after 26 accepted inputs.

## Visual verification

| Module | Stored images | Bytes | Verified unchanged |
| --- | --- | --- | --- |
| app | 5 | 62419 | 5 |
| ui/hub | 27 | 583137 | 27 |

## Build checks

| Gradle task | Outcome |
| --- | --- |
| `:checkModuleGraph` | Passed |
| `:checkGenericity` | Passed |
| `:composeReportCheck` | Passed |
| `:app:compileBenchmarkKotlin` | Passed |
| `:app:assembleDebug` | Passed |
| `:app:lintDebug` | Passed |
| `:app:verifyShots` | Passed |
| `:ui:hub:verifyShots` | Passed |

Debug Android lint reported 0 errors, 6 warnings and 2 hints. Icon-specific detectors reported 0 issues.

Two resource warnings concern the redundant API 26 qualifier and the intentionally unused placeholder marker that the release identity check reads.

The generated app graph has 22 direct dependencies. Hub module present — yes.

## Packaging and size

Two manifest warnings came from the earlier debug host. The provider entry removes inherited providers, and the packaged release manifest contains none. The release trial includes the selective backup agent, legacy backup rules and Android 12+ cloud and device-transfer rules.

| Release or solo check | Evidence |
| --- | --- |
| Placeholder icon rejected | Verified |
| Signed release and package scan | Verified |
| Unrequested fixture rejected | Verified |
| Solo debug APK without hub code | Verified |

The solo debug APK measured 10,852,091 bytes. Its only title was mini. APK Analyzer identified 15,883 defined classes and zero hub classes. SoloRootTest passed.

The title-free signed APK measured 1,282,083 bytes. Its release bundle measured 3,308,087 bytes. APK Analyzer found 2,947 class definitions, including zero debug or gallery classes. The signing certificate matched the temporary test key.

The isolated release used a temporary application identity and test icon. It predates the hub safe-inset padding and input shielding fixes. These sizes and signatures apply only to that trial.

The signed rejection case measured 1,289,046 bytes. It added only three release-mode fixture packs. All original entries were byte-identical. The release content task rejected the unrequested fixture.

Bundletool estimated the following downloads for API 35 at 420 dpi with the en-US locale.

| ABI | Download bytes | Base bytes without titles |
| --- | --- | --- |
| arm64-v8a | 1,175,106 | 1,175,106 |
| armeabi-v7a | 1,174,855 | 1,174,855 |

The arm64 base download budget is 15 MB, including 6.5 MB for the 3D stack.

## Device measurements

The cold-start script passed Bash syntax validation and 17 simulated ADB cases. The cases checked launch counts, median calculations, cache handling and rejection of stale timing data. They produced no phone measurements.

| Measurement | Floor target, ms | Reference target, ms | Median of 10, ms |
| --- | --- | --- | --- |
| Cold start to hub | 700 | 400 | Pending device |
| Cold start to mini ready | 900 | 500 | Pending device |

Run `tools/device/cold-start.sh` on a benchmark phone. Mini timing includes cold process startup. The title-open budget applies to reaching the lock screen.

Pending device checks include installing and opening the debug hub, checking ten launches for StrictMode violations and confirming debug autoplay reaches the end.
