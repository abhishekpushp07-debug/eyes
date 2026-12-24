# Phase 12: The look and feel kit: tokens, motion, haptics and components

**Goal.** Build the visual and tactile vocabulary once, with no Material library and no bundled font, so that every screen after this is assembled from parts that are already fast, accessible and themeable per title. "Like butter" starts here: every component is measured for recomposition and drawn without allocation.

**After this phase.** A debug gallery shows every colour, type style, motion curve, haptic and component in light and dark, at two font sizes and on three screen shapes. Each is pinned by a screenshot test that runs on the JVM. A title can restyle the whole phone by changing token values in its manifest.

**Exit gate**

- All gallery screenshots match their goldens in every configuration
- Compose compiler report: 0 unstable parameters in public composables of `:ui:kit`
- Every text colour pair meets WCAG AA contrast (asserted in a test)
- `:ui:kit` depends on no Material artifact and ships no font or bitmap
- Layouts hold at font scale 1.5 with no clipped text in the gallery

**Reads.** Part 6 (frame budgets), Part 4.8 (UI contracts), Law 5, Law 6, docs/compose-stability.md

## P12.01 [S] docs: Design direction on one page

Depends on: P11.25

Files:
- `docs/design.md`

Write the brief that every visual decision is tested against. The player is holding someone's phone: the interface must look like a real, current Android phone that a lawyer in Mumbai would own, not like a game. Restraint creates dread: dark surfaces, one accent colour, system fonts, no decoration that a real messenger would not have. Emotion comes from timing, sound, vibration and what is said, never from chrome. Three rules follow: nothing on screen may look like a game menu while a title is running; every animation must be explainable as something a phone does; and a title may change colours, wallpaper and labels but not the laws of motion and touch, which are the studio's signature.

Done when:
- [DOC] `docs/design.md` exists, at most 50 lines, with the three rules and one paragraph each on colour, type, motion, sound and touch

## P12.02 [U] :ui:kit: Colour tokens and title overrides

Depends on: P12.01, P03.10

Files:
- `ui/kit/src/main/kotlin/studio/ui/kit/tokens/Colors.kt`
- `ui/kit/src/main/kotlin/studio/ui/kit/tokens/TokenNames.kt`
- `ui/kit/src/test/kotlin/studio/ui/kit/ColorsTest.kt`

Define colour roles, not colours: surface tiers 0 to 3, on-surface high, medium and low, outline, accent, on-accent, danger, bubble-in, bubble-out, on-bubble-in, on-bubble-out, pill, link, proof-right, proof-partial, proof-wrong, pin, paper, on-paper, scrim. Provide a dark and a light set as immutable `ColorTokens` values. `TokenNames` is the list of role names a title's `PhoneProfile.theme` may override; `ColorTokens.withOverrides(map)` returns a new set and reports unknown names and unparsable values as problems. Colours are stored as packed longs; no `Color` allocation happens during drawing.

Contract:
```kotlin
@Immutable data class ColorTokens(val surface0: Color, ..., val scrim: Color) { fun withOverrides(overrides: Map<String, String>): Checked<ColorTokens> }
```

Done when:
- [JVM] ColorsTest: every text role against the surfaces it is used on has contrast at or above 4.5 to 1 in both sets (the pairs are listed in the test); an override of `accent` changes only that role; an unknown role name is a warning

## P12.03 [S] :ui:kit: Type scale with system fonts

Depends on: P12.02

Files:
- `ui/kit/src/main/kotlin/studio/ui/kit/tokens/Type.kt`
- `ui/kit/src/test/kotlin/studio/ui/kit/TypeTest.kt`
- `ui/kit/src/test/kotlin/studio/ui/kit/TypeShotsTest.kt`

Use the device's own fonts: the default sans family for interface and chat (so the phone feels like the player's phone and costs zero bytes), the system monospace family for typed documents and the system serif for narration. Define the scale as immutable `TextStyle` values: title, header, body (chat messages, 16 sp), body-small, meta (times and ticks, 11 sp), label, mono, narration. Line heights are fixed per style so that bubble heights are predictable before text is measured. Emoji use the platform emoji font with `androidx.emoji2` providing newer glyphs where the system lacks them; that library is the only font-related dependency.

