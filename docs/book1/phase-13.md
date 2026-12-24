# Phase 13: The app shell and the Studio hub

**Goal.** Turn the libraries into an app that starts fast and hosts many games. One activity, one composition root where everything is wired by hand, and a hub that lists the installed titles, shows progress and boots the chosen title into its own phone. From here on "add a game" is visible on screen.

**After this phase.** The app opens to the Studio hub showing two games (Tareekh and the mini fixture in debug builds). Tapping one shows its page with episodes; tapping play boots that title: its theme, its packs, its save. A solo build mode boots straight into a single title with no hub.

**Exit gate**

- Robolectric boot test: launch, hub visible with two titles, open mini, the title's lock screen placeholder is composed
- Cold start to first hub frame measured on a phone and recorded against the budget (700 ms floor device, 400 ms reference)
- Nothing but graph construction runs on the main thread before the first frame (StrictMode clean in debug)
- `-Pstudio.solo=mini` builds an app with no hub code reachable
- Release build shrinks, and `sizeReport` writes the download size

**Owner.** Supply the app name and applicationId if not yet done. Run the cold-start script on your phone and send back the two numbers it prints.

**Reads.** Part 4.8 (UI contracts), Part 6 (startup and size budgets), Law 4, Law 6

## P13.01 [U] :app: One activity, edge to edge

Depends on: P12.23, P10.21

Files:
- `app/src/main/kotlin/studio/app/StudioActivity.kt`
- `app/src/main/kotlin/studio/app/StudioApp.kt`
- `app/src/test/kotlin/studio/app/ManifestTest.kt`
- `app/src/main/AndroidManifest.xml`
- `app/src/main/res/values/themes.xml`

`StudioActivity` is the only activity. It enables edge-to-edge before `setContent`, uses the platform splash screen API with a plain background and the app icon (no custom splash activity), handles `orientation|screenSize|screenLayout|smallestScreenSize|keyboard|keyboardHidden|uiMode|density` itself so configuration changes never recreate it, and is locked to portrait on phones while remaining resizable on large screens. `StudioApp` does nothing in `onCreate` except create the `AppGraph` lazily; no library initialiser, no content provider and no `androidx.startup` entry may run before the first frame. The manifest exports only the launcher activity.

Done when:
- [JVM] `ManifestTest` parses the merged manifest: exactly one exported component, no provider, no receiver, no service, no permission
- [BUILD] debug build installs and shows the hub placeholder

## P13.02 [U] :app: The composition root

Depends on: P13.01, P10.12, P11.24

Files:
- `app/src/main/kotlin/studio/app/AppGraph.kt`
- `app/src/test/kotlin/studio/app/AppGraphTest.kt`

`AppGraph` is the one place where objects meet: dispatchers, wall clock, log sink, file spaces, settings store, pack source, pack cache, catalog loader, the plugin registries, and a `SessionFactory` that builds a `TitleSession` for a title id. Dependencies are passed through constructors; there is no service locator, no annotation processor and no global singleton except the graph held by the application. Everything is created lazily on first use and off the main thread where it touches disk. A `TestGraph` in the test source set swaps the Android pieces for in-memory ones.

Contract:
```kotlin
class AppGraph(context: Context) { val settings: SettingsStore; val packs: PackSource; val catalog: CatalogLoader; val plugins: Plugins; fun session(title: TitleId): SessionFactory }
```

Done when:
- [JVM] AppGraphTest: constructing the graph touches no file (recorded by a strict file-space spy); requesting the catalog loads it once; two requests return the same instance

## P13.03 [U] :app: Startup discipline

Depends on: P13.02

Files:
- `app/src/main/kotlin/studio/app/Startup.kt`
- `app/src/debug/kotlin/studio/app/StrictModeSetup.kt`
- `app/src/test/kotlin/studio/app/StartupTest.kt`

