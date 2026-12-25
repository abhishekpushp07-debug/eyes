# Phase 14 · The installed phone

The hub supplies the title, active episode, app registry, wallpaper and media slots. The phone
restores the saved route behind the lock. A replacement playback retires its old controls.
Opening the same chat again uses the title’s verified pack and keeps the read position separate
from the story journal.

## Two installations

| Tareekh | Mini |
| --- | --- |
| ![Tareekh home](../../ui/phone/src/test/snapshots/shell-home-primary-w412dp-h915dp-notnight-1.0.png) | ![Mini home](../../ui/phone/src/test/snapshots/shell-home-mini-w412dp-h915dp-notnight-1.0.png) |

Both captures call the same launcher on the same tall, light phone. The manifest supplies
the app definitions, grid and dock. The gallery supplies identical test badge rules.
A search for `studio.apps.` and the primary title’s name in `ui/phone/src/main` returned no hits.

## Navigation and redraws

The independent phone review covered 77 test methods across the phase. All 15 focused
checks in the final pass succeeded. All 29 rebuilt images matched pixel for pixel.
The other 46 retained the exact bytes already verified.
Twenty reducer walks and 10,000 seeded actions checked stack behavior. A mounted walk
checked 15 destinations and focus states across two apps, the shade, a notice, a required
dialog, a cancelled back gesture, a resize and reconstructed routes. The visible world stayed
identical at every checkpoint. A separate opening walk took six notification actions and
restored the same world digest and read positions.

| Transition | Layer updates | Compositions per observed child, before → after |
| --- | ---: | --- |
| Open and close | 6 | 1 → 1 for all four children |
| Shade pull and return | 6 | 1 → 1 for all four children |
| Overlay show and hide | 6 | 1 → 1 for all four children |

Thirty same-minute updates held the clock at one composition. The next minute raised it
to two. Forty key changes left the parent at one composition. A badge change touched one
badge. The mounted Robolectric search field followed the IME at 64, 170 and 300 px. Each inset left the
ghost keyboard at zero height. The first Back hid the IME and restored the ghost keys on the
same route. The second Back returned to Home. The integrated application slot passes the same
insets to every plugin, and only a visibility change recomposes the keyboard container. The in-app gesture
check triggered Home once over three drags. The pill uses the bottom navigation inset.
Swipe-to-reply leaves both system edges free. The exclusion allocator limits eligible
proof gestures to 200 dp per edge. No proof gesture is mounted in this build.

Six focused launcher and transition checks passed on the joined sources. Back in
the fourth opening frame used to lose all velocity for two frames. The same spring
now keeps positive velocity through the turn, reverses and rests exactly at zero.
A counter at each page saw Home and app counts of 1/0, 1/1, 0/1, 1/1 and 1/0,
then 0/0 on disposal. The covered launcher releases its badge collectors. A moving
window shields the page behind it from taps. Custom artwork replaces the default
glyph, leaving transparency clear.

The Compose performance review followed the state reads for app travel, back previews
and the shade. The desktop uses measured launch positions. Layer motion avoids rebuilding
each child. The clock and shade use the same story minute, with a separate derived date.
The battery counts from the first revealed, non-archive minute even after a restore.

The wallpaper decoder now chooses the largest power-of-two sample that covers the
window, subject to the original memory limit. Two checks covered six combinations of
source, window size and recovery mode. The same 2048 × 3072 image uses a sample factor
of four on a 360 × 640 phone and two at 960 × 720. A title change drops the old image.

## Public contracts

The phone exports 26 top-level types and one Kotlin alias.

| Area | Names |
| --- | --- |
| Installation and navigation | `PhoneInstallation`, `PhoneNavigator`, `PhoneHost`, `SessionPhoneHost`, `PlaybackServices`, `ShellCueOverrides` |
| Apps | `AppPlugin`, `AppRoute`, `Plugins`, `AppPluginHost` (alias) |
| Surfaces and prompts | `SurfacePlugin`, `SurfaceRequest`, `SurfaceHost`, `SurfaceStyle`, `SystemPrompt`, `PromptStyle` |
| Images | `ImageServices`, `ImageSlot`, `PhoneImage`, `PhotoServices`, `PhotoSlot` |
| Audio and touch | `VoiceTarget`, `VoicePlayback`, `AudioServices`, `AudioSlot`, `NotificationHaptics` |
| Keyboard | `GhostKeys` |

## Implementation by pocket

Paths below are relative to the phone source tree unless qualified. The corresponding tests
live in the phone unit-test tree, with the integrated captures in `InstalledShellShotsTest.kt`.