Done when:
- [SHOT] `TypeShots` renders every style in light and dark at font scales 1.0, 1.3 and 1.5
- [JVM] TypeTest: no style has an unspecified line height; body at scale 1.5 is 24 sp

## P12.04 [S] :ui:kit: Spacing, shape, elevation

Depends on: P12.02

Files:
- `ui/kit/src/main/kotlin/studio/ui/kit/tokens/Dimens.kt`
- `ui/kit/src/main/kotlin/studio/ui/kit/tokens/Shapes.kt`
- `ui/kit/src/test/kotlin/studio/ui/kit/DimensTest.kt`

One spacing scale in dp (2, 4, 8, 12, 16, 24, 32), one corner scale (bubble 18, card 16, sheet 28, pill full), minimum touch target 48 dp, maximum readable content width 560 dp. Elevation is expressed as surface tier plus an optional 1 dp outline, not as shadows: shadows are expensive on low-end GPUs and do not belong on a dark phone interface. Shapes are cached `Shape` objects; no shape is created inside a composable body.

Done when:
- [JVM] DimensTest: every interactive component in the gallery reports a touch target of at least 48 dp in both axes (checked through semantics bounds)

## P12.05 [U] :ui:kit: Theme without Material

Depends on: P12.02, P12.03, P12.04

Files:
- `ui/kit/src/main/kotlin/studio/ui/kit/StudioTheme.kt`
- `ui/kit/src/test/kotlin/studio/ui/kit/StudioThemeTest.kt`

`StudioTheme(profile, dark, textScale, reduceMotion) { content }` provides colours, type, dimensions, motion, haptic and sound token sets and the active `Lexicon` through static composition locals, read as `Studio.colors`, `Studio.type` and so on. Static locals are used because theme values change only when a title is opened or a setting flips; reading them must not subscribe every composable to recomposition. There is no dependency on `androidx.compose.material` or `material3` anywhere; ripple is not used.

Contract:
```kotlin
@Composable fun StudioTheme(profile: PhoneProfile?, dark: Boolean = true, textScale: Float = 1f, reduceMotion: Boolean = false, content: @Composable () -> Unit)
```

Done when:
- [JVM] StudioThemeTest: a profile overriding `accent` and `bubbleOut` is visible through `Studio.colors` inside the theme and not outside
- [BUILD] `checkModuleGraph` confirms no Material artifact on any classpath

## P12.06 [U] :ui:kit: Motion tokens: the laws of movement

Depends on: P12.05

Files:
- `ui/kit/src/main/kotlin/studio/ui/kit/tokens/Motion.kt`
- `ui/kit/src/test/kotlin/studio/ui/kit/MotionTest.kt`

Name every movement the product uses and give each one specification, used everywhere by name: `bubbleIn` (spring, damping 0.82, stiffness 380, translate 12 dp plus fade), `sendFly` (220 ms, emphasised decelerate), `appOpen` and `appClose` (spring, damping 0.9, stiffness 300, scale from icon), `sheetUp` (spring, damping 0.85, stiffness 420), `bannerIn` (spring, slight overshoot), `pillIn` (150 ms fade), `pinDrop` (420 ms path), `screenSleep` (350 ms), `press` (90 ms scale to 0.97). With reduce motion on, each maps to a short fade or to nothing. Animation specs are created once and shared. A lint rule in this module forbids `tween(` and `spring(` literals outside `Motion.kt`.

Done when:
- [JVM] MotionTest: every token has a reduce-motion variant of at most 120 ms
- [BUILD] a `spring(` literal in another file of `:ui:*` or `:apps:*` fails detekt

## P12.07 [S] :ui:kit: Haptic tokens

Depends on: P12.05

Files:
- `ui/kit/src/main/kotlin/studio/ui/kit/tokens/Haptics.kt`
- `ui/kit/src/test/kotlin/studio/ui/kit/HapticsTest.kt`

Name the touches: `tick` (selection), `soft` (message arrives in focus), `confirm` (sent, saved), `reject` (wrong pin), `thud` (a member is removed), `heartbeat` (two pulses, used by tension), `ring` (call pattern). Each is a `HapticSpec` value: a list of primitives with scale and delay for devices that support them (API 30 and later), and a fallback waveform of timings and amplitudes for API 26 to 29. The kit only describes; `:media` plays. Durations are short: nothing above 60 ms except `thud`, `heartbeat` and `ring`.

