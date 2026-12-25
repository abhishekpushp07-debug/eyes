GREEN: the whole gate passes at `c9b6f2c4` of `studio/d-20-25`

25 December 2026, 16:46. `./gradlew gate --continue`, 16 min 56 s, `BUILD SUCCESSFUL`, 2,394 tests in the debug and pure modules, 0 failed, 0 skipped, all pictures match. `:engine:koverVerify` (red at `35e68c62`), `:ledgerCheck` and `:app:compileBenchmarkKotlin` (red at `bf81b865`) pass now.

GitHub's own computers have started nothing since about 15:20 ("recent account payments have failed or your spending limit needs to be increased"), so until the owner has solved that, the verdicts stand here. Next, at the pace of one run an hour: `repair/b`, then `repair/c`. Not covered here: benchmarks on a phone, sound, vibration, an emulator.

# Before: 1 red step at `35e68c62` of `studio/d-20-25`

25 December 2026, 15:13. `./gradlew gate --continue`, 14 min 46 s, 2,388 tests in the debug and pure modules, 0 failed, 0 skipped, all pictures match.

- `:engine:koverVerify`: `lines covered percentage is 89.292300, but expected minimum is 90`. The same number as before: 698 of 6,528 lines are not reached, 46 must go. Smallest cure: one test in `:engine` for `VisibleClock.kt` (58 lines) or for `VisibleToolOptions.kt` (65). They are reached today only by tests of `:app` and `:surfaces`.

# Before: 3 red steps at `bf81b865` of `studio/d-20-25`; one of them is repaired in `0e3a1a1d`

25 December 2026, 13:52. The sites are open since this noon: `machine.sh` answers `machine: READY`, so the whole gate has run on a Claude computer for the first time (`./gradlew gate --continue`, 2 cores, 8 GB, Java 17 and 21, `platforms;android-37.2`): 15 min 52 s after the libraries were there. Maven Central answers "too many requests" (429) from here; repeating with pauses is enough.

2,387 tests in the debug and pure modules: 0 failed, 0 skipped. All reference pictures match. `simTitles`, `apiCheck`, `composeReportCheck`, ktlint, detekt and the guards pass. Red:

- `:app:compileBenchmarkKotlin`: `Class 'SyntheticPhotos' is not abstract and does not implement abstract member: fun Image(asset: PhoneImage, ...)`, `PickerBenchmarkActivity.kt:146`. Cause: the photo slot changed (P19.01), the benchmark did not follow. Repaired in `0e3a1a1d`.
- `:engine:koverVerify`: `lines covered percentage is 89.292300, but expected minimum is 90`. Cause: queries of Phases 21 and 22 that no test of `:engine` itself reaches (only tests of `:app` and `:surfaces` do): `ArgumentView.kt` 103 lines, `VisibleToolOptions.kt` 65, `VisibleClock.kt` 58, `SearchOptions.kt` 46, `ComparisonFeedback.kt` 43. 46 lines more are needed; one test for `VisibleClock` is enough.
- `:ledgerCheck`: `P21.13: expected six ledger fields`. Cause: the note of that row holds a comma and no quotation marks (7 fields). It stops the check before it looks at any other row.

What this computer still cannot do: a phone or an emulator (no virtualisation), the benchmarks, sound and vibration.

# The first look, 24 December, on `6e98f96c`

Checked commit: `6e98f96c` of `studio/b-08-13`, with `titles/tareekh/seasons` and `titles/_fixtures` from `main`. 24 December 2026.

## The machine

`machine.sh` answered `machine: BLOCKED dl.google.com repo.maven.apache.org plugins.gradle.org services.gradle.org`.
`./gradlew` could therefore not start here, neither `:kernel:test` nor `gate`. This session has no tool that proposes a change of the cloud environment, so no card was shown to the owner. The four sites have to be allowed on claude.ai in a web browser, under Settings, Capabilities (allowed domains); after that part 1 can be repeated in a new thread.

## What ran instead

The pure modules were built without Gradle, only from what the makers publish on GitHub: Kotlin 2.5.0 (checksum compared with JetBrains' own), Gradle 9.9.4 (checksum equal to `gradle-wrapper.properties`), ktlint 1.8.0, detekt 1.23.8, and coroutines 1.11.0, serialization 1.13.0, immutable collections 0.5.2 and turbine 1.2.1 compiled from their release sources. Same compiler switches as `StudioKotlinJvmPlugin` (warnings are errors, strict explicit API). Java 21 instead of 17.

| Step of the gate | Result here |
|---|---|
| ktlint | 735 files of all modules, 0 findings |
| detekt with the project's own rules | 569 files of the pure modules, 0 findings; the rules bite on a bad sample |
| checkPurity, checkGenericity, checkSecrets | pass; a forbidden import put in on purpose made checkPurity fail |
| compileTitles | `tareekh` and `mini` compile |
| Compile and test, 7 pure modules | 631 tests, 0 failed, 0 skipped (kernel 65, testkit 20, script:model 41, script:compiler 175, engine 248, sim 73, script:cli 9) |
| apiCheck | kernel, script:model, engine: 0 lines different |
| Line coverage (JaCoCo, not Kover), measured on `17197c6f` | kernel 96.9, script:model 87.0, script:compiler 93.4, engine 96.6, sim 98.3 percent; every limit is kept |
| simTitles, 400 runs, seed 1 | tareekh and mini: 0 faults, 0 soft locks, 0 broken rules |
| ledgerCheck | red here only because Android tests could not run: P01.13 `ShotSmokeTest`, P10.12 `SettingsStoreTest`, P10.21 `AssetPackSourceRoboTest` |

The two known points are repaired on this commit: `TareekhE1VirtualPlayTest` (P09.25) was red on `17197c6f` and is green now; P01.24 has the exact pair of libraries.

## Not seen by this check

- Everything that needs Android: compiling and testing `platform`, `media`, `render`, `ui`, `apps`, `surfaces`, `app`, `benchmark`, the screenshots, the Compose reports, the APK and its native libraries, `checkModuleGraph`, detekt on those modules.
- `tomlj` could not be built here (its parser generator is on a blocked site). A small reader took its place; it gives the same tree as Python's `tomllib` for all 22 `.toml` files of the repository. The wording of error messages for broken TOML was therefore not checked.

Nothing red was found that is not explained above.