Define the startup sequence and guard it. Main thread before first frame: create the graph object, set content, compose the hub skeleton with placeholders. Background, in parallel: read settings, load the catalog, warm the pack reader's serializers, and if the last session was inside a title, begin loading that save. Add trace sections (`Trace.beginSection`) named `studio.startup.*` around each step and call `reportFullyDrawn()` when the hub shows real data. In debug builds enable StrictMode with penalty-death for disk and network on the main thread, so a violation fails loudly during development instead of shipping.

Done when:
- [JVM] StartupTest with the test graph: first composition completes with zero file-space calls on the test main dispatcher
- [DEV] launching the debug build ten times produces no StrictMode violation in logcat (pending-device)

## P13.04 [U] :ui:phone: Plugin contracts and registries

Depends on: P12.05, P11.24, P02.17

Files:
- `ui/phone/src/main/kotlin/studio/ui/phone/plugin/AppPlugin.kt`
- `ui/phone/src/main/kotlin/studio/ui/phone/plugin/SurfacePlugin.kt`
- `ui/phone/src/main/kotlin/studio/ui/phone/plugin/Plugins.kt`
- `ui/phone/src/test/kotlin/studio/ui/phone/PluginsTest.kt`

Define how the studio is extended without touching the shell. `AppPlugin`: a `kind` string (matched against a title's `AppDef.kind`), a default icon and label key, a composable `Screen(route, host)`, and a badge selector over session state. `SurfacePlugin`: a `kind` string (matched against the title's tool vocabulary and the built-in kinds `card`, `dialog`), and a composable `Surface(request, host)` that ends by calling `host.submit(target)` or `host.dismiss()`. `Plugins` holds two `Registry` values and is built once in `:app`. A title that names a kind with no registered plugin still runs: the app is omitted from the launcher with a logged warning and the tool falls back to the `card` surface.

Contract:
```kotlin
interface AppPlugin { val kind: String; @Composable fun Screen(route: AppRoute, host: PhoneHost) }; interface SurfacePlugin { val kind: String; @Composable fun Surface(request: SurfaceRequest, host: SurfaceHost) }
```

Done when:
- [JVM] PluginsTest: registering two plugins of the same kind fails at build with the kind named; an unknown tool kind resolves to the `card` plugin

## P13.05 [S] :app: Wiring the plugins

Depends on: P13.04

Files:
- `app/src/main/kotlin/studio/app/PluginWiring.kt`
- `app/src/test/kotlin/studio/app/PluginWiringTest.kt`

`PluginWiring.build()` registers the plugins that exist so far: placeholder app plugins for `chat`, `messages`, `files`, `ledger`, `evidence` and `recorder` (each a centred label until its phase replaces it) and the `card` and `dialog` surfaces as stubs. Later phases replace a stub by changing one line here. The test asserts that every app kind and tool kind used by any title under `titles/` is either registered or on an explicit "not yet built" list in this file, so a missing plugin is a decision, not an accident.

Done when:
- [JVM] PluginWiringTest: all kinds used by Tareekh, mini and the template are registered or listed as pending; the pending list shrinks to empty by Phase 22

## P13.06 [U] :app: Root state: hub, boot, phone

Depends on: P13.02

Files:
- `app/src/main/kotlin/studio/app/RootState.kt`
- `app/src/main/kotlin/studio/app/RootHost.kt`
- `app/src/test/kotlin/studio/app/RootStateTest.kt`

The top of the app is a three-state machine held in a plain state holder: `Hub`, `Booting(titleId)`, `InTitle(titleId, session)`. Transitions: open title, boot finished, boot failed (back to hub with a message), exit title (session closed and flushed), and restore after process death (the last state is in the saved instance state as a title id only; the session itself is rebuilt from the save file). System back from the hub leaves the app; from a title's home or lock screen it asks nothing and returns to the hub after flushing; predictive back shows the hub behind the phone as the gesture progresses.

Done when:
- [JVM] RootStateTest: the transition table is exhaustive (every state and event pair is handled without `else`); process-death restore with a saved title id re-enters `Booting`

## P13.07 [S] :ui:hub: Hub screen

Depends on: P13.06, P10.23, P12.24