Contract:
```kotlin
data class HapticSpec(val primitives: List<Prim>, val fallbackTimingsMs: LongArray, val fallbackAmplitudes: IntArray)
```

Done when:
- [JVM] HapticsTest: every token has both forms; fallback arrays have equal length; total duration limits hold

## P12.08 [S] :ui:kit: Sound cue names

Depends on: P12.05

Files:
- `ui/kit/src/main/kotlin/studio/ui/kit/tokens/Sounds.kt`
- `ui/kit/src/test/kotlin/studio/ui/kit/SoundsTest.kt`

Name the interface sounds as stable cue ids, with no audio in this module: `ui.send`, `ui.receive`, `ui.receive.other`, `ui.notify`, `ui.pin`, `ui.right`, `ui.wrong`, `ui.lock`, `ui.unlock`, `ui.card`, `ui.removed`, `ui.reminder`, `ui.call`. Provide the default mapping from engine cue kinds (P09.16) to these ids. Titles can remap any id to their own file. Keeping names here lets every UI module request a sound by token without depending on the audio module.

Done when:
- [JVM] SoundsTest: every engine default cue kind maps to an id; ids are unique and follow the `group.name` pattern

## P12.09 [U] :ui:kit: Pressable, Surface, Text, Icon

Depends on: P12.06, P12.07

Files:
- `ui/kit/src/main/kotlin/studio/ui/kit/components/Pressable.kt`
- `ui/kit/src/main/kotlin/studio/ui/kit/components/Basics.kt`
- `ui/kit/src/test/kotlin/studio/ui/kit/BasicsTest.kt`
- `ui/kit/src/test/kotlin/studio/ui/kit/BasicsShotsTest.kt`

The four primitives everything else uses. `Pressable` gives touch feedback within one frame: on press it scales to 0.97 and dims through `graphicsLayer` (no recomposition, no relayout), fires the `tick` haptic on release when enabled, has a 48 dp minimum target and proper click semantics, and never uses ripple. `Surface(tier, shape)` draws a background from tokens. `Text` wraps `BasicText` with a token style, max lines and ellipsis defaults. `Icon` draws an `ImageVector` tinted from tokens. Parameters of all four are stable types; lambdas are remembered by callers, and the compiler report must show these composables as skippable and restartable.

Done when:
- [SHOT] `BasicsShots` in three states (rest, pressed, disabled)
- [JVM] BasicsTest: pressing does not recompose the content lambda (a recomposition counter stays at 1)

## P12.10 [S] :ui:kit: Buttons and option chips

Depends on: P12.09

Files:
- `ui/kit/src/main/kotlin/studio/ui/kit/components/Buttons.kt`
- `ui/kit/src/test/kotlin/studio/ui/kit/ButtonsShotsTest.kt`

Three buttons (primary filled with accent, secondary outlined, quiet text-only) and the `OptionChip` used for reply choices: full-width, left-aligned text up to four lines, a pressed state, a disabled "already tried" state with struck-through low-emphasis text, and an optional leading mark. Long labels wrap and never truncate, because a truncated option is a hidden choice. Minimum height 48 dp; at font scale 1.5 chips grow in height, not in font cramming.

Done when:
- [SHOT] `ButtonsShots`: each button in rest, pressed, disabled; option chips with a 5-word, a 20-word and a 45-word label at scales 1.0 and 1.5 with no clipped text

## P12.11 [S] :ui:kit: Sheets, dialogs, scrim

Depends on: P12.09

Files:
- `ui/kit/src/main/kotlin/studio/ui/kit/components/Sheets.kt`
- `ui/kit/src/test/kotlin/studio/ui/kit/SheetsTest.kt`
- `ui/kit/src/test/kotlin/studio/ui/kit/SheetsShotsTest.kt`

`BottomSheet` slides up with `sheetUp`, can be dragged down to dismiss with velocity-aware settling, supports predictive back (the sheet follows the back gesture progress), traps focus for accessibility and draws a scrim from tokens. `SystemDialog` is the in-fiction operating-system dialog: title, body, one or two actions, not dismissible by tapping outside when the story needs an answer. Both render in a single overlay host owned by the phone shell, so that only one overlay exists at a time and z-order is never ambiguous.

