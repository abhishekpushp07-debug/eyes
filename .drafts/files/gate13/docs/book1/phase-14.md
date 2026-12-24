# Phase 14: The phone itself: status bar, home screen, apps and navigation

**Goal.** Build the fictional phone's operating system: a status bar that shows story time, a home screen with the title's apps, the way apps open and close, the back gesture, the scene layer for moments off the phone, and the host services every app plugin relies on. All of it is generic: which apps exist and what they are called comes from the title.

**After this phase.** Booting a title shows a working phone: unlock placeholder, home screen with the title's app icons and badges, apps that open with a spring from their icon and close back into it, a status bar clock that follows the story, and narration scenes that take over the screen when the story leaves the phone. The apps themselves are still placeholders.

**Exit gate**

- Robolectric navigation suite: home, open app, back, home, predictive-back cancel, state restored after process death
- Screenshots of home, status bar, scene layer, dialog and shade in both themes match goldens
- Opening or closing an app recomposes neither the home grid nor the status bar (recomposition counters)
- The shell contains no title word and no app-specific code (genericity guard plus module graph)

**Reads.** Part 4.8 (PhoneHost, routes), Part 7.3 (contexts), docs/design.md, Law 1

## P14.01 [U] :ui:phone: Phone UI state and its reducer

Depends on: P13.10, P13.04

Files:
- `ui/phone/src/main/kotlin/studio/ui/phone/shell/PhoneUiState.kt`
- `ui/phone/src/main/kotlin/studio/ui/phone/shell/PhoneReducer.kt`
- `ui/phone/src/test/kotlin/studio/ui/phone/PhoneReducerTest.kt`

The shell's own state is small and separate from story state: `PhoneUiState(locked, stack: PersistentList<PhoneRoute>, overlay: Overlay?, scene: SceneUi?)`. It changes only through `PhoneReducer.reduce(state, action)` with actions `Unlock`, `Lock`, `OpenApp(appId, route)`, `Push(route)`, `Back`, `Home`, `ShowOverlay`, `HideOverlay`, `EnterScene`, `LeaveScene`. The reducer is a pure function with an exhaustive `when`; the composables only render state and send actions. The current route decides the context reported to the session with `Intent.Focus`, in one place.

Contract:
```kotlin
sealed interface PhoneRoute { data object Home : PhoneRoute; data class App(val app: AppId, val route: AppRoute) : PhoneRoute }; object PhoneReducer { fun reduce(state: PhoneUiState, action: PhoneAction): PhoneUiState }
```

Done when:
- [JVM] PhoneReducerTest: a table of 20 action sequences with expected stacks; `Back` on `Home` is reported as "leave title", not handled silently; the function never throws for any action in any state (seeded random sequences)

## P14.02 [U] :ui:phone: Navigator and predictive back

Depends on: P14.01

Files:
- `ui/phone/src/main/kotlin/studio/ui/phone/shell/PhoneNavigator.kt`
- `ui/phone/src/main/kotlin/studio/ui/phone/shell/BackHandling.kt`
- `ui/phone/src/test/kotlin/studio/ui/phone/BackHandlingTest.kt`

`PhoneNavigator` is the interface apps receive: `open(app, route)`, `push(route)`, `back()`, `home()`, `showSurface(request)`. Back is handled with the platform's predictive back API: while the gesture is in progress the shell shows the destination behind the current screen and scales the current one, and commits or cancels with the gesture. Order of back targets: an open overlay, then the app's own inner stack, then the app to home, then home to the hub (handled by the root). An overlay that the story requires an answer to consumes back without closing and pulses once.

Done when:
- [JVM] BackHandlingTest: back order over a stack of overlay, inner route, app, home; a cancelled predictive back leaves the state unchanged; a required dialog is not dismissed by back

## P14.03 [U] :ui:phone: PhoneHost: what every app is given

Depends on: P14.02, P09.24

Files:
- `ui/phone/src/main/kotlin/studio/ui/phone/plugin/PhoneHost.kt`
- `ui/phone/src/test/kotlin/studio/ui/phone/PhoneHostTest.kt`

