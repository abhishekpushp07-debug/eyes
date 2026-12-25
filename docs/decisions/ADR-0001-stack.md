# ADR-0001 · Studio stack

Accepted 2026-12-23. Studio needs a small offline player and predictable JVM checks.
We pin stable releases from Google Maven, Maven Central and Gradle's current release feed.
The catalog is shared by modules and conventions. Compose artifacts follow the named BOM.
An entry reserves a coordinate. It adds no dependency until a module uses it.

| Catalog key | Version or BOM | Reason |
| --- | --- | --- |
| `bundletool` | 1.18.3 | Compile against the split APK sizing API already supplied by Android Gradle Plugin 9.5.3. See ADR-0019. |
| `gradle` | 9.9.4 | Distribution and verified wrapper |
| `jvm` | 17 | Java language and bytecode for modules |
| `robolectricJvm` | 21 | Java runtime required by the Android 17 test sandbox |
| `compileSdk` | 37 | Android compile API |
| `compileSdkMinor` | 2 | Latest stable API 37 minor SDK. Compose Foundation requires at least minor 1. |
| `targetSdk` | 37 | Android target API |
| `minSdk` | 26 | Oldest supported Android API |
| `robolectricSdk` | 37 | Android framework in native graphics tests |
| `buildTools` | 37.0.0 | APK tooling in CI |
| `tomlj` | 2.2.0 | Manifest parsing and release checks on the build computer |
| `agp` | 9.5.3 | Android variants, packaging and built-in Kotlin |
| `kotlin-gradle-plugin (kotlin)` | 2.5.0 | JVM compilation and explicit API |
| `compose-compiler (kotlin)` | 2.5.0 | Compile composables with the matching Kotlin compiler |
| `serialization-plugin (kotlin)` | 2.5.0 | Opt-in compiler support for typed wire models |
| `kotlin-test (kotlin)` | 2.5.0 | Kotlin assertions on the JUnit runner |
| `junit` | 4.13.2 | Run JVM tests and build checks |
| `coroutines-core (coroutines)` | 1.11.0 | Structured work and state flows |
| `coroutines-test (coroutines)` | 1.11.0 | Virtual time in tests |
| `turbine` | 1.2.1 | Assert ordered Flow emissions |
| `serialization-json (serialization)` | 1.13.0 | Encode typed pack and save data |
| `immutable` | 0.5.2 | Share immutable snapshots |
| `okio` | 3.19.0 | Buffered pack I/O |
| `compose-bom (composeBom)` | 2026.12.00 | Align UI artifacts |
| `compose-runtime (composeBom)` | 2026.12.00 | Compose state and recomposition |
| `compose-ui (composeBom)` | 2026.12.00 | Layout and drawing |
| `compose-foundation (composeBom)` | 2026.12.00 | Text, gestures and scrolling |
| `compose-animation (composeBom)` | 2026.12.00 | Motion primitives |
| `activity-compose (activity)` | 1.13.1 | Lifecycle-aware Android host |
| `emoji2` | 1.7.0 | Use the existing Compose runtime version for the lazy downloadable emoji provider. No font is packaged. |
| `macrobenchmark` | 1.5.0 | AndroidX frame timing for the external player process in device tests only |
| `uiautomator` | 2.4.1 | Find the benchmark conversation by resource ID and perform physical flings |
| `android-test-runner` | 1.7.0 | Launch the isolated device test and pass the benchmark-only route arguments |
| `coil-compose (coil)` | 3.7.0 | Decode local images for Compose |
| `media3-exoplayer (media3)` | 1.11.2 | Long audio playback |
| `filament-android (filament)` | 1.82.0 | Render 3D scenes |
| `filament-gltfio (filament)` | 1.82.0 | Load glTF assets |
| `filament-utils (filament)` | 1.82.0 | Manage scene helpers |
| `robolectric` | 4.18.1 | Android resources and native graphics on the JVM |
| `roborazzi` | 1.83.0 | Pixel comparison and visual diffs |
| `detekt-cli (detekt)` | 1.23.8 | Enforce complexity and safety |
| `ktlint-cli (ktlint)` | 1.8.0 | Check Kotlin formatting without mutation |
| `kover-gradle-plugin (kover)` | 0.9.11 | Measure and gate line coverage |
| `binary-validator (abi)` | 0.18.2 | Detect incompatible API changes |

Production keeps the API 26 floor. Tests require a second Java runtime for API 37.
To reverse a pin, update the catalog and this table, verify the floors and run the gate.
Gradle's wrapper, CI provisioning and SDK selection must move with their corresponding pins.

The release dependency report also resolves Compose UI Graphics Android 1.13.1
and its AndroidX Graphics Path 1.1.0 dependency. The latter supplies the native
path iterator on older Android versions. See [ADR-0005](ADR-0005-path.md).

## Public API checks

Kotlin 2.5.0 marks its built-in ABI validation DSL with `ExperimentalAbiValidation`.
Use the catalog's binary compatibility validator 0.18.2 for `:kernel`,
`:script:model` and `:engine`. It runs in the build and adds no runtime
dependency to those modules.

The gate runs `apiCheck` against each committed `api/<module>.api`. For an
intentional change, run the affected module's `apiDump`, review the diff
and commit it with the source. Explain what changed and why in the commit
message. Revisit the built-in validator once its DSL is stable and compare
the generated signatures before migrating.

## Title manifests

Use org.tomlj 2.2.0, the latest stable release listed by Maven Central on
2026-12-23. Restrict parsing to TOML 1.0 through TomlSource. A position-aware
parser can identify the exact field a writer needs to fix. Map the parsed
values into the existing serialization JSON tree for checked model decoding.
The compiler and the release scanner both use this parser on the build
computer. The scanner needs a direct dependency to inspect structured fields
before checking the bundle for private text (P25.11). Neither tool packages
the parser in the Android player.
Revisit it if the supported syntax or diagnostics change.