Files:
- `ui/hub/src/main/kotlin/studio/ui/hub/HubScreen.kt`
- `ui/hub/src/main/kotlin/studio/ui/hub/HubState.kt`
- `ui/hub/src/test/kotlin/studio/ui/hub/HubShotsTest.kt`

The hub is the studio's shop window and the only screen that is allowed to look like an app rather than a phone. It shows a continue card for the last played title (cover, episode name, progress bar) and a shelf of all installed titles (cover, name, a line of status: new, in progress with episode number, finished). It uses the full window width on large screens with an adaptive grid. Empty, loading and error states are designed, not left to chance. It reads only `Catalog` and `Progress`; it never opens an episode pack.

Done when:
- [SHOT] `HubShots`: zero titles, two titles with different progress, six titles on `FoldOpen`, loading placeholders, in both themes

## P13.08 [S] :ui:hub: Title page

Depends on: P13.07

Files:
- `ui/hub/src/main/kotlin/studio/ui/hub/TitleScreen.kt`
- `ui/hub/src/test/kotlin/studio/ui/hub/TitleShotsTest.kt`

A title's page shows its banner, name, a spoiler-free paragraph, and the episode list: number, name and date for each episode the player has reached, a locked row with only the number for those ahead, and a state per row (not started, in progress, done). Actions: Play or Continue; from the overflow, restart the current episode and reset all progress, each behind a confirmation dialog that states plainly what will be lost. A content note slot shows the title's age guidance and themes from the manifest before first play.

Done when:
- [SHOT] `TitleShots`: untouched title, mid-episode 3 of 6, all done, and the two confirmation dialogs

## P13.09 [S] :ui:hub: Hub logic without a framework

Depends on: P13.07, P13.08

Files:
- `ui/hub/src/main/kotlin/studio/ui/hub/HubController.kt`
- `ui/hub/src/test/kotlin/studio/ui/hub/HubControllerTest.kt`

`HubController` is a plain class owned by the root host: it exposes `StateFlow<HubState>` built from the catalog loader and settings, and functions `open(title)`, `restartEpisode(title)`, `reset(title)`. It is kept across configuration changes by the activity not being recreated, and across process death by nothing: it reloads. No `ViewModel`, no navigation library: there are two hub screens and one argument.

Done when:
- [JVM] HubControllerTest: catalog changes after a title's save is reset are reflected in state; `open` emits the transition to boot exactly once even when tapped twice quickly

## P13.10 [U] :app: Booting a title

Depends on: P13.06, P10.08, P10.22

Files:
- `app/src/main/kotlin/studio/app/TitleBoot.kt`
- `app/src/test/kotlin/studio/app/TitleBootTest.kt`

Opening a title runs, off the main thread: read the title pack; build the theme from its phone profile; verify that every app kind and tool kind it names resolves; load the save through `Loader`; decode the current episode pack; create the `TitleSession`; start the director paused. The boot screen is the title's own: its wallpaper dimmed with the title name, no progress bar unless boot exceeds 600 ms. On failure the result is a typed reason shown on the hub in plain words (pack missing, pack damaged, needs a newer app). Budget: boot at most 900 ms on the floor device and 500 ms on the reference device, measured later by the benchmark module; under 120 ms on the JVM test.

Done when:
- [JVM] TitleBootTest: boots mini to a session in `PLAYING`; a missing episode pack returns `PackMissing`; a title requiring a newer engine API returns `NeedsNewerApp`
- [JVM] median boot of Tareekh at a mid-episode save under 120 ms, recorded

## P13.11 [S] :app: One session at a time

Depends on: P13.10

Files:
- `app/src/main/kotlin/studio/app/SessionHolder.kt`
- `app/src/test/kotlin/studio/app/SessionHolderTest.kt`

`SessionHolder` owns the single live `TitleSession`: it pauses the session when the activity stops and resumes it on start; flushes the save on stop with the 500 ms cap; closes the session when the player returns to the hub or when a different title is opened; and after process death rebuilds it from the save when the activity returns. It listens to memory-trim callbacks and forwards them to the pack cache and, later, to the image and 3D caches. A leaked session is a bug: the test asserts the old session's scope is cancelled before a new one starts.