`PhoneHost` is the single object passed to app and surface plugins: the session's selector flows; `intent(Intent)`; the navigator; the title's manifest, cast and lexicon; `cue(id)` to request sound and haptics; renderer registries; `DeviceTier`; and an `ImageSlot` and `AudioSlot` that later modules fill. Plugins must not reach around it for a context, an application or a global. It is an interface with stable members so that passing it does not defeat skipping, and its test double in `:ui:testkit` is what plugin screenshot tests use.

Contract:
```kotlin
@Stable interface PhoneHost { val session: SessionSelectors; val nav: PhoneNavigator; val title: TitlePack; val lex: Lexicon; fun intent(intent: Intent); fun cue(id: String) }
```

Done when:
- [JVM] PhoneHostTest: a fake plugin screen composed with the test host can read a selector, send an intent and navigate; the Compose report marks `PhoneHost` parameters as stable

## P14.04 [S] :ui:phone: Surface host for tools and decision sheets

Depends on: P14.03

Files:
- `ui/phone/src/main/kotlin/studio/ui/phone/plugin/SurfaceHost.kt`
- `ui/phone/src/main/kotlin/studio/ui/phone/shell/SurfaceLayer.kt`
- `ui/phone/src/test/kotlin/studio/ui/phone/SurfaceLayerTest.kt`

Tool surfaces and decision sheets appear above apps without being apps. `SurfaceRequest(interaction: InteractionView, style: SHEET or FULL)` is shown in the overlay host; the plugin registered for the interaction's presentation or tool kind draws it and finishes with `submit(target)`, `choose(optionIndex)` or `dismiss()`, which the layer turns into session intents. While a surface is open the player may still move around the phone when the surface style allows (a search tool must let the player open chats); the layer then shrinks to a pinned prompt bar at the top and can be restored. Only one surface exists at a time.

Done when:
- [JVM] SurfaceLayerTest: a request with an unknown tool kind is drawn by the `card` plugin; `choose` sends `Intent.Play(Choose)`; minimising keeps the prompt bar visible over the home screen

## P14.05 [S] :ui:phone: Status bar that tells story time

Depends on: P14.03, P12.14

Files:
- `ui/phone/src/main/kotlin/studio/ui/phone/shell/StatusBar.kt`
- `ui/phone/src/test/kotlin/studio/ui/phone/StatusBarShotsTest.kt`

The in-fiction status bar sits under the device's real one: story clock in 24-hour form, carrier text and battery level from the title's phone profile (battery falls one percent per story half hour within an episode, never below 5), signal and wifi glyphs, and small indicators. It reads only the `storyClock` selector, so it recomposes once per story minute and never on a message. When the next timed item is far ahead the clock advances minute by minute during the wait instead of jumping. Tapping it does nothing; pulling down opens the shade.

Done when:
- [SHOT] `StatusBarShots`: 06:00 with full battery, 23:42 at 61 percent, with one and with three indicators, in both themes
- [JVM] revealing 30 messages within one story minute recomposes the status bar once

## P14.06 [S] :ui:phone: Home screen and app icons

Depends on: P14.03, P13.05

Files:
- `ui/phone/src/main/kotlin/studio/ui/phone/shell/HomeScreen.kt`
- `ui/phone/src/main/kotlin/studio/ui/phone/shell/AppIcon.kt`
- `ui/phone/src/test/kotlin/studio/ui/phone/HomeShotsTest.kt`

The home screen draws the title's wallpaper, a grid of app icons in the manifest's order, a dock, and under the icons the labels from the manifest. Each icon comes from the title's asset when given, else from the plugin's default vector on a token-coloured squircle. Badges come from each plugin's badge selector. An app the title lists but that has no plugin is not drawn. Icons use `Pressable`; a long press does nothing (no jiggle mode, no uninstall, unless the story asks through an action interaction). The grid is static content and must not recompose when a badge changes: badges are separate small composables.

