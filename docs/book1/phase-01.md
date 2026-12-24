# Phase 01: Repo, toolchain and guardrails

**Goal.** Stand up an empty but strict repository: every module exists, every rule that keeps the project small, typed and generic is enforced by a command, and one command (`./gradlew gate`) tells the truth about the state of the build.

**After this phase.** A clean clone builds a blank "Studio" app. Breaking a module boundary, importing Android into the pure engine, or writing a title's name inside engine code fails the build with a clear message.

**Exit gate**

- Clean clone -> `./gradlew gate` green
- `:app:assembleDebug` produces an APK that opens to a blank Studio screen
- `docs/ledger.csv` has 25 rows for this phase and `./gradlew ledgerCheck` passes
- Deliberately adding `import android.util.Log` to `:engine` makes `gate` fail (proved once, then reverted)

**Owner.** Decide the public app name and the applicationId (for example `com.yourbrand.studio`). Until then the placeholder stays and release builds refuse to build (P01.23).

**Reads.** Part 3 (laws), Part 4 (module map), Part 5 (stack), Part 9 (builder protocol)

## P01.01 [U] repo: Repository skeleton and Gradle settings


Files:
- `settings.gradle.kts`
- `build.gradle.kts`
- `gradle.properties`
- `.gitignore`
- `.editorconfig`
- `gradle/wrapper/gradle-wrapper.properties`

Create the root project named `studio` with the Gradle wrapper at the newest stable Gradle that the chosen Android Gradle Plugin requires (9.1 or later). `settings.gradle.kts` includes `build-logic` as an included build and declares all 22 modules from the module map in Part 4, using `dependencyResolutionManagement` with `FAIL_ON_PROJECT_REPOS` and only `google()` and `mavenCentral()`. `gradle.properties` turns on configuration cache, parallel execution, build cache, non-transitive R classes and sets a 4 GB daemon heap. `.editorconfig` fixes UTF-8, LF, 4-space Kotlin indent and a 120 column limit. Nothing else lives in the root build file except plugin aliases with `apply false`.

Done when:
- [BUILD] `./gradlew projects` lists exactly the 22 module paths of Part 4
- [BUILD] `./gradlew help --configuration-cache` reports the configuration cache entry stored with zero problems

## P01.02 [U] repo: Version catalog and the stack decision record

Depends on: P01.01

Files:
- `gradle/libs.versions.toml`
- `docs/decisions/ADR-0001-stack.md`

Put every external version in `libs.versions.toml`; no version literal may appear in any build file. Resolve each entry to the newest stable release on the day this pocket runs, never alpha, beta or RC, and never lower than the floors in Part 5 (AGP 9.2, Kotlin 2.4.21, Compose BOM 2025.12.00, compileSdk 37, Filament 1.80.0, Robolectric with native graphics, Roborazzi, Coil 3, Media3, kotlinx-coroutines, kotlinx-serialization, kotlinx-collections-immutable, Okio, detekt, ktlint, Kover). ADR-0001 records the resolved version of each, the date, and one line on why each dependency exists. Any dependency not listed in Part 5 is forbidden without a new ADR.

Done when:
- [BUILD] `./gradlew buildEnvironment` resolves with no dynamic versions (no `+`, no `latest.release`)
- [DOC] ADR-0001 lists every catalog entry with version and reason; a grep for version-looking literals in `**/*.gradle.kts` outside the catalog returns nothing

## P01.03 [U] build-logic: Convention plugin for pure Kotlin modules

Depends on: P01.02

Files:
- `build-logic/settings.gradle.kts`
- `build-logic/convention/build.gradle.kts`
- `build-logic/convention/src/main/kotlin/StudioKotlinJvmPlugin.kt`

Create the included build `build-logic` with one `convention` project that reads the same version catalog. Plugin id `studio.kotlin.jvm` configures a pure Kotlin/JVM library: JDK 17 toolchain, `explicitApi()` strict mode, all warnings as errors, progressive mode, `-Xjsr305=strict`, kotlinx-serialization plugin available but not applied by default, JUnit 4 with `kotlin.test` assertions, and test logging that prints failed test names with full stack traces. The plugin must not add any Android or AndroidX dependency.

Done when:
- [BUILD] applying `studio.kotlin.jvm` to `:kernel` compiles an empty module
- [BUILD] a public declaration without explicit visibility in `:kernel` fails compilation (checked once with a scratch file)

