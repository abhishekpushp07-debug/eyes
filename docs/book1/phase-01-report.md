# Studio · Phase 01

Studio built a signed debug APK of **9,628,979 bytes**. Its application ID is
`app.placeholder.studio`, version 0.1.0, code 1. This build provides the blank
Compose launcher. Phone installation and launch still need a physical device.

## Build results

The first fresh local clone at `c5132f3` included the Git LFS snapshot and
24 ledger rows. Its `./gradlew gate` exited 0, running 723 tasks including 191
from the build cache. The build ran alongside other work. The final report and
ledger row are added in the 25th commit. The final clone has a separate build log.

| Run | Wall time |
| --- | ---: |
| Clean gate after clean, warm build cache | 21,000 ms |
| Gate after touching one engine file | 4,903 ms |
| Debug assembly after touching a composable | 3,508 ms |
| First fresh clone gate | 280,148 ms |
| Fresh clone debug assembly | 167,861 ms |

The second baseline gate reused the configuration cache. The module graph covered
22 modules. The debug APK passed signature verification. Release bundling
rejected the placeholder ID and release assembly with a separate verification
ID rejected missing signing credentials.

## Deliberate failures

Each change was isolated in the fresh clone. The module graph check, full gate
and genericity check each returned exit code 1. All three changes were removed.

```text
:apps:chat -> :apps:files is not allowed
engine/src/main/kotlin/studio/engine/ImportProbe.kt:3: forbidden pure-module import android.
engine/src/main/kotlin/WordProbe.kt:3: forbidden title word 'Khata'
```

## Acceptance on the integrated branch

* **P01.06** needs one physical phone. ADB listed 0 devices, so there were 0
  installations and 0 timed launches. The launcher is declared once. Confirm
  startup and the blank Studio screen on that phone with these commands.

```sh
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb shell am start -W -n app.placeholder.studio/studio.app.StudioActivity
```

* **P01.16** passed the [first hosted gate](https://github.com/abhishekpushp07-debug/eyes/actions/runs/51672422477)
  on `gate/b` at `1a2d73ae` in 14 min 41 s. GitHub ran the full gate and checked
  the release libraries. Gate pushes are serialized per branch. The manual
  [campaign](https://github.com/abhishekpushp07-debug/eyes/actions/runs/51653952875)
  passed on Java 17 and 21.
* **P01.24** requires exactly the AndroidX Graphics Path binary on arm64-v8a
  and armeabi-v7a. All six LOAD segments align to 16,384 bytes. Both files
  match AndroidX Graphics Path 1.1.0. The release scan and four checker tests
  cover the exact pair, extra and missing files, duplicate entries, architecture
  and alignment.
* **P01.25** retains the original fresh-clone and guard measurements above.
  The phase has 24 completed pockets. P01.06 still needs a physical phone.

## Approved measurement

The initial zero-file estimate preceded the AndroidX dependency. The accepted
release contains the two measured ARM binaries described in [ADR-0005](../decisions/ADR-0005-path.md).

## Tool and library versions

Phase 01 was selected from the empty ledger. The table groups the pins in
[ADR-0001](../decisions/ADR-0001-stack.md). Reserved libraries stay out of the
APK until a module uses them. The Compose rows use the BOM version.

| Catalog entries | Version |
| --- | --- |
| gradle | 9.9.4 |
| jvm | 17 |
| robolectricJvm | 21 |
| compileSdk, targetSdk, robolectricSdk | 37 |
| compileSdkMinor | 2 |
| minSdk | 26 |
| buildTools | 37.0.0 |
| agp | 9.5.3 |
| kotlin-gradle-plugin, compose-compiler, serialization-plugin, kotlin-test | 2.5.0 |
| junit | 4.13.2 |
| coroutines-core, coroutines-test | 1.11.0 |
| turbine | 1.2.1 |
| serialization-json | 1.13.0 |
| immutable | 0.5.2 |
| okio | 3.19.0 |
| compose-bom, compose-runtime, compose-ui, compose-foundation, compose-animation | 2026.12.00 |
| activity-compose | 1.13.1 |
| coil-compose | 3.7.0 |
| media3-exoplayer | 1.11.2 |
| filament-android, filament-gltfio, filament-utils | 1.82.0 |
| robolectric | 4.18.1 |
| roborazzi | 1.83.0 |
| detekt-cli | 1.23.8 |
| ktlint-cli | 1.8.0 |
| kover-gradle-plugin | 0.9.11 |
| binary-validator | 0.18.2 |
| Compose UI Graphics Android, resolved for release | 1.13.1 |
| AndroidX Graphics Path, resolved for release | 1.1.0 |

Compilation uses Android 37.2. Both Java 17 and 21 were available for the build and tests.