Done when:
- [SHOT] `HomeShots`: Tareekh's apps with badges 0, 3 and 12, mini's apps, both themes, `PhoneSmall` and `PhoneTall`
- [JVM] a badge change recomposes one badge and nothing else (counter)

## P14.07 [U] :ui:phone: Opening and closing apps

Depends on: P14.06, P12.06

Files:
- `ui/phone/src/main/kotlin/studio/ui/phone/shell/AppTransitions.kt`
- `ui/phone/src/test/kotlin/studio/ui/phone/AppTransitionsTest.kt`
- `ui/phone/src/test/kotlin/studio/ui/phone/AppTransitionsShotsTest.kt`

Opening an app scales and fades its window from the icon's bounds to full size with the `appOpen` spring; closing reverses toward the icon. The animation is driven by one `Animatable` read only inside `graphicsLayer` blocks, so no frame of it recomposes or re-lays-out anything. It is interruptible: back during opening reverses from the current value with the current velocity. The app's content starts composing at the first frame of the animation, and the outgoing screen stops composing when hidden. With reduce motion it is a 100 ms cross-fade.

Done when:
- [SHOT] `AppTransitionsShots`: frame strips at 0, 80, 160 and 320 ms for open and close
- [JVM] AppTransitionsTest: during the transition the app content and home grid recomposition counters do not increase after their first composition

## P14.08 [S] docs: No recents, no multitasking

Depends on: P14.02

Files:
- `docs/decisions/ADR-0007-shell-scope.md`

Record what the fictional operating system deliberately does not do, so nobody adds it by habit: no recent-apps view, no split screen inside the phone, no settings app with fake toggles, no app drawer, no widgets on the home screen in Book 1, no rotating the fictional phone. Each of these costs build time, test surface and frame budget and adds nothing to the story. What exists: lock screen, home, apps, shade, dialogs, scene layer. A title that needs more must make the case in an ADR.

Done when:
- [DOC] ADR-0007 exists with the list and the reason for each omission in one line

## P14.09 [S] :ui:phone: Gesture area and system gesture conflicts

Depends on: P14.02, P12.23

Files:
- `ui/phone/src/main/kotlin/studio/ui/phone/shell/GestureArea.kt`
- `ui/phone/src/test/kotlin/studio/ui/phone/GestureAreaTest.kt`

The fictional phone has a home pill at the bottom: a tap or short swipe up goes home (inside a title, never out of it), drawn above the device's own gesture area with enough separation that the two are not confused. Declare system gesture exclusion rects only for horizontal swipes on message bubbles (the swipe-to-prove gesture) and never for more than the platform's limit of 200 dp of edge height. With three-button navigation the pill is still drawn and the device back button maps to the shell's back.

Done when:
- [JVM] GestureAreaTest: the exclusion rects reported for a chat screen stay within 200 dp per edge; a swipe up on the pill emits `Home`

## P14.10 [U] :ui:phone: The scene layer

Depends on: P14.03, P09.08

Files:
- `ui/phone/src/main/kotlin/studio/ui/phone/scene/SceneLayer.kt`
- `ui/phone/src/main/kotlin/studio/ui/phone/scene/SceneUi.kt`
- `ui/phone/src/test/kotlin/studio/ui/phone/SceneLayerTest.kt`
- `ui/phone/src/test/kotlin/studio/ui/phone/SceneShotsTest.kt`

When the story leaves the phone (a scene context), the scene layer covers the whole phone: the place name and story time at the top, then narration beats appearing one at a time; a tap reveals the next beat (it calls `hurry`), and the layer never auto-advances faster than the director allows. Pins granted in a scene drop into a small tray at the bottom. Choices and tools raised in a scene open as surfaces above it. When the story returns to a thread the layer fades and the phone is where the player left it, with the new notice waiting. The backdrop is an interface (`SceneBackdrop`): for now a dimmed, blurred wallpaper; later an image or a 3D scene per place without changing this layer.

Done when:
- [SHOT] `SceneShots`: Episode 4's opening scene after one, three and all beats, and a scene with a pin in the tray
- [JVM] SceneLayerTest with a scripted session: entering a scene raises the layer without a notice, leaving restores the previous route