Done when:
- [JVM] SessionHolderTest: stop then start pauses and resumes the director; opening a second title cancels the first session's scope and flushes its save first

## P13.12 [S] :ui:hub: Settings

Depends on: P13.09, P10.12

Files:
- `ui/hub/src/main/kotlin/studio/ui/hub/SettingsScreen.kt`
- `ui/hub/src/test/kotlin/studio/ui/hub/SettingsShotsTest.kt`

One settings screen reachable from the hub and from inside a phone through the shell: reading pace (normal, fast), auto-send on or off, haptics, three volume sliders, reduce motion, text size in three steps, quality (auto, low, high), and "reset all progress" per title. Each control writes through `SettingsStore` and takes effect immediately in a running session. Wording is plain and avoids game jargon; every control has a one-line explanation of what the player will notice.

Done when:
- [SHOT] `SettingsShots` in both themes and at scale 1.3
- [JVM] toggling auto-send in the screen changes the running session's director setting within one frame of the test clock

## P13.13 [S] :app: Debug menu

Depends on: P13.11, P11.14

Files:
- `app/src/debug/kotlin/studio/app/debug/DebugMenu.kt`
- `app/src/debug/kotlin/studio/app/debug/DebugIntents.kt`

Debug builds get a menu (three-finger long press, or an intent extra for scripts): jump to an episode with a chosen carry preset; set pace to instant; let the robot player take over with a policy and seed; show the world dump and the open interaction with its option results (the one place results are visible); show pack and save hashes; toggle the frame-time overlay; trigger a memory trim; and print `world hash` and `revealed seq` to logcat for the device scripts. None of this code exists in release builds, and the test of P13.21 proves it.

Done when:
- [BUILD] the release APK contains no class from the `debug` package
- [DEV] `adb shell am start` with the documented extra opens mini and auto-plays it to the end (pending-device)

## P13.14 [S] :ui:hub: When something goes wrong

Depends on: P13.10

Files:
- `ui/hub/src/main/kotlin/studio/ui/hub/Problems.kt`
- `ui/hub/src/test/kotlin/studio/ui/hub/ProblemsShotsTest.kt`

Design the unhappy paths as carefully as the happy ones. A title that fails to boot shows a card on the hub with one sentence and one action (try again; update the app; free some space). A story fault inside a title shows a full-screen notice in the title's style with "go back one step" (the session keeps the last good world) and "leave this episode"; it shows a short diagnostic id the player can read to support, never a stack trace. A save that was recovered from its backup, or an episode restarted by an update, shows a one-line toast once. No path ends in a system crash dialog.

Done when:
- [SHOT] `ProblemsShots`: the three boot failures, the fault screen, the two toasts

## P13.15 [S] :platform: Crash guard

Depends on: P13.11

Files:
- `platform/src/main/kotlin/studio/platform/CrashGuard.kt`
- `platform/src/test/kotlin/studio/platform/CrashGuardTest.kt`

Install a default uncaught-exception handler that, before delegating to the system handler, writes a small record to `files/crash/last.json`: time, app version, title and episode ids, the exception class and the top ten frames of our own packages, and the last twenty log lines above DEBUG. On next launch, if a record exists, the app starts in the hub instead of resuming the title, offers to continue, and in debug builds shows the record. Two crashes within one minute of launch switch on safe mode: effects off, 3D off, quality low. No third-party crash SDK and no network in Book 1.

Done when:
- [JVM] CrashGuardTest: a thrown exception produces a record with the expected fields and no story text; two quick crashes set safe mode; a normal exit clears the counter

## P13.16 [S] :app: Windows, orientation, resizing

Depends on: P13.01, P12.24

Files:
- `app/src/main/kotlin/studio/app/WindowPolicy.kt`
- `app/src/test/kotlin/studio/app/WindowPolicyTest.kt`

Apply one policy and test it: phones are portrait; on windows at least 600 dp wide the hub is free to rotate and the phone stays a centred portrait column inside `PhoneFrame`; multi-window and free-form resizing never recreate the activity and never restart a session; folding and unfolding keeps the same screen and scroll position. Declare `resizeableActivity` and the supported aspect ratios so that no device letterboxes or pillarboxes the app itself. The earlier game's problem on the Fold (working only when closed) must be impossible here by construction.