| Pocket | Main files |
| --- | --- |
| 14.01 | shell/PhoneUiState.kt, shell/PhoneReducer.kt |
| 14.02 | shell/BackHandling.kt, shell/ShellLayers.kt |
| 14.03 | plugin/PhoneHost.kt, plugin/SessionPhoneHost.kt, shell/StoryPhone.kt, app/PlayPhone.kt |
| 14.04 | shell/SurfaceLayer.kt, shell/InteractionSurface.kt, shell/InstalledSurfaces.kt, shell/PinnedPrompt.kt, plugin/SurfacePlugin.kt |
| 14.05 | shell/StatusBar.kt, shell/StoryMinutes.kt, engine/director/Revealed.kt |
| 14.06 | shell/InstalledDesktop.kt, shell/AppIcon.kt, shell/HomeScreen.kt |
| 14.07 | shell/AppTransitions.kt, shell/InstalledDesktop.kt |
| 14.08 | ADR-0007 |
| 14.09 | shell/GestureArea.kt |
| 14.10 | scene/SceneLayer.kt, scene/SceneUi.kt |
| 14.11 | scene/NarrationCard.kt |
| 14.12 | shell/FocusReporter.kt, shell/StoryPhone.kt |
| 14.13 | shell/Wallpaper.kt, app/WindowWallpaper.kt, app/RootScreen.kt |
| 14.14 | shell/SystemPrompts.kt, shell/InteractionSurface.kt |
| 14.15 | shell/StoryPhone.kt, shell/Shade.kt |
| 14.16 | shell/Indicators.kt, script/model/PhoneProfile.kt, engine/session/TitleSession.kt |
| 14.17 | shell/GhostKeyboard.kt |
| 14.18 | shell/ImeSupport.kt, shell/InstalledDesktop.kt, shell/GhostKeyboard.kt |
| 14.19 | shell/ShellCues.kt, app/AppShellCues.kt, app/PlayPhone.kt |
| 14.20 | shell/InstalledRoutes.kt, app/RootScreen.kt, app/AppGraph.kt |
| 14.21 | shell/ShellLayers.kt, ShellPerfTest.kt |
| 14.22 | ShellGallery.kt, InstalledShellShotsTest.kt |
| 14.23 | MountedNavigationTest.kt, ShellNavigationTest.kt, StoryPhoneTest.kt |
| 14.24 | ShellLargeScreenShotsTest.kt, InstalledShellShotsTest.kt |
| 14.25 | this report and the ledger |

## Screens and exit checks

The integrated gallery has 75 references. The two installations now use the
real launcher with manifest apps, fallback icons, live badges and a dock.
Neither title supplies custom icons or a colour override in these captures.
The independent review covered all 11 opening frames and 11 closing frames.
The large-text alert clears or covers the entire launcher label. No partial line
remains visible at the lower edge.

| What the player sees | References |
| --- | ---: |
| Installed pages in three configurations | 18 |
| Launcher and status clock | 8 + 2 |
| Opening and closing a window | 22 |
| Shade, prompts and keyboard | 3 + 2 + 1 |
| Narration and scene progression | 1 + 4 |
| Wallpaper across two windows | 8 |
| Unfolded and tablet layouts | 6 |

Both large-window tests passed. During a live opening the resize preserved one mounted
app and the overlay. A tap in the margin did nothing. The tap in the phone column
reached its target once. The lock and launcher now use the same loaded image as the
outer frame, including when the display unfolds.

The opening scene of Episode 4 has two compiled beats. The requested three-beat
capture therefore matches the complete scene. No extra beat was added.

The title’s sound and haptic set assets can override individual shell events. Each set
accepts a small UTF-8 properties table keyed by the lower-case event name. Missing keys
preserve the defaults and empty values select silence. The shell requests audio tokens.
The app uses Android tap feedback when enabled. The full pattern player is available
in the debug audition. The production sound player is still pending.

P14.22 asks for 16 images but names six destinations in three configurations. The suite
covers all 18 combinations. P14.24 adds a separate six captures for home, shade and scene
in the unfolded and tablet windows. The theme pairs use placeholder art. A JVM walk cannot
measure physical gesture conflicts on a device.

Check the [ledger](../ledger.csv) for prerequisite and phase-gate status.

## Independent review record