## P14.11 [S] :ui:phone: Narration inside conversations

Depends on: P14.10

Files:
- `ui/phone/src/main/kotlin/studio/ui/phone/scene/NarrationCard.kt`
- `ui/phone/src/test/kotlin/studio/ui/phone/NarrationCardShotsTest.kt`

Narration that occurs within a thread (a line about something done on the phone, or a reply kept as narration) is drawn as a card in the conversation: serif italic, low-emphasis surface, no avatar and no tail, full width minus margins, beats separated by a thin rule and revealed one at a time. It must be unmistakably not a message from anyone. Player actions are drawn as a small right-aligned line in the label style. Both components live here so that every app uses the same look.

Done when:
- [SHOT] `NarrationCardShots`: one beat, four beats with two revealed, a beat with quoted speech, and a player action line

## P14.12 [S] :ui:phone: Telling the session what the player is looking at

Depends on: P14.01, P09.08

Files:
- `ui/phone/src/main/kotlin/studio/ui/phone/shell/FocusReporter.kt`
- `ui/phone/src/test/kotlin/studio/ui/phone/FocusReporterTest.kt`

Exactly one component reports focus. `FocusReporter` observes the shell state and the activity lifecycle and sends `Intent.Focus(ctx)` when the visible context changes: a thread route gives that thread, an app's main screen gives the app context, the scene layer gives the scene, home, lock screen and the hub give none. It reports "none" when the activity is not resumed, when an overlay fully covers the context, and while an app-open transition is in its first half. Reports are de-duplicated. Apps never send focus themselves.

Done when:
- [JVM] FocusReporterTest: opening a thread, covering it with a full surface, minimising the surface, going home and backgrounding the activity yield the expected five focus values, with no duplicates

## P14.13 [S] :ui:phone: Wallpaper

Depends on: P14.06

Files:
- `ui/phone/src/main/kotlin/studio/ui/phone/shell/Wallpaper.kt`
- `ui/phone/src/test/kotlin/studio/ui/phone/WallpaperShotsTest.kt`

Draw the title's wallpaper behind home and lock screens, cropped to fill, decoded once at the window's size and kept as one bitmap. Without an asset, draw a quiet two-stop gradient from the title's tokens. The lock screen dims it by a token amount. On large screens the same bitmap, blurred and dimmed, fills the area around the phone frame. The component exposes a slot for a depth map so the effects phase can add parallax without changes here.

Done when:
- [SHOT] `WallpaperShots`: gradient fallback and an image wallpaper, on home and lock, phone and `FoldOpen`

## P14.14 [S] :ui:phone: System dialogs and action prompts

Depends on: P14.04, P12.11

Files:
- `ui/phone/src/main/kotlin/studio/ui/phone/shell/SystemPrompts.kt`
- `surfaces/src/main/kotlin/studio/surfaces/DialogSurface.kt`
- `ui/phone/src/test/kotlin/studio/ui/phone/SystemPromptsShotsTest.kt`

Implement the `dialog` surface: an interaction presented as `DIALOG` appears as the fictional operating system's own dialog (app icon and name, the prompt, two or three actions from the options). It is modal, required, and styled by tokens to look like the system, not like the app beneath. Register it in the plugin wiring in place of the stub. This is how Episode 1's keyboard-permission request is performed. Action interactions that have a system form (an app being installed, an uninstall confirmation) use the same component with a different header.

Done when:
- [SHOT] `SystemPromptsShots`: a two-action permission dialog with long body text and a three-action prompt
- [JVM] choosing an action sends the matching `Choose` and closes the dialog

## P14.15 [S] :ui:phone: Notification shade

Depends on: P14.05

Files:
- `ui/phone/src/main/kotlin/studio/ui/phone/shell/Shade.kt`
- `ui/phone/src/test/kotlin/studio/ui/phone/ShadeShotsTest.kt`

