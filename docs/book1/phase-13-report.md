# Phase 13 · Studio hub and startup

**Full build gate** — Failed. The focused checks below cover separate builds. The full checkout and the fixes that followed are described in the integration section.

This report separates the hub test run, the restored-save integration and the signed release trial. A passing individual task does not establish that its surrounding build passed.

## JVM results

The focused host run passed 39 of 39 checks in 26 suites. Failures or errors 0. Skipped 0.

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

The test graph recorded zero main-dispatcher FileSpace calls during the first HubSkeleton frame.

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

The separate retest passed the JVM boot budget of under 120 ms. The median was 86.624928 ms across 9 reads. The save was at operation 146 of 253 after 26 accepted inputs.

## Visual verification

| Module | Stored images | Bytes | Verified unchanged |
| --- | --- | --- | --- |
| app | 5 | 62419 | 5 |
| ui/hub | 27 | 583137 | 27 |

## Build checks from the focused runs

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

Run `tools/device/cold-start.sh` on a benchmark phone. The mini timer includes cold process startup through the title-ready log. Treat the title-open targets as references for this broader timing.

Pending device checks include installing and opening the debug hub, checking ten launches for StrictMode violations and confirming debug autoplay reaches the end.

## Integration evidence

The fresh checkout used commit `05ff779e70b58df68c2ad93552d58a60bf052e3a` from the private integration tree. Finished. The Gradle failure list for this check is `:ktlintCheck`, `:detekt`, `:checkSecrets`, `:app:testDebugUnitTest`, `:engine:test`, `:script:compiler:test`, `:sim:test`, `:ledgerCheck`.

The first full checkout predates the activity, timing-fixture, catalog, formatting and style corrections. The app suite on that checkout failed 5 of 24 tests. Two navigation walks and a resize timed out, the midpoint fixture failed before measurement and the debug robot did not finish the episode. The checked-in marker used by the crash redaction test was mistaken for a credential. The test now names its marker explicitly and retains the original redaction assertion.

The engine suite passed 240 of 242 tests. Replay throughput was 3,360.31 inputs per second against a 20,000 target under load. Normal pacing took 665,161 ms against an allowed 840,000 to 1,320,000 ms. The longest delay also needs an authored silence or hold. The project still needs the approved private route baselines. No gate limits were relaxed.

The save implementation, real session holder and private fixture checks were combined with the Android host. The updated catalog stores four bytes per episode in an optional indexed file. Missing metadata falls back to an undated row. Only reached dates are displayed. The two-title fixture comparison preserved all ten title and episode packs byte for byte. The additional data and its index cost 117 bytes for two episodes and 134 bytes for six. The catalog, save, reset and boot integration run passed 13 tests in 8 suites, with 0 failures, errors or skips. These checks overlap the suite counts above.

After switching the screenshot helper to the activity dispatcher, the three affected interactive-control tests passed. All seven rendered frames matched the stored images. The complete set of 120 kit baseline digests was unchanged.

### Full checkout and focused follow-ups

The first integrated gate ran 713 JUnit tests in 312 suites. It recorded 703 passes, 10 failures, 0 errors and 0 skipped tests. Gradle reported 759 actionable tasks, including 571 executed and 188 restored from cache. The test total excludes later reruns.

- The compiler suite passed 174 of 175 tests. Episode 1 had a 32.98152 ms median against a 15 ms limit. Pack size was 19,526 bytes against a 61,440-byte cap.
- The simulator passed 71 of 73 tests. Two cases could not read the private route baselines. The historical 6 mini and 18 reference files are outside this checkout. Locally generated candidates cannot establish an earlier approved result.
- The separate mini simulation completed 400 runs across 2 episodes with 0 faults, 0 soft locks, 0 invariant failures and 0 rule failures.
- The ledger check reported unsuccessful evidence for P06.22, P07.17 and P11.10. The original ledger statuses record earlier results and the phase remains blocked.

A fresh-install test initially found 0 of 2 titles because packaged Android assets need not contain directory entries. The build now lists only selected, complete titles in a 13-byte catalog for these fixtures. The two focused Android tests passed and both titles appeared. Staging a release without any selected title produced 0 title files and 0 bytes.

The test clock now advances with the scheduler used by the session writer. A separate focused run on the revised graph passed 10 of 10 tests in seven suites. It included the two library walks, resize, debug robot, reached dates, startup, graph construction and all three session-holder cases. A separate nine-read midpoint check passed after correcting the test route. The 12-second and 30-second UI watchdogs and the 120 ms midpoint limit are unchanged.

The one-worker performance rerun on the original gate checkout passed both replay tests. Replay processed 2,100 inputs in 200 journals at 22,806.98 inputs per second, above the 20,000 target. The pack budget test failed again at 32.767298 ms for episode 1 against the 15 ms limit.

After the fixes, the secret scan, genericity check, 22-module graph check and detekt check of 732 Kotlin files passed. The formatting check reported two breaks needed in one chained test assertion. The corrected assertion passed a separate file check and the subsequent project-wide ktlintCheck passed.