Done when:
- [SHOT] `SheetsShots`: sheet at rest and half-dragged, dialog with one and two actions
- [JVM] SheetsTest: drag past 40 percent dismisses, a slow short drag returns; back dismisses a sheet and not a required dialog

## P12.12 [S] :ui:kit: Lists tuned for smooth scrolling

Depends on: P12.09

Files:
- `ui/kit/src/main/kotlin/studio/ui/kit/components/Lists.kt`
- `ui/kit/src/test/kotlin/studio/ui/kit/ListsTest.kt`

`StudioLazyColumn` wraps `LazyColumn` with the project's defaults: a required stable `key`, a required `contentType`, a cache window for prefetching one screen ahead in the scroll direction (so composition is paused and spread across frames instead of landing on the frame an item appears), overscroll effect off (the stretch effect costs a layer), and fling behaviour tuned for long chats. It forbids `items(list)` without a key at compile time by offering only keyed overloads. A helper `rememberStableCallback` keeps item lambdas from invalidating skipping.

Done when:
- [JVM] ListsTest: scrolling a 1,000-row list by 20 rows composes only newly visible rows (counter), and changing one row's data recomposes only that row

## P12.13 [S] :ui:kit: Avatars

Depends on: P12.09, P02.10

Files:
- `ui/kit/src/main/kotlin/studio/ui/kit/components/Avatars.kt`
- `ui/kit/src/test/kotlin/studio/ui/kit/AvatarsShotsTest.kt`

`Avatar(contact, size)` draws a circle with the contact's initial on a colour chosen from an eight-colour palette by `Hash.fnv1a64` of the contact id, so a contact has the same colour everywhere and on every device (the same idea as the name colours in the owner's script book). When the contact has an avatar asset it is drawn instead, through a slot the image module fills later, with the initial as placeholder. `GroupAvatar` shows a fixed glyph; unknown numbers show a neutral silhouette. Initial extraction skips punctuation and honours grapheme boundaries.

Done when:
- [SHOT] `AvatarsShots`: initials for `Insp. Meera Kamat`, `~Khata`, `+91 ••001`, `Mrs D'Mello`, a group and an unknown number, at 32, 40 and 56 dp

## P12.14 [S] :ui:kit: Badges, pills, banners

Depends on: P12.09

Files:
- `ui/kit/src/main/kotlin/studio/ui/kit/components/Signals.kt`
- `ui/kit/src/test/kotlin/studio/ui/kit/SignalsShotsTest.kt`

`Badge(count)` with the 99+ rule and a pop animation only when the count rises; `Pill(text)` the centred grey system line of a chat, with optional leading icon and a max width of 84 percent; `Banner(avatar, title, preview, appLabel)` the heads-up notification row used on the lock screen and as a floating banner, two preview lines at most; `Toast(text)` the quiet one-line operating-system message. All four take plain strings and stable values and know nothing about the engine.

Done when:
- [SHOT] `SignalsShots`: badges 1, 12, 120; pills short and three-line; banners for a message, a group message, an app notice and a reminder

## P12.15 [S] :ui:kit: Icon set as code

Depends on: P12.09

Files:
- `ui/kit/src/main/kotlin/studio/ui/kit/icons/Icons.kt`
- `ui/kit/src/test/kotlin/studio/ui/kit/IconsShotsTest.kt`

Draw the icons the shell and apps need as `ImageVector` values built in code, 24 dp, single path where possible: back, search, send, attach, mic, camera, phone, video, more, pin, pin-filled, check, double-check, clock, lock, unlock, file, folder, image, play, pause, info, close, chevron, keyboard, bell, home, grid, compare, timeline, scale. No PNG and no XML vector files: code vectors are tree-shaken by R8 when unused and cost a few hundred bytes each. Each icon is lazily created once.

Done when:
- [SHOT] `IconsShots` shows all icons in a labelled grid in both themes
- [BUILD] the module's `res/drawable` contains no image files

## P12.16 [U] :ui:kit: Measuring text once

Depends on: P12.03

Files:
- `ui/kit/src/main/kotlin/studio/ui/kit/text/TextCache.kt`
- `ui/kit/src/test/kotlin/studio/ui/kit/TextCacheTest.kt`