Pulling down from the status bar opens the shade: the story date, then the outstanding notices grouped by context, newest first, each a `Banner` row; tapping one routes to its context. There are no quick-setting tiles. The shade and the lock screen read the same notices selector, so they can never disagree. With no notices it shows one quiet line from the lexicon. The pull uses the sheet spring in reverse and follows the finger.

Done when:
- [SHOT] `ShadeShots`: empty, three notices from two contexts, and a half-pulled frame

## P14.16 [S] :ui:phone: Status indicators driven by title data

Depends on: P14.05, P03.09

Files:
- `ui/phone/src/main/kotlin/studio/ui/phone/shell/Indicators.kt`
- `ui/phone/src/test/kotlin/studio/ui/phone/IndicatorsTest.kt`

A title can declare small status-bar indicators in its manifest: an icon id, a label for accessibility, and a condition (a flag expression evaluated by the engine and exposed as a boolean selector, or "always"). The shell draws whichever are on. This is a generic mechanism; Tareekh uses it for an indicator that appears once a certain app has been granted a permission. The condition is evaluated in the engine and only the boolean crosses to the UI, so the UI still never sees flags.

Done when:
- [JVM] IndicatorsTest: an indicator bound to a flag appears after the choice that sets it and survives a save and load

## P14.17 [S] :ui:phone: A keyboard that is watched, not used

Depends on: P14.03

Files:
- `ui/phone/src/main/kotlin/studio/ui/phone/shell/GhostKeyboard.kt`
- `ui/phone/src/test/kotlin/studio/ui/phone/GhostKeyboardShotsTest.kt`

The player never types messages, but the story shows the protagonist typing and deleting. `GhostKeyboard` is a non-interactive drawing of a phone keyboard, shown under the composer while the director is in `Composing` or `DraftGhost`, with the key for each typed character flashing. It is a single `Canvas` with pre-measured key rectangles and no per-key composables. A title can label it (its name appears on the space bar) or switch it off. Under reduce motion keys do not flash.

Done when:
- [SHOT] `GhostKeyboardShots`: rest, a key lit, with a title label
- [JVM] typing 40 characters recomposes nothing above the canvas (counter)

## P14.18 [S] :ui:phone: The real keyboard, for search only

Depends on: P14.03, P12.23

Files:
- `ui/phone/src/main/kotlin/studio/ui/phone/shell/ImeSupport.kt`
- `ui/phone/src/test/kotlin/studio/ui/phone/ImeSupportTest.kt`

The one place the player types is a search field. Handle the device keyboard properly: the field's container follows the keyboard's animated insets frame by frame (no jump), the content above scrolls to keep the field visible, back closes the keyboard before anything else, and the ghost keyboard is never shown at the same time. Set input options to no personalised learning and no suggestions strip where the IME honours it, since story words should not enter the player's dictionary.

Done when:
- [JVM] ImeSupportTest under Robolectric with simulated IME insets: the field stays above the inset at three inset heights; back with the IME visible hides it and leaves the route unchanged

## P14.19 [S] :ui:phone: Sounds and touches of the shell

Depends on: P14.03, P12.07, P12.08

Files:
- `ui/phone/src/main/kotlin/studio/ui/phone/shell/ShellCues.kt`
- `ui/phone/src/test/kotlin/studio/ui/phone/ShellCuesTest.kt`

Map shell events to cue tokens in one table and nowhere else: app open and close (none by default: real phones are silent here), unlock (`ui.unlock` with `soft`), lock, home, shade open, dialog shown (`tick`). Cues are requested through `PhoneHost.cue` and are rate-limited to one of each kind per 80 ms so that a burst cannot machine-gun the vibration motor. A title can override the table in its phone profile.

Done when:
- [JVM] ShellCuesTest: ten unlock events in 100 ms request the cue twice; a title override replaces one entry and leaves the rest

## P14.20 [S] :ui:phone: Restoring the phone after the process is killed

Depends on: P14.01, P10.11

Files:
- `ui/phone/src/main/kotlin/studio/ui/phone/shell/ShellRestore.kt`
- `ui/phone/src/test/kotlin/studio/ui/phone/ShellRestoreTest.kt`