- P14.01 · 2/2 JVM · 2 checked
- P14.02 · 5/5 JVM · 2 checked, 3 watched
- P14.03 · 5/5 JVM · 2 checked, 3 watched
- P14.04 · 8/8 JVM · 2 checked, 3 watched
- P14.04 · 12 checks, 2 return paths, 1 saved message · 2 checked
- P14.05 · 3/3 JVM, 8 images · 2 checked, 3 watched
- P14.08 · 6/6 decisions · 2 checked
- P14.10 · 4/4 JVM, 4 images · 2 checked, 3 watched
- P14.11 · 1/1 JVM, 1 images · 2 checked, 3 watched
- P14.12 · 2/2 JVM · 2 checked
- P14.15 · 4/4 JVM, 3 images · 2 checked, 3 watched
- P14.16 · 1/1 JVM · 2 checked, 3 watched
- P14.17 · 1/1 JVM, 1 images · 2 checked, 3 watched
- P14.19 · 2/2 JVM · 2 checked
- P14.20 · 4/4 JVM · 2 checked, 3 watched
- P14.23 · 3/3 JVM · 2 checked, 3 watched
- P14.09 · 2 tests, 3 drags and 1 Home event. Checker 2, watcher 3.
- P14.06 · 2 tests, 8 images, 1 badge changed, 0 icon redraws · 2 checked, 3 watched
- P14.07 · 4 tests, 22 images and 1 reversal · 2 checked, 3 watched
- P14.21 · 4 counters flat across 18 updates, 10 rules · 2 checked, 3 watched
- P14.13 · 3 tests, 8 images, 2 faults detected · 2 checked, 3 watched
- P14.14 · 2 live prompts, action index caught · 2 checked, 3 watched
- P14.18 · 3 insets, 2 Back actions · 2 checked, 3 watched
- P14.22 · 9 gallery tests, 18 pages and 75 references · 2 checked, 3 watched
- P14.24 · 6 images and 2 taps across 3 windows · 2 checked, 3 watched
- P14.25 · 16 min 24 s, 15 navigation checkpoints and 75 images · 2 checked, 3 watched

## Reading time on the shared build machine

The inherited P06.22 test first measured 62.787 ms for Episode 1. In isolation the same test took
34.309 ms. Sampling showed 73 of 165 reader samples in canonical encoding and 63 in decoding.
The earlier integrated rerun measured 27.860 ms. An isolated experiment with
`-XX:ActiveProcessorCount=2 -XX:+UseSerialGC -Xbatch -XX:CompileThresholdScaling=0.1`
measured 14.011, 3.894, 4.761, 4.309, 5.655 and 2.962 ms across Episodes 1–6.
Those experimental flags are absent from the build. The limit remains 15 ms.

The full run on `ce4f6013` reported 9.664, 4.868, 4.553, 5.861, 8.075 and 3.084 ms.
That run still failed the replay budget at 15,401.992 inputs per second, large-text
row order and a chat stability check. B's `d13e9688` now warms the reader and separates
the clocks from the other cases. The old timing result grants no credit for those checks.

## Installed behavior and failure controls

The launcher uses the same prompt and actions as the permission flow. The single dialog
renderer replaces the unused adapter. The search field fixture runs behind the live
inset handling, while search itself belongs to Phase 21. The keyboard draws white on
deep teal for the active letter, increasing measured contrast from 2.56 to 6.73.
All 40 cleared frames check the active and inactive key, with one parent composition.
At a scene exit a tapped notice opens the requested conversation before the dialog.

Worker 2 verified 23 code faults and two document faults in isolated copies. All 25 were
detected. On `0e882818`, the eight restored runtime checks passed without skips, including
15 navigation checkpoints, three scene runs and both lock and dialog paths. The keyboard
checked 82 fills across an idle frame and 40 key changes. Worker 3 reviewed the images. The following examples
cover the four repeated checks and the keyboard change.

| Pocket | Deliberate fault | Check that noticed it |
| --- | --- | --- |
| P14.14 | Select action zero instead of the chosen one | SystemPromptsShotsTest |
| P14.17 | Suppress the lit key | GhostKeyboardShotsTest |
| P14.18 | Remove keyboard padding | ShellInputTest |
| P14.22 | Expose covered home semantics | ShellShotsTest |
| P14.24 | Widen the hit area to the outer window | ShellLargeScreenShotsTest |

A separate 412 dp handoff capture shows two pixels of scene lettering underneath
a short waiting banner. The order of the tap and the dialog passed. P15.04 will
reserve space above the scene while this alert is shown and check the large-font case.

## Hosted verification