Done when:
- [JVM] WindowPolicyTest under Robolectric: changing the configuration from 412 by 915 dp to 840 by 900 dp and back keeps the same session object and the same route

## P13.17 [S] :platform: Small system integrations

Depends on: P13.11

Files:
- `platform/src/main/kotlin/studio/platform/SystemHooks.kt`
- `platform/src/test/kotlin/studio/platform/SystemHooksTest.kt`

Keep the screen on while a title is in the foreground and the director is not idle for more than two minutes (a reader should not have the phone dim mid-scene; an abandoned phone should sleep). Report device facts once through `DeviceInfo`: total RAM, RAM class, refresh rates, Android version, GPU string when available, and whether the system's reduce-animations setting is on. Request no runtime permission in Book 1. Ask for audio focus only when sound actually plays (wired in Phase 23).

Done when:
- [JVM] SystemHooksTest: the keep-screen-on flag follows the director state with the two-minute rule in virtual time; `DeviceInfo` reads sane values under Robolectric

## P13.18 [S] :app: Internal deep links

Depends on: P13.06

Files:
- `app/src/main/kotlin/studio/app/Links.kt`
- `app/src/test/kotlin/studio/app/LinksTest.kt`

Accept one internal URI form, `studio://title/<id>` with an optional `episode` parameter, through an explicit intent to the launcher activity; it opens that title's page, or the hub with a message when the title is not installed. The scheme is not exported to the browser in Book 1. This is the hook that notifications and store listings will use later, built now so the root state machine has the entry point from the start.

Done when:
- [JVM] LinksTest: a valid link reaches `TitleScreen` state for that id; an unknown id lands on the hub with the "not installed" message; a malformed URI is ignored

## P13.19 [S] :app: Icon, name, splash

Depends on: P13.01, P01.23

Files:
- `app/src/main/res/mipmap-anydpi-v26/ic_launcher.xml`
- `app/src/main/res/drawable/ic_launcher_foreground.xml`
- `app/src/main/res/values/strings.xml`

Provide an adaptive launcher icon with foreground, background and monochrome layers as vector drawables (a plain placeholder mark until the owner supplies art), the app label from `studio.appName`, and the splash theme using the same icon on the surface colour. These are the only resources in `:app` besides the backup rules; all other visuals are code. The placeholder must be obviously a placeholder so it cannot ship by accident: the release identity check of P01.23 also fails while the placeholder icon's marker string is present.

Done when:
- [BUILD] `:app:lintDebug` reports no icon warnings
- [BUILD] `bundleRelease` fails with "replace the placeholder icon" until the marker is removed

## P13.20 [S] :app: Solo builds: one title, no hub

Depends on: P13.06

Files:
- `app/build.gradle.kts`
- `app/src/main/kotlin/studio/app/SoloRoot.kt`
- `app/src/test/kotlin/studio/app/SoloRootTest.kt`

The same code must be able to ship a single game as its own app. With `-Pstudio.solo=<titleId>` the build compiles only that title into assets, sets a build constant read by the root host, and starts in `Booting(titleId)`; system back from the phone's home leaves the app. The hub module is not on the classpath of a solo build (a variant-specific dependency), so its code and resources are absent from the APK, not merely unreachable. This keeps both business options open: a studio app with many games, or one listing per game.

Done when:
- [BUILD] `./gradlew :app:assembleDebug -Pstudio.solo=mini` succeeds and `apkanalyzer` finds no class under `studio.ui.hub`
- [JVM] SoloRootTest: the root state starts in `Booting(mini)`

## P13.21 [U] :app: Shrinking and keep rules

Depends on: P13.13, P13.20

Files:
- `app/proguard-rules.pro`
- `build-logic/convention/src/main/kotlin/CheckReleaseContentsTask.kt`