## P01.04 [U] build-logic: Convention plugins for Android library and Compose

Depends on: P01.03

Files:
- `build-logic/convention/src/main/kotlin/StudioAndroidLibraryPlugin.kt`
- `build-logic/convention/src/main/kotlin/StudioAndroidComposePlugin.kt`

Plugin `studio.android.library` configures an Android library with AGP 9 built-in Kotlin (do not apply `org.jetbrains.kotlin.android`): compileSdk 37, minSdk 26, JDK 17, `explicitApi()`, warnings as errors, no BuildConfig, no AIDL, no resource values, unit tests with `isIncludeAndroidResources = true`. Plugin `studio.android.compose` applies the library plugin plus the Compose compiler plugin, adds only `compose-runtime`, `compose-ui`, `compose-foundation` and `compose-animation` through the BOM (Material and Material3 are forbidden), enables Compose compiler metrics and reports under `build/compose-metrics` when `-Pstudio.composeMetrics=true`, and points `stabilityConfigurationFiles` at `/config/compose_stability.conf`.

Done when:
- [BUILD] `:ui:kit` with `studio.android.compose` compiles an empty composable
- [BUILD] adding `androidx.compose.material3` to any module fails `checkModuleGraph` (wired in P01.07)

## P01.05 [U] build-logic: Convention plugin for the application module

Depends on: P01.04

Files:
- `build-logic/convention/src/main/kotlin/StudioAndroidAppPlugin.kt`
- `app/proguard-rules.pro`

Plugin `studio.android.app` configures `:app`: targetSdk 37, build types `debug`, `release` and `benchmark` (release-like, debuggable false, profileable true, signed with the debug key). Release uses R8 full mode, resource shrinking, `isMinifyEnabled = true`, and ABI filters limited to `arm64-v8a` and `armeabi-v7a`; debug additionally allows `x86_64` for emulators. Signing reads `STUDIO_KEYSTORE`, `STUDIO_KEYSTORE_PASSWORD`, `STUDIO_KEY_ALIAS`, `STUDIO_KEY_PASSWORD` from the environment and never from a file in the repo. `proguard-rules.pro` starts empty apart from a comment: keep rules are added only with a reason.

Done when:
- [BUILD] `:app:assembleDebug` and `:app:assembleBenchmark` succeed
- [BUILD] `:app:assembleRelease` without the keystore environment fails with the message "release signing not configured", not with a stack trace

## P01.06 [S] repo: Scaffold all 22 modules

Depends on: P01.05

Files:
- `kernel/build.gradle.kts`
- `engine/build.gradle.kts`
- `apps/chat/build.gradle.kts`
- `app/build.gradle.kts`
- `app/src/main/AndroidManifest.xml`

Create every module directory of Part 4 (all 22; the file list above names four as examples) with a `build.gradle.kts` that applies only its convention plugin, the Android namespace equal to its package (for example `studio.apps.chat`), and one file `Module.kt` holding a single internal constant so the source set is not empty. `:app` gets a manifest with one launcher activity `StudioActivity` that draws the word "Studio" on a plain background. No module declares a dependency on another yet; dependencies arrive with P01.07.

Done when:
- [BUILD] `./gradlew assemble` succeeds for all modules
- [BUILD] the debug APK installs and starts (`adb shell am start -W`) when a device is attached; otherwise recorded as pending-device

## P01.07 [U] build-logic: Module graph rule: allowed edges only

Depends on: P01.06

Files:
- `docs/architecture/modules.toml`
- `build-logic/convention/src/main/kotlin/CheckModuleGraphTask.kt`

`modules.toml` is the machine-readable copy of the dependency table in Part 4: for each module, the list of project modules it may depend on and the list of external coordinates it may use. Task `checkModuleGraph` reads every project's resolved `api` and `implementation` configurations and fails with one line per violation (`:engine -> androidx.core:core is not allowed`). Rules that must hold: apps never depend on other apps; `:ui:kit` never depends on `:engine`; pure modules list no Android coordinate; only `:app` may depend on everything. Wire the allowed project dependencies of Part 4 into each module's build file now.

Done when:
- [BUILD] `./gradlew checkModuleGraph` passes on the scaffold
- [BUILD] adding `implementation(project(":apps:files"))` to `:apps:chat` fails with a message naming both modules