The route stack and lock state are part of the save's view state, written with every change (debounced by the autosave). When a session is rebuilt, the shell starts from the saved stack, validated against the current title (a route to a thread that no longer exists falls back to home). Scroll positions inside apps are restored by the apps from their own anchors. The result: after the system kills the app in the background, the player returns to the same screen.

Done when:
- [JVM] ShellRestoreTest: save with the stack home, chat, thread; rebuild; the first frame shows that thread; an invalid thread id falls back to home without error

## P14.21 [S] :ui:phone: Transitions that cost nothing

Depends on: P14.07

Files:
- `ui/phone/src/test/kotlin/studio/ui/phone/ShellPerfTest.kt`
- `docs/shell-performance.md`

Write down and test the performance rules of the shell. Every shell animation changes only `graphicsLayer` properties (alpha, scale, translation), read from animation state inside the layer block. No animation changes size, padding or text. Screens that are fully covered are not composed. The test drives each transition with the test clock and asserts recomposition counters stay flat after the first frame for the home grid, status bar, wallpaper and the app content. Add trace sections `studio.shell.*` used later by the benchmarks.

Done when:
- [JVM] ShellPerfTest: counters flat for the four components across open, close, shade and overlay transitions
- [DOC] `shell-performance.md` lists the rules in ten lines

## P14.22 [S] :ui:phone: Shell screenshots

Depends on: P14.15, P14.14, P14.10

Files:
- `ui/phone/src/test/kotlin/studio/ui/phone/ShellShotsTest.kt`

Full-screen goldens of the assembled shell with the test host and a scripted session at fixed points: home with badges; home with a floating notice placeholder; an app placeholder open; the shade; the permission dialog over a chat placeholder; the scene layer; each on `PhoneTall` in both themes and on `PhoneSmall` at font scale 1.3. These catch what component goldens cannot: overlaps, inset mistakes and z-order errors.

Done when:
- [SHOT] `ShellShots` verifies 16 full-screen goldens

## P14.23 [S] :ui:phone: Navigation tests

Depends on: P14.20, P14.12

Files:
- `ui/phone/src/test/kotlin/studio/ui/phone/ShellNavigationTest.kt`

Robolectric Compose tests of behaviour through semantics, not coordinates: from home open each registered app and return; push an inner route and back out; open the shade and choose a notice; show a required dialog and try to leave; start a predictive back and cancel; rotate and resize the window between steps; kill and restore. Each step asserts the route, the reported focus and that the session's world hash is unchanged by pure navigation.

Done when:
- [JVM] ShellNavigationTest: all scripted walks pass; the journal length is the same before and after

## P14.24 [S] :ui:phone: Folding and tablets in the shell

Depends on: P14.22, P13.16

Files:
- `ui/phone/src/test/kotlin/studio/ui/phone/ShellLargeScreenShotsTest.kt`

Verify the shell inside `PhoneFrame` on large and changing windows: the phone column keeps its proportions; the shade, dialogs and scene layer stay inside the column; touch outside the column does nothing; unfolding mid-transition does not restart the animation or lose the overlay. Display cutouts and rounded corners on the inner fold display are respected through the inset helpers.

Done when:
- [SHOT] `ShellLargeScreenShots` on `FoldOpen` and the tablet config for home, shade and scene

## P14.25 [S] :ui:phone: Phase 14 gate

Depends on: P14.21, P14.23, P14.24

Files:
- `docs/book1/phase-14-report.md`
- `docs/ledger.csv`

Report: navigation suite results; recomposition counters for each transition; the number of public types in `:ui:phone` (the plugin contracts are part of the studio's promise to future titles, so list them); goldens count. Confirm by search that `:ui:phone` contains no reference to any specific app plugin class and no title word. Demonstrate with the mini title and with Tareekh that the two home screens differ only through their manifests.

Done when:
- [BUILD] `gate` green
- [DOC] report with the figures and two home-screen images side by side