Chat bubbles need their text size before they are placed, and measuring text is the most expensive thing a chat does. `TextCache` is a bounded LRU from (text, style id, max width in px, font scale) to `TextLayoutResult`, created per screen with a capacity of 600 entries, used through `rememberTextCache()`. It measures with one shared `TextMeasurer`, never on a background thread, and exposes hit and miss counters for tests. Keys use the string's identity hash plus length first and full equality only on collision, so a lookup is cheap for long messages.

Contract:
```kotlin
class TextCache(measurer: TextMeasurer, capacity: Int = 600) { fun layout(text: String, style: TextStyle, maxWidthPx: Int): TextLayoutResult; val hits: Int; val misses: Int }
```

Done when:
- [JVM] TextCacheTest: measuring the same 300 strings twice gives 300 misses then 300 hits; exceeding capacity evicts the least recently used; a width change is a miss

## P12.17 [S] :ui:kit: Blur and glass, with honest fallbacks

Depends on: P12.05

Files:
- `ui/kit/src/main/kotlin/studio/ui/kit/effects/Glass.kt`
- `ui/kit/src/test/kotlin/studio/ui/kit/GlassTest.kt`

Define the interface for translucent surfaces now and keep the implementation trivial until the effects phase: `Modifier.glass(level)` draws, on Android 12 and later, a blurred backdrop through `RenderEffect` when the device tier allows, and otherwise a solid surface tier with a scrim at an opacity chosen to keep text contrast at AA. Callers never check the API level. The decision is made once per composition from `LocalDeviceTier`, not per frame.

Done when:
- [JVM] GlassTest: with the tier set to low the modifier resolves to the opaque path and the text contrast assertion of P12.02 still holds

## P12.18 [S] :ui:kit: Accessibility helpers

Depends on: P12.09

Files:
- `ui/kit/src/main/kotlin/studio/ui/kit/a11y/Semantics.kt`
- `ui/kit/src/test/kotlin/studio/ui/kit/SemanticsTest.kt`

Small helpers so that accessibility is the easy path: `Modifier.say(text)` for a content description from the lexicon; `Modifier.heading()`; `Modifier.liveRegion(polite)` for arriving messages; `Modifier.action(label) { }` for custom actions that replace gestures (swipe to prove becomes an action "Attach evidence"); a `ContrastCheck` test utility; and a rule that every `Pressable` without visible text must be given a description or the debug build logs an error naming the composable. Reduce-motion and text-scale come from settings and system combined.

Done when:
- [JVM] SemanticsTest: a `Pressable` with only an icon and no description triggers the debug error; custom actions appear in the semantics tree

## P12.19 [S] :app: Component gallery (debug only)

Depends on: P12.10, P12.11, P12.12, P12.13, P12.14, P12.15

Files:
- `app/src/debug/kotlin/studio/app/gallery/Gallery.kt`
- `app/src/debug/AndroidManifest.xml`

A debug-only activity lists every token and component with live controls for theme, font scale, reduce motion and title profile (none, Tareekh, mini). It is the place where the owner looks at the kit on a real phone and where screenshot tests take their content from, so the gallery and the tests can never show different things. It is excluded from release builds by living in the debug source set.

Done when:
- [BUILD] the release APK contains no class from the `gallery` package (checked with `apkanalyzer dex packages`)
- [DEV] the gallery opens on a phone from the launcher shortcut (pending-device)

## P12.20 [U] :ui:testkit: Screenshot matrix helper

Depends on: P01.13, P12.05

Files:
- `ui/testkit/src/main/kotlin/studio/ui/testkit/Matrix.kt`
- `ui/testkit/src/test/kotlin/studio/ui/testkit/MatrixTest.kt`

Extend the screenshot helper so one call covers what matters: `Shot.matrix(name, themes, scales, devices) { content }` renders each combination inside `StudioTheme` and writes one image per combination with a predictable file name. Defaults: dark and light; scales 1.0 and 1.3; `PhoneTall`. A second helper `Shot.frames(name, times) { clock -> content }` captures an animation at given milliseconds using the test clock, so motion tokens can be pinned by a strip of frames. Comparison tolerance is fixed at 0.1 percent of pixels to absorb anti-aliasing noise.

Done when:
- [JVM] MatrixTest: a matrix of 2 by 2 by 1 writes four images with the expected names; `frames` at 0, 100 and 300 ms writes three different images for a moving box

## P12.21 [S] :ui:kit: Goldens for the whole kit

Depends on: P12.19, P12.20