## P01.08 [U] build-logic: Purity guard for the pure modules

Depends on: P01.07

Files:
- `build-logic/convention/src/main/kotlin/CheckPurityTask.kt`

Task `checkPurity` scans the Kotlin sources of `:kernel`, `:script:model`, `:script:compiler`, `:script:cli`, `:engine`, `:sim` and `:testkit` and fails on any import that starts with `android.`, `androidx.`, `java.awt.` or `kotlin.random.` (randomness must come from the seeded `Rng` of P02.07), and on any use of `System.currentTimeMillis`, `System.nanoTime`, `Thread.sleep` or `java.util.Date` inside `:engine`. The message names file, line and the rule. This guard is what makes Law 2 (deterministic engine) enforceable.

Done when:
- [BUILD] `./gradlew checkPurity` passes
- [BUILD] a scratch file in `:engine` calling `System.currentTimeMillis()` fails the task with file and line (checked once, then removed)

## P01.09 [S] repo: Static analysis: detekt and ktlint

Depends on: P01.03

Files:
- `config/detekt/detekt.yml`
- `build-logic/convention/src/main/kotlin/StudioQualityPlugin.kt`

Plugin `studio.quality`, applied by all three library conventions, runs ktlint (check only, never auto-format in the gate) and detekt with type resolution. `detekt.yml` encodes the owner's simplicity rule as hard limits: function body at most 40 lines, cyclomatic complexity at most 10, file at most 300 lines, at most 5 parameters, nesting depth at most 3, no wildcard imports, no `!!`, no `println`, no `lateinit` in pure modules, no empty catch, no magic numbers outside `const` or token files. There is no detekt baseline file: violations are fixed, not parked.

Done when:
- [BUILD] `./gradlew detekt ktlintCheck` passes on the scaffold
- [BUILD] a 41-line function in a scratch file fails detekt with the rule name `LongMethod`

## P01.10 [U] build-logic: Genericity guard: no title words in engine code

Depends on: P01.08

Files:
- `build-logic/convention/src/main/kotlin/CheckGenericityTask.kt`
- `config/genericity/allow.txt`

Task `checkGenericity` builds a forbidden-word list from every `titles/*/title.toml` (title id, title name, every value under `[vocab]`, every contact display name in `cast.toml`) and fails if any of those words appears as a whole word, case-insensitive, in Kotlin sources or resources of any module. Until titles exist (Phase 03) the list is seeded from `config/genericity/seed.txt` with: tareekh, khata, samar, kamat, roznama, jirah, talaash, ghadi. `allow.txt` holds exceptions with a reason each and starts empty. Test fixtures under `src/test` of `:script:compiler` and `:sim` are exempt because they load real titles.

Done when:
- [BUILD] `./gradlew checkGenericity` passes
- [BUILD] a string literal "Khata" in `:engine` fails the task and prints the word, the file and the line

## P01.11 [S] repo: Typed-code conventions written down and enforced

Depends on: P01.09

Files:
- `docs/conventions.md`
- `config/detekt/detekt.yml`

Write the one-page code conventions the reviewer will hold the builder to: model every closed set as a `sealed interface` with `data class` or `data object` members and an exhaustive `when` without `else`; ids are `@JvmInline value class`; no `Any`, `Map<String, Any>` or untyped `String` id in a public signature; no nullable return where an `Outcome` (P02.02) fits; no inheritance for code reuse; no interface with a single implementation unless it is a port named in Part 4; no abstraction introduced before its second use. Add the detekt rules that can check these (`ForbiddenMethodCall`, `ForbiddenImport`, `UnsafeCallOnNullableType`, a regex rule against `: Any` in public declarations).

Done when:
- [DOC] `docs/conventions.md` exists, is at most 60 lines, and each rule has one good and one bad example of at most three lines
- [BUILD] `fun f(x: Any)` declared public in a scratch file fails detekt

## P01.12 [S] :testkit: Test stack for pure modules

Depends on: P01.03

Files:
- `testkit/build.gradle.kts`
- `testkit/src/main/kotlin/studio/testkit/Fixtures.kt`
- `testkit/src/test/kotlin/studio/testkit/FixturesTest.kt`