[Run 51677245551](https://github.com/abhishekpushp07-debug/eyes/actions/runs/51677245551)
on `dc82fafb` failed at detekt. The runner spent 8 min 49 s (22:19:54–22:28:43 UTC).
The workflow redacts diagnostics. Locally the formatter passed all 1,493 Kotlin
files. Type analysis then spent 117 of 125 seconds in full collections in one sample.
C ended this attempt after 125 full collections with the old generation at 99.98%.
The separate analysis process now has a 2 GiB ceiling, tested at process launch.

The focused run on `87ad34db` passed all 1,493 Kotlin files and the independent
child-process assertion in 11 min 21 s. Only the analysis worker received more memory.

B's join `91176b5f` includes C through `dc82fafb`. The engine's production tree is
unchanged. The original B tests remain in place. On `7f44bc81`, all 46 overlap checks
passed in 7 min 13 s, with none skipped. The 4 model and 10 compiler checks cover
lexicon defaults and duplicate document diagnostics. Eleven engine and 21 phone
checks cover pending actions, scene cuts, headerless visits, single notice targets
and preventing an overlay tap from reaching the chat behind it.

## Pinned tool after a saved message

Saving a message changed the revealed inventory while a tool was minimized.
The original sheet then refused its still valid answer. Both the direct check
and the regression in SessionSurfaceTest caught the failure. The active sheet
now accepts a new view only when reopened for the same playback, episode,
revealed position and question. A retained tap cannot refresh its own view.

Worker 2 verified 12 cases. Both the prompt bar and a second request kept the
draft, saved one pin and dismissed the sheet after the accepted choice. The
replacement owner, detached host and restarted episode rejected stale callbacks.
The screen check also found one unstable progress parameter. Passing only the
reading pace restored zero unstable parameters in the phone, chat and app.

## Joined notification and conversation checks

[Run 51683864946](https://github.com/abhishekpushp07-debug/eyes/actions/runs/51683864946)
on `6b82d6b8` stopped at `:apps:chat:testDebugUnitTest`.
The job ran for 18 min 47 s (23:09:30–23:28:17 UTC). The hosted log identifies only
the task. Its status alone cannot identify a failing test.

Repeating only the named task on the same revision took 5 min 57 s. Of 433 cases
in 205 suites, 431 passed and none were skipped. The forty-input walk tried to
save a message while another conversation held focus. The list checkpoint also
disagreed with the saved ending order. The tests caught both differences before
publication of a new baseline.

The walk now uses Home, the installed app and its conversation row before
holding the exact saved message. It checks the playback, revealed view,
conversation, focus and accepted input count on arrival. On the gate revision
with this repair, 102 semantic actions drove 40 saved inputs through all 10
checkpoints in 541,000 virtual milliseconds. The journal and final world matched.

For the list, the independent engine run and the installed selector agreed
on the order of all 16 ending rows. The refreshed recording contains only
numbers. At the first checkpoint, ordinal 18 shows an event (149 graphemes)
in place of the old text preview (48). At the last checkpoint, ordinal 24 has
activity and ranks thirteenth. The middle checkpoint did not change.
The mounted three-checkpoint comparison passed on `36128056` in 1 min 34 s.

The lock screen's six-notice test also caught an outdated expectation at
the fifth tap. The new route checks a destination-only question at prefix 32,
before the reply at 33. It requires an empty preview and no message source.
The opening passed on `0183ecc5` with the original six taps and world hash check.
No practice script, save, threshold or engine behavior changed for these repairs.

## API boundary and saved games

[Run 51689183242](https://github.com/abhishekpushp07-debug/eyes/actions/runs/51689183242)
on `ef653fcc` stopped at `checkPurity` after 7 min 57 s (23:50:16–23:58:13 UTC).
The local check reproduced one new Android reference to `studio.engine.vm.Step`
in the opening test. The helper now receives only the public question context.
The first choice, sequence, timing and preview checks are unchanged.
The original boundary check passed. No name was added to the allowed API.

B's second join `12b0c945` carries save repairs 40–49. The merged revision
`1f7081f8` preserves all 47 joined paths and the five C changes, including
the mounted walk. The comparison found no overlapping edits. All four historic
save files and the original engine tests remain in place.

The first integrated pass took 5 min 24 s. All 18 selected cases passed without
skips. Five covered historic saves and recovery, five covered the lock, installed
navigation and opening, and eight covered the boot flow, recovery and writer
replacement. An independent copy with the next reply assigned as the question’s
source failed at the fifth notice. Restoring the empty source passed all six
taps, two Home visits and 32 read marks. Bypassing the evidence conversation
failed at input 13. Restoring navigation passed all 40 inputs.

Two more checks targeted bookmark acceptance after the join. Saving a message
while a sheet was pinned retained its draft. The 40-input walk again used 102
semantic actions in 541,000 virtual milliseconds and matched the final world.
Both passed without skips in 2 min 52 s.

[Run 51691746092](https://github.com/abhishekpushp07-debug/eyes/actions/runs/51691746092)
stopped at `:composeReportCheck` after 9 min 57 s. The new warning received a
raw save-health value. The joined compiler found one unstable app parameter.
At `d9c74ad7` the warning observes derived state itself. No exception was added.
The same check reported 23 app components, 23 skippable and zero unstable.
The focused full-disk check passed in the same 2 min run. It saw no warning at
29 seconds, saw one after the 30-second threshold and cleared it on retry.

## Integrated phase check

[GitHub run 51693398074](https://github.com/abhishekpushp07-debug/eyes/actions/runs/51693398074) passed on `c1eb40b1` in 16 min 24 s. The ledger check, compiler checks,
reference comparisons and title simulations passed. Worker 2 checked and worker 3 watched.