Release builds use R8 in full mode with resource shrinking. Keep rules are added only with a written reason; expected to be needed: none for kotlinx-serialization (its plugin emits what it needs), none for Compose. Strip `Log.d` and `Log.v` calls and the engine's debug invariant checks with `-assumenosideeffects`. Task `checkReleaseContents` inspects the release APK and fails if it contains: any class from a `debug` or `gallery` package; any test fixture title (`mini`, `_template`) unless explicitly requested; any file from a `builders/` folder; any string from the genericity seed list outside title packs; or a development-mode pack.

Done when:
- [BUILD] `./gradlew :app:checkReleaseContentsRelease` passes on a release build signed with a throwaway key
- [BUILD] deliberately adding the mini title to a release build fails the task

## P13.22 [U] build-logic: Size report

Depends on: P13.21

Files:
- `build-logic/convention/src/main/kotlin/SizeReportTask.kt`
- `docs/size-budget.md`

Task `sizeReport` builds the release bundle, runs `bundletool` to compute the download size for an arm64 device and for an armeabi-v7a device, and writes `build/reports/size.md`: total, then a table by category (dex, native libraries per library, resources, assets per title, other) and the ten largest files. `docs/size-budget.md` records the budget from Part 6 (base app at most 15 MB download on arm64 including at most 6.5 MB for the 3D stack; each episode's media at most 8 MB on average) and the measured history, one line per phase. The task fails only from Phase 25 on; until then it reports.

Done when:
- [BUILD] `./gradlew sizeReport` writes the report; the base size without any title assets is recorded in the ledger

## P13.23 [S] :app: Boot test on the JVM

Depends on: P13.10, P13.07, P11.14

Files:
- `app/src/test/kotlin/studio/app/BootFlowTest.kt`
- `app/src/test/kotlin/studio/app/HubFlowShotsTest.kt`

A Robolectric Compose test launches `StudioActivity` with the test graph and walks the real path: hub shows two titles; tap mini; boot screen; the phone root is composed (for now a placeholder that prints the title name and "locked"); system back returns to the hub; the continue card now names mini. A second test does the same after simulating process death between boot and back. These tests grow in later phases as the placeholder becomes the real phone, and they are the first thing to run when something feels wrong.

Done when:
- [JVM] BootFlowTest passes both walks
- [SHOT] `HubFlowShots` captures hub, title page and boot screen for mini and Tareekh

## P13.24 [S] :ui:hub: Hub polish

Depends on: P13.07, P12.06

Files:
- `ui/hub/src/main/kotlin/studio/ui/hub/HubMotion.kt`
- `ui/hub/src/test/kotlin/studio/ui/hub/HubMotionShotsTest.kt`

Three touches of finish that cost little: the selected cover scales with `press` and plays the `tick` haptic; opening a title uses a shared-bounds transition from the cover to the boot screen's wallpaper (with a simple cross-fade under reduce motion); the continue card's progress bar animates to its value once when the hub appears. Covers load through a slot the image module fills later and show a token-coloured placeholder with the title's initial until then. No parallax or shader effects here yet; they arrive with the effects phase behind the same interfaces.

Done when:
- [SHOT] `HubMotionShots`: frame strips of the cover-to-boot transition at 0, 120 and 300 ms, and the reduce-motion variant

## P13.25 [S] :app: Phase 13 gate and the cold-start script

Depends on: P13.23, P13.22, P13.03

Files:
- `tools/device/cold-start.sh`
- `docs/book1/phase-13-report.md`
- `docs/ledger.csv`

Write `tools/device/cold-start.sh`: install the benchmark variant, force-stop, drop caches where permitted, run `am start -W` ten times and print the median `TotalTime`, then do the same for opening the mini title through the debug intent and print the median time to the log line "title ready". Report JVM results (boot test, startup spy, sizes) and state the device numbers as pending until the owner runs the script; when he does, record them beside the budgets of Part 6. If the floor budget is missed by more than 20 percent, list the three largest startup trace sections before touching any code.

Done when:
- [BUILD] `gate` green
- [DEV] cold start and title boot medians recorded against budget (pending-device)
- [DOC] report with sizes, test results and the pending-device list