`:testkit` is a pure module that other modules use only from their test source sets. It exposes JUnit 4, `kotlin.test`, kotlinx-coroutines-test and Turbine as `api` dependencies so no other module declares them. `Fixtures.repoRoot()` finds the repository root by walking up from the working directory until it sees `settings.gradle.kts`, and `Fixtures.read(relativePath)` returns file text as UTF-8 or throws with the absolute path it tried. All later tests that touch `titles/` go through this one function.

Contract:
```kotlin
object Fixtures { fun repoRoot(): java.nio.file.Path; fun read(relativePath: String): String }
```

Done when:
- [JVM] FixturesTest reads `settings.gradle.kts` through `Fixtures.read` and asserts it contains `rootProject.name = "studio"`

## P01.13 [U] :ui:testkit: Screenshot tests on the JVM (Robolectric + Roborazzi)

Depends on: P01.04

Files:
- `ui/testkit/build.gradle.kts`
- `ui/testkit/src/main/kotlin/studio/ui/testkit/Shot.kt`
- `ui/testkit/src/test/kotlin/studio/ui/testkit/ShotSmokeTest.kt`

The builder usually has no phone or emulator, so UI must be verifiable on the JVM. `:ui:testkit` wires Robolectric with native graphics and Roborazzi. `Shot.capture(name, config) { content }` renders a composable at a named device config and compares it with the golden image under the calling module's `src/test/snapshots/`. Configs available from day one: `PhoneSmall` 360x640 dp, `PhoneTall` 412x915 dp, `FoldOpen` 840x900 dp; each in light and dark and at font scale 1.0 and 1.3. Recording is `./gradlew recordShots`, verification is `./gradlew verifyShots`, both aggregate tasks over all Compose modules. Set the Robolectric SDK level to the highest one it supports if that is below 37.

Contract:
```kotlin
object Shot { fun capture(name: String, config: ShotConfig = ShotConfig.PhoneTall, content: @Composable () -> Unit) }
```

Done when:
- [SHOT] ShotSmokeTest renders the text "Studio" and matches its committed golden
- [BUILD] changing the text makes `verifyShots` fail and writes a diff image under `build/outputs/roborazzi`

## P01.14 [S] build-logic: Coverage thresholds for the logic that must not break

Depends on: P01.12

Files:
- `build-logic/convention/src/main/kotlin/StudioCoveragePlugin.kt`

Apply Kover to the pure modules. Enforce line coverage in `koverVerify`: `:kernel` 90 percent, `:script:model` 85, `:script:compiler` 90, `:engine` 90, `:sim` 70. Generated serializers and `Module.kt` are excluded. Android modules are measured and reported but not gated, because their behaviour is covered by screenshot and device checks. The thresholds are constants in the plugin, not properties, so they cannot be lowered from the command line.

Done when:
- [BUILD] `./gradlew koverVerify` runs and passes on the scaffold (empty modules count as covered)
- [BUILD] `./gradlew koverHtmlReport` writes one merged report

## P01.15 [U] build-logic: The gate: one command that tells the truth

Depends on: P01.07, P01.08, P01.09, P01.10, P01.13, P01.14

Files:
- `build-logic/convention/src/main/kotlin/StudioGatePlugin.kt`
- `docs/gate.md`

Root task `gate` depends on, in this order: `ktlintCheck`, `detekt`, `checkModuleGraph`, `checkPurity`, `checkGenericity`, all `test` tasks, `verifyShots`, `koverVerify`, `ledgerCheck` (P01.18), and later `compileTitles` and `simTitles` when those tasks exist (looked up by name, skipped with a printed notice if absent). `gateFast` runs the same list only for modules changed against `origin/main` plus their dependents. On failure the gate prints a ten-line summary: which step, which module, the first failing test or rule. `docs/gate.md` lists each step with what it protects.

Done when:
- [BUILD] `./gradlew gate` passes on the scaffold and prints the step list
- [BUILD] a failing unit test makes `gate` exit non-zero and the summary names the test class

## P01.16 [S] repo: Continuous integration

Depends on: P01.15

Files:
- `.github/workflows/gate.yml`
- `.github/workflows/nightly.yml`