Files:
- `ui/kit/src/test/kotlin/studio/ui/kit/KitShotsTest.kt`

Record goldens for every component in the gallery through the matrix helper, plus frame strips for `bubbleIn`, `sheetUp`, `bannerIn`, `press` and `pinDrop`, and the same strips with reduce motion on. This is about one hundred small images; keep each under 60 KB by capturing components at their own size on a plain surface, not whole screens. A golden may be re-recorded only in a commit whose message says what changed visually.

Done when:
- [SHOT] `KitShots` verifies all goldens; the count of golden images and their total size are recorded in the ledger

## P12.22 [U] build-logic: Compose compiler reports as a gate

Depends on: P01.04, P12.09

Files:
- `build-logic/convention/src/main/kotlin/ComposeReportCheckTask.kt`
- `docs/compose-rules.md`

Task `composeReportCheck` runs the Compose compiler with reports enabled for all Compose modules and fails when a public or internal composable has an unstable parameter or is not skippable, unless it is listed in `config/compose-allow.txt` with a reason. `docs/compose-rules.md` states the six rules the builder follows: stable parameter types only; hoist state, pass lambdas remembered at the call site; read fast-changing state in layout or draw phases through lambda modifiers (`offset { }`, `graphicsLayer { }`), never in composition; no allocation in `draw` blocks; `derivedStateOf` for values computed from scroll state; keys and content types on every lazy item.

Done when:
- [BUILD] `./gradlew composeReportCheck` passes for `:ui:kit` and is part of `gate`
- [BUILD] a scratch composable taking a `List<String>` parameter fails the task and names the parameter

## P12.23 [S] :ui:kit: Insets, cutouts and system bars

Depends on: P12.05

Files:
- `ui/kit/src/main/kotlin/studio/ui/kit/layout/Insets.kt`
- `ui/kit/src/test/kotlin/studio/ui/kit/InsetsTest.kt`

The app draws edge to edge on every Android version (it is enforced by the platform from Android 15). Provide `Modifier.safeTop()`, `safeBottom()`, `safeGestures()` and `imeAware()` built on `WindowInsets`, and one `SystemBars(dark)` effect that sets transparent bars with the right icon contrast. The in-fiction status bar is drawn by the phone shell below the real one; these helpers tell it how much room the device needs. Display cutouts in any corner must not hide text.

Done when:
- [JVM] InsetsTest under Robolectric with simulated insets (status 48 px, navigation 120 px, cutout top-left): content padded by the helpers stays clear of all three

## P12.24 [S] :ui:kit: The phone frame on big and folding screens

Depends on: P12.23

Files:
- `ui/kit/src/main/kotlin/studio/ui/kit/layout/PhoneFrame.kt`
- `ui/kit/src/test/kotlin/studio/ui/kit/PhoneFrameShotsTest.kt`

The fiction is a phone, so on tablets, unfolded foldables and resizable windows the phone interface keeps a phone's proportions: `PhoneFrame` centres a column at most 480 dp wide with an aspect ratio between 9:16 and 9:21, and fills the rest of the window with a blurred, dimmed extension of the wallpaper. On an unfolded foldable it must use the full height and respond to posture and window-size changes without restarting or losing state; in multi-window it scales down to the available size. The hub (Phase 13) may use the full width; the phone never does.

Done when:
- [SHOT] `PhoneFrameShots` at `PhoneSmall`, `PhoneTall`, `FoldOpen` and a 1280 by 800 dp tablet: the phone column is centred, never wider than 480 dp, never letterboxed on real phone sizes

## P12.25 [S] :ui:kit: Phase 12 gate

Depends on: P12.21, P12.22, P12.24

Files:
- `docs/book1/phase-12-report.md`
- `docs/ledger.csv`

Report: number of tokens per group; number of components and goldens; the Compose report summary (composables, skippable, unstable parameters, expected zero); contrast results; size of the `:ui:kit` release AAR; and the dependency list of the module. Ask the owner for one thing: open the debug gallery on his phone, switch between the default look and Tareekh's profile, and say in a sentence whether it reads as a real phone. That judgement is his, and it is cheaper to change tokens now than screens later.

Done when:
- [BUILD] `gate` green with `verifyShots` and `composeReportCheck`
- [DEV] owner's one-sentence verdict on the gallery recorded in the ledger (pending-device)
- [DOC] report with the numbers above