`gate.yml` runs on every push and pull request: checkout with LFS, JDK 17, Android SDK platform 37 and build-tools, Gradle cache, `./gradlew gate`, then uploads test reports, screenshot diffs and the size report as artifacts. Concurrency cancels superseded runs on the same branch. `nightly.yml` runs once a day with `-Pstudio.sim.runs=4000` for the full simulation campaign and with the JVM matrix 17 and 21 for the determinism check of P11.21. No secret is needed for either workflow.

Done when:
- [BUILD] the workflow file passes `actionlint` (or the GitHub editor's validation)
- [DOC] first green run linked in the ledger row once the repository is pushed; until then pending

## P01.17 [U] repo: AGENTS.md: the lean builder contract

Depends on: P01.15

Files:
- `AGENTS.md`
- `titles/AGENTS.md`
- `docs/AGENTS.md`

Copy the root `AGENTS.md` text from Part 9 of this book unchanged: the map of the repository, how to work one pocket, the three commands, the twelve laws in one line each. Keep it under 70 lines; it is read on every task, so every line costs context. `titles/AGENTS.md` adds the content rules: story files (`*.txt`, `bible.md`, anything under `builders/`) are never edited by the builder; manifests and bindings may be edited; nothing under `builders/` may be quoted in code, tests, commit messages or logs. `docs/AGENTS.md` says: open a phase file only for the pocket in hand, and open architecture, DSL or budget documents only when the pocket's `reads` line names them.

Done when:
- [DOC] root `AGENTS.md` is at most 70 lines and contains no instruction of the form "always read X before every change"
- [DOC] the three files exist and do not contradict each other (reviewed line by line once)

## P01.18 [U] tools: Pocket ledger and its checker

Depends on: P01.12

Files:
- `docs/ledger.csv`
- `docs/book1/pockets.json`
- `build-logic/convention/src/main/kotlin/LedgerCheckTask.kt`

`docs/book1/pockets.json` ships with this book: one entry per pocket with id, title, module, tier, dependencies, file list and the names of the test classes the pocket must create. `docs/ledger.csv` has the columns `id,status,commit,date,checks,notes`, where status is one of `done`, `pending-device`, `blocked`. Task `ledgerCheck` fails when: a row marked `done` names a pocket whose listed test classes are missing from the JUnit XML results or have a failure; a `done` pocket has a dependency that is not `done` or `pending-device`; a row's `checks` cell is empty; an id is not in `pockets.json`. This is the mechanism that keeps "done" honest.

Done when:
- [BUILD] `./gradlew ledgerCheck` passes with only this phase's rows
- [BUILD] marking P02.01 `done` before its test class exists makes the task fail with the missing class name

## P01.19 [S] docs: Decision records

Depends on: P01.02

Files:
- `docs/decisions/README.md`
- `docs/decisions/ADR-0000-template.md`
- `docs/decisions/ADR-0002-module-graph.md`
- `docs/decisions/ADR-0003-titles-are-data.md`

An ADR is at most one page: context, decision, consequences, how it can be reversed. The README is the index. ADR-0002 records the module graph of Part 4 and the rule that changing an allowed edge needs an ADR. ADR-0003 records the studio decision: one app hosts many titles; a title is a folder of data compiled to packs; engine code never names a title; new mechanics arrive as plugins behind the three registries (apps, surfaces, renderers). Any pocket that wants to break a law of Part 3 must first add an ADR and stop for the owner's yes.

Done when:
- [DOC] the four files exist; the index lists ADR-0001 to ADR-0003 with one-line summaries

## P01.20 [S] repo: Commit, branch and large-file hygiene

Depends on: P01.18

Files:
- `.gitattributes`
- `.githooks/pre-commit`
- `docs/contributing.md`
- `.github/pull_request_template.md`

One pocket is one commit with the subject `P01.20: <pocket title>`; the body lists each check with its result and number. Work happens on `main` in order, or on a short branch per phase when pockets are marked parallel. `.gitattributes` sends `*.webp`, `*.png`, `*.ogg`, `*.glb`, `*.ktx2` and `*.keystore` through Git LFS and forces LF line endings on text. The pre-commit hook runs `ktlintCheck` on staged Kotlin files and refuses a commit whose subject does not start with a pocket id or the word `chore:`. The pull request template has three headings: what changed, checks run with numbers, what is pending on a device.

Done when:
- [BUILD] `git config core.hooksPath .githooks` documented in `contributing.md`; a commit with subject "fix stuff" is refused by the hook
- [DOC] `contributing.md` is at most 40 lines

## P01.21 [S] docs: Secrets and signing policy

Depends on: P01.05

Files:
- `docs/security.md`
- `.gitignore`

State the rules once: no keystore, password, API key or service-account file is ever committed; the debug keystore is the Android default; release signing material lives only in CI secrets and on the owner's machine; `local.properties` and `*.jks` are ignored by git. Add a secret scan to the gate (a regex scan over tracked files for private-key headers, `AKIA`, `AIza`, and the words password= or secret= followed by a literal) that fails with the file name and line but never prints the matched value. Book 1 ships no network code, so there are no API keys to manage yet.

Done when:
- [BUILD] the secret scan task runs inside `gate` and passes
- [BUILD] a scratch file containing a fake private-key header fails the scan and the log shows the path but not the key text

## P01.22 [S] repo: Build speed baseline

Depends on: P01.15

Files:
- `docs/build-performance.md`
- `gradle.properties`

Measure and write down three numbers on the builder's machine: clean `gate`, incremental `gate` after touching one file in `:engine`, and incremental `:app:assembleDebug` after touching one composable. Keep the build fast by construction: configuration cache on, no annotation processors and no KSP anywhere in the project (manual dependency wiring makes them unnecessary), `kotlin.incremental=true`, unused Android build features switched off in the conventions. Record the numbers in the ledger; later phases compare against them and a doubling without explanation is a defect.

Done when:
- [BUILD] three timings recorded in `docs/build-performance.md` and in the ledger row
- [BUILD] `./gradlew gate` run twice in a row reports the configuration cache reused

## P01.23 [S] :app: App identity comes from configuration

Depends on: P01.05

Files:
- `gradle.properties`
- `app/build.gradle.kts`
- `build-logic/convention/src/main/kotlin/CheckIdentityTask.kt`

The properties `studio.applicationId`, `studio.appName`, `studio.versionName` and `studio.versionCode` in `gradle.properties` are the only source of the app's public identity; the manifest label and the applicationId read them. The committed placeholder values are `app.placeholder.studio` and `Studio`. Task `checkIdentity`, a dependency of every release variant, fails while the applicationId still starts with `app.placeholder`. The applicationId can never change after the first Play upload, so the owner must choose it before P25.20.

Done when:
- [BUILD] `:app:assembleDebug` uses the placeholder and succeeds
- [BUILD] `:app:bundleRelease` fails with "set studio.applicationId before building a release"

## P01.24 [U] build-logic: Native library policy: 16 KB pages and allowed ABIs

Depends on: P01.05

Files:
- `build-logic/convention/src/main/kotlin/CheckNativeLibsTask.kt`

Google Play requires 16 KB page-size support for every app that ships native code and targets Android 15 or later. Task `checkNativeLibs` inspects the merged native libraries of the release variant: every `.so` must have LOAD segment alignment of at least 16384 (read the ELF program headers directly; do not shell out to tools that may be missing), must belong to `arm64-v8a` or `armeabi-v7a`, and must appear in `config/native-allow.txt` with the dependency that brings it. The project has no native code until the 3D phase, so the task passes vacuously now; it exists now so that Filament cannot enter the build unchecked.

Done when:
- [BUILD] `./gradlew :app:checkNativeLibsRelease` passes with "0 native libraries"
- [JVM] a unit test in build-logic feeds the checker a 4 KB-aligned ELF fixture and a 16 KB-aligned one and gets fail and pass

## P01.25 [S] repo: Phase 01 gate

Depends on: P01.15, P01.16, P01.17, P01.18, P01.24

Files:
- `docs/ledger.csv`
- `docs/book1/phase-01-report.md`

Run the phase gate from a fresh clone in a new directory, not from the working tree. Prove the three guards bite by making each fail once on purpose (a forbidden module edge, an Android import in `:engine`, a title word in engine code) and paste the three failure messages into the report. Record build timings, the resolved versions from ADR-0001 and the size of the debug APK. List every check of this phase that is still pending on a device. The report is written for the owner: plain sentences, numbers, nothing that was not actually run.

Done when:
- [BUILD] fresh-clone `./gradlew gate` green, time recorded
- [DOC] `phase-01-report.md` holds the three guard failure messages, the timings and the pending-device list
- [BUILD] `ledgerCheck` passes with 25 rows
