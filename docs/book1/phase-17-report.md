# Phase 17 · Conversation timeline

## Integrated conversation check

The conversation reads the revealed prefix in reverse display order. It measures each new line once. A single drawing pass uses the stored measurements to paint the bubble, sender, text and time. The list keeps the message the reader is looking at in place when a new message arrives. A count above the composer takes the reader to the first new row. When an arrival lands at the bottom, only that new row needs composing and measuring.

| Measured case | Result |
|---|---|
| Append to 2,000 rows | One new composition and one measurement |
| Delivery change | No row compositions or measurements |
| Typing change | One composition, for the indicator |
| Scripted scroll | 1,990 compositions and 1,990 measurements, all inside the allowed window |
| Text reuse | 3,820 hits in 4,000 requests, or 95.5% |
| Retained JVM heap, first integration | Median 507,992 bytes, maximum 527,384 bytes across five paired samples |
| Retained JVM heap, independent run | Median 526,176 bytes, maximum 529,584 bytes across five new paired samples, against 6,000,000 bytes |
| Engine references | 2,000 shared rows, 36 cached layouts and 128 cached texts |
| Full conversations | 30 images, 599,962 bytes |
| Difficult layouts | 21 images, 175,361 bytes, across seven cases at 1.0×, 1.3× and 1.5×, including a 280 dp split window |
| Event registry | Two images, 64,802 bytes, covering 15 registered kinds and the raw fallback in both themes |
| Message decorations | Three images, 32,781 bytes, covering forwarded, deleted and quoted messages |

The Compose performance review traced the hot list, draw and gesture paths. Each bubble keeps its own drawing state. The time and receipt layers can change independently. Swipes and photo taps now query current placement when the gesture starts. Albums measure each tile once. The loop player receives half-visibility changes directly and ranks clipped fractions only while two or more clips qualify. The viewport measures the available conversation width once for its rows.

The four changes below passed 39 focused checks. The swipe tests also ran with the installed conversation. The counts overlap with the pocket checks below and the attachment suite in Phase 19.

| Changed file | What changed | Focused checks |
|---|---|---:|
| `gesture/SwipeLayer.kt` | The gesture reads the placed row’s edge when the finger lands. | 5/5 |
| `media/PhotoBubbleView.kt` | The photo viewer gets the image bounds on tap. | 20/20 |
| `media/LoopClipView.kt` | The loop player receives visibility changes at the halfway point. | 9/9 |
| `media/AlbumView.kt` | A single layout pass places each tile. | 5/5 |

The scroll controller uses the visible offsets measured at the bottom to count short rows that have already left the screen. A whole 80 dp row and a 40 dp offset still follow an arrival. One more dp leaves the reading position intact.

A chat whose info sheet, message actions or media viewer is open keeps its position. On return a chip counts the messages that arrived while the chat was covered. In a short conversation the chip stays visible even if every row fits. The first overlay check counted eight extra row compositions. Remembering the renderer and pointer handler kept the original eight compositions through an open, close and reopen. The long case stayed on row 24 until the chip opened row 25. The short case counted both arrivals and followed the next one after the reader tapped the chip.

An installed route can request a jump to a revealed message. Nearby targets scroll into view. A distant target fades in after an immediate jump, and the highlight affects that row alone. The phone consumes a missing target once. Revealing the message later cannot trigger an old request.

The first six Episode 1 captures ran before the revealed rows arrived. The host now waits for a measured message action before capturing the direct and group routes. A second worker reviewed all six corrected images, 24 scripted conversations and 21 typography cases. A fresh comparison of all 51 references passed.

After the movement and overlay fixes, the independent checker passed 13 focused tests, including a second comparison of the six episode images. All three group images matched exactly. The direct images differed by seven pixels in day mode, eight at night and one at large text. All three passed the unchanged comparison settings.

On the frozen `e29513c1` runtime, the two pre-fix decoration classes reproduced all six earlier Episode 1 references at zero pixel differences. The watcher approved the three updated direct panels. The changed bounds measure 224 × 57 px in both 412 dp themes and 203 × 53 px at 360 dp and 1.3× text size. The three group files are byte-identical. On `fa17fabe`, the installed Episode 1 check passed with zero differences across all 1,968,720 pixels in the six panels.

The installed walk opened a thread through the real plugin, read a contact sheet, checked message details and returned to the list. The shell now owns focus throughout a route change. The mounted walk showed that closing the conversation after opening Files cleared the new focus and halted playback. After removing the extra focus writer, the same tap entered Files and reached the next choice. The six passing controls included the opening through the first proof. The 40-input check exposed a cross-chat assumption in the test driver. It now visits the evidence conversation first, verifies the active playback and visible row, and returns to the question. The joined run matched all ten checkpoints and the independent final world after 102 semantic actions.

The conversation movement review sampled 11 frames each for typing, arrival after typing, hesitation, delivery, read receipts, following the newest row, date fade, deletion, near and far jumps and the target highlight. From 96 to 176 ms a wide deletion label was cut off at the old bubble width. The replacement now keeps the original layout size for the 150 ms cross-fade and lets the new label draw across its measured width.

The watcher approved the 11 replacement frames. The painted deletion label reached its full 124 px width by 64 ms and kept it through 192 ms. Four focused checks covered layout, replacement, old semantics and restoration. A restored deletion never mounts earlier text. A separate 16-frame check of the incoming layer moved 12 px and reached full opacity after one measurement.

### What the mounted timeline retains

Opening a conversation restores a saved position only if its message is still visible in that thread. An explicit link wins over a saved position. A fresh visit without either starts at unread messages. The mounted drag test restores a 13 px offset, keeps it unchanged during the gesture and writes 21 px when scrolling settles. The session rejects offsets outside the measured row, future or foreign message keys and commands from an older playback or an unfocused thread. The existing save format stores the position without a story input.

Seed history and midnight changes use the same date markers as new messages. A message with only an authored date has no invented clock. The reveal test keeps the next date hidden until its first row arrives. Active narration exposes only the current lines. Replaying history or showing a marked forward displays the complete entry. Pausing and leaving the thread stop the active release.

The event renderer shows the original clock alongside the received time for a delayed message. A finished call leaves one duration, replaces the dialing indicator and preserves the follow-up note. The registry check uses the same renderer for the 15 registered event kinds and the raw fallback in both themes.

The held-drag test verifies the floating date and both midnight divider rows in visual order. The reply preview shows its source sender and caption. Tapping the preview routes to the exact revealed message once and preserves the session state. The watcher approved both mounted captures, which add 63,216 and 19,171 bytes respectively.

The quote component reference shows the actual kit pin chip in its attachment slot and a plain reply in the same style. Phase 20 supplies the selected proof in the live flow. The installed Forwarded mark now sits above its message in a measured column. At 1.0× and 1.5× the test confirmed separation from the bubble and painted pixels in both the arrow and label. The authored deletion marker has no target. It uses the same styling as the typed incoming and outgoing deletion rows, and the mounted test checks that the neighboring forwarded message stays visible.

The installed narration test first ran against a host attached before playback started. Attaching to the active playback exposed a second fault. A screen reader could retain the Continue action and jump from the second line to the third. Replacing the underlying button caused a detached-node exception. The row now binds an explicit accessibility action to its displayed prefix and keeps ordinary tap and keyboard handling. The test reuses the old callback, requires it to return false, checks that the second line remains current, then advances with the new action. The third line appears without committing a story choice.

The 21 text and geometry cases and 24 scripted conversation cases now draw the same styled components as the player. They cover empty messages, very long text, mixed scripts, unread and deleted rows, selection and group events. The six additional episode images use the installed plugin.

### Additional integration evidence

- The scroll check used 199 ten-row steps. No measurement fell outside the window. The text run reused 120 bodies and 60 timestamps. Warming the cache a second time preserved receipt space with no extra text measurements.
- The native receipt changed 38 pixels on delivery and 76 on read, all within the glyph. Seven receipt checks now include exact assertions for those pixel counts, cancellation and zero extra cache misses. Two separate Phase 18 session checks confirmed the first typing frame carried the read state and that resuming an unfinished fade required no extra publication. Six typing and replacement cases included hesitation, reduced motion and a pixel comparison after 160 ms.
- Eleven keys representing signed sequences, dates and the unread boundary had no collisions. At 280 dp and 1.5× type the three selection targets each measured at least 48 dp. The release library scan found zero bundled fonts.
- Early class loading made one heap reading negative. The current test warms the complete 2,000-item engine fixture, records five paired readings, rejects an inconclusive median and checks the largest retained delta. Every row kept the identity of its engine item.

No assertion or performance threshold was relaxed. The heap measurements cover retained JVM objects and exclude native graphics. Physical frame time and jank on both device tiers remain pending-device.

The required `:benchmark:assemble` task passed in 15 s on `29ca1f3e`,
including the debug and release library variants. This build does not measure
scrolling on physical screens.

After the installed anchor lookup moved, the benchmark variant exposed
a dependency on a test helper. The repair in `f296aa46` resolved the key
in the real timeline. Assembly, variant compilation and both tests passed.
The stronger check in `b76f61a5` moved the tagged list to 999, then 1,001,
then back to 1,000. The last position matched the initial value exactly.
A one-row start error failed the check. Both methods passed on restoration
with zero skips. The actions verify list positioning. Physical flings and
frame times still require the devices below.

The [benchmark activity](../../app/src/benchmark/kotlin/studio/app/ChatScrollActivity.kt) mounts a synthetic 2,000-row conversation at the midpoint, leaving room for five flings each way. The activity and sample conversation use only the benchmark variant. The ordinary debug and release sources contain neither the action nor the list tag. The two benchmark fixture checks passed, along with the five frame-report parser cases. The benchmark now starts the app after each cold reset. `ColdStartOrderTest` failed against the earlier launch in setup and passed after the move into the measured block. The [device guide](../benchmarks.md) gives the installation and measurement steps.

| Device | P95 budget | Jank budget | Measured result |
|---|---:|---:|---|
| Floor at 60 Hz | 16.6 ms | 1% | pending-device |
| Reference at 120 Hz | 8.3 ms | 0.5% | pending-device |

## Checks by pocket

124 of 124 tests passed across 58 suites. These totals count each method once across the focused runs. Some suites support more than one pocket. The final row lists supporting tests for the phase report.

P17.08 also checked that appending to the source lists left the visible row count, first key and revealed narration unchanged.

| Pocket | Test suites | Passed |
|---|---|---:|
| P17.01 | `TimelineRowsTest` | 5/5 |
| P17.02 | `DayBreaksTest`, `DelayedMessageShotsTest` | 5/5 |
| P17.03 | `BubbleSpecTest` | 2/2 |
| P17.04 | `RowLayoutsTest` | 2/2 |
| P17.05 | `BubbleTest`, `BubbleShotsTest`, `BubbleRenderTest` | 3/3 |
| P17.06 | `EmojiShotsTest`, `EmojiTypographyTest` | 3/3 |
| P17.07 | `SpansTest` | 3/3 |
| P17.08 | `TimelineTest`, `TimelineRenderTest`, `InstalledChatPluginTest`, `MountedPositionTest`, `MountedControlsTest`, `MessageSheetGuardTest` | 12/12 |
| P17.09 | `AutoScrollTest`, `FollowLatestTest` | 6/6 |
| P17.10 | `DateChipShotsTest`, `ScrollingDateShotsTest` | 2/2 |
| P17.11 | `PillsShotsTest`, `InstalledPillsShotsTest` | 3/3 |
| P17.12 | `NarrationRowsShotsTest`, `ThreadNarrationTest`, `MountedNarrationTest` | 5/5 |
| P17.13 | `BubbleExtrasShotsTest`, `QuotedSourceTest` | 8/8 |
| P17.14 | `MediaPlaceholdersTest` | 2/2 |
| P17.15 | `ArrivalShotsTest`, `ArrivalRoutingTest`, `ArrivalLayerTest`, `ArrivalWindowTest` | 6/6 |
| P17.16 | `TypingRowShotsTest`, `TypingPresenceTest`, `DirectorTypingTest`, `TypingSwapTest`, `TypingSwapShotsTest` | 12/12 |
| P17.17 | `TicksShotsTest`, `ReceiptBubbleTest` | 8/8 |
| P17.18 | `SelectionTest`, `MessageMenuTest`, `SelectionTargetTest`, `RetiredSelectionTest`, `MountedPinTest`, `InstalledChatPluginTest`, `SwipeLayerTest`, `SwipeReplyTest` | 15/15 |
| P17.19 | `JumpToTest`, `JumpTargetTest`, `InstalledRoutesTest` | 8/8 |
| P17.20 | `TimelinePerfTest` | 2/2 |
| P17.21 | `BenchmarkConversationTest`, `ColdStartOrderTest`, `FrameReportTest` | 8/8 |
| P17.22 | `TimelineMemoryTest` | 1/1 |
| P17.23 | `TimelineRobustShotsTest` | 2/2 |
| P17.24 | `TimelineShotsTest` | 2/2 |
| P17.25 | `E1ListCheckpointsTest`, `InstalledChatPluginTest`, `TimelineShotsTest` | 5/5 |

The independent checker changed the follow distance from 120 to 121 dp. The regression test caught the jump from the held row 24 to row 26. The benchmark checks here cover the launch order, fixture and result parser. Both hardware runs remain pending-device.

## Files changed during integration

The table groups the changes by pocket. Chat source names are relative to `studio/apps/chat`. Tests live in the test source set and reference images in `apps/chat/src/test/snapshots`. The engine entries use paths relative to `engine/src/main/kotlin/studio/engine` under `engine/`. Other modules are named explicitly.

| Pockets | Files |
|---|---|
| P17.02 | `engine/query/DayBreaks.kt`, `engine/director/Revealed.kt`, `DayBreaksTest.kt`, `timeline/MessageGraphics.kt` |
| P17.03 | `timeline/BubbleSpec.kt` |
| P17.04, P17.05 | `timeline/Bubble.kt`, `timeline/ComposeBubble.kt`, `timeline/RowLayouts.kt`, `timeline/ComposeRowLayouts.kt`, `timeline/MessageGraphics.kt` |
| P17.06 | `timeline/EmojiTypography.kt`, `EmojiTypographyTest.kt` |
| P17.08 | `timeline/Timeline.kt`, `TimelineTest.kt`, `timeline/ComposeTimeline.kt`, `timeline/MessengerTimeline.kt`, `MessengerScreen.kt`, `InstalledChatPluginTest.kt`, `timeline/MountedPosition.kt`, `MountedPositionTest.kt`, `MessageSheetGuardTest.kt`, `engine/session/Intent.kt`, `engine/session/SessionActor.kt`, `engine/session/MountedControls.kt`, `MountedControlsTest.kt` |
| P17.09 | `timeline/FollowLatest.kt`, `timeline/NewMessageChip.kt`, `timeline/DisplayTracker.kt`, `timeline/MessengerTimeline.kt`, `FollowLatestTest.kt` |
| P17.10 | `timeline/DateChip.kt`, `ScrollingDateShotsTest.kt`, `timeline-date-*.png` |
| P17.11, P17.12 | `timeline/EventRow.kt`, `timeline/PillRegistry.kt`, `timeline/Pills.kt`, `InstalledPillsShotsTest.kt`, `timeline-pills-*.png`, `timeline/NarrationContent.kt`, `timeline/NarrationRows.kt`, `engine/director/Director.kt`, `engine/director/Playback.kt`, `engine/director/SceneBeats.kt`, `engine/query/Selectors.kt`, `ThreadNarrationTest.kt`, `MountedNarrationTest.kt` |
| P17.13 | `timeline/BubbleExtras.kt`, `timeline/MessengerTimeline.kt`, `timeline/EventRow.kt`, `composer/QuotePreview.kt`, `BubbleExtrasShotsTest.kt`, `ForwardingPixels.kt`, `QuotedSourceTest.kt`, `InstalledPassage.kt`, `timeline-quote-*.png`, `bubble-extras-*.png` |
| P17.14, P19.04, P19.06, P19.17 | `media/AlbumView.kt`, `media/LoopClipView.kt`, `media/PhotoBubbleView.kt`, `PhotoCompositionTest.kt`, `LoopRuntimeReplacementTest.kt` and the Phase 19 attachment checks |
| P17.15 | `timeline/Arrival.kt`, `timeline/IncomingRows.kt`, `timeline/DisplayTracker.kt`, `ArrivalWindowTest.kt`, `ArrivalLayerTest.kt` |
| P17.16 | `MessengerScreen.kt`, `timeline/MessengerTimeline.kt`, `TypingSwapTest.kt`, `timeline/TypingRow.kt`, `timeline/TypingSwap.kt`, `TypingSwapShotsTest.kt`, `timeline/DirectorTyping.kt`, `timeline/TypingSlot.kt`, `DirectorTypingTest.kt`, `TypingPresenceTest.kt` |
| P17.17, P18.07 | `timeline/Ticks.kt`, `timeline/ReceiptBubble.kt`, `ReceiptBubbleTest.kt`, `SessionReceiptTest.kt` |
| P17.18, P18.09 | `timeline/Selection.kt`, `timeline/ComposeSelection.kt`, `timeline/MessageActions.kt`, `timeline/QuoteGestures.kt`, `gesture/SwipeLayer.kt`, `SwipeLayerTest.kt`, `InstalledChatPluginTest.kt`, `MountedPinTest.kt` |
| P17.19 | `timeline/JumpMotion.kt`, `timeline/JumpTarget.kt`, `JumpTargetTest.kt`, `ChatPlugins.kt`, `RouteHost.kt`, `ui/phone` files `plugin/AppPlugin.kt`, `shell/InstalledRoutes.kt`, `shell/StoryPhone.kt`, `InstalledRoutesTest.kt` |
| P17.20 | `timeline/Counters.kt`, `TimelinePerfTest.kt` |
| P17.21 | `app/build.gradle.kts`, `apps/chat/build.gradle.kts`, `apps/chat/src/benchmark/kotlin/studio/apps/chat/BenchmarkConversation.kt`, `apps/chat/src/testBenchmark/kotlin/studio/apps/chat/BenchmarkConversationTest.kt`, `app/src/benchmark/kotlin/studio/app/ChatScrollActivity.kt`, `app/src/benchmark/AndroidManifest.xml`, `benchmark/build.gradle.kts`, `benchmark/src/androidTest/AndroidManifest.xml`, `benchmark/src/androidTest/kotlin/studio/benchmark/ChatScrollBenchmark.kt`, `benchmark/src/test/kotlin/studio/benchmark/ColdStartOrderTest.kt`, `docs/benchmarks.md` |
| P17.22 | `TimelineMemoryTest.kt`, `timeline/Timeline.kt` |
| P17.23 | `TimelineRobustShotsTest.kt`, `timeline-robust-*.png`, `timeline/MessageGraphics.kt` |
| P17.24 | `TimelineShotsTest.kt`, `EpisodeShotHost.kt`, `timeline-*.png` |
| P17.25 | `docs/book1/phase-17-report.md` |

## Independent review record
- P17.01 · 5 passed, 1 suites, 0 skipped · 4 checked, 1 watched
- P17.02 · 5 passed, 2 suites, 0 skipped · 4 checked, 1 watched
- P17.03 · 2 passed, 1 suites, 0 skipped · 4 checked, 1 watched
- P17.04 · 2 passed, 1 suites, 0 skipped · 4 checked, 1 watched
- P17.05 · 3 passed, 3 suites, 0 skipped · 4 checked, 1 watched
- P17.06 · 3 passed, 2 suites, 0 skipped · 4 checked, 1 watched
- P17.07 · 3 passed, 1 suites, 0 skipped · 4 checked, 1 watched
- P17.08 · 12 passed, 6 suites, 0 skipped · 4 checked, 1 watched
- P17.13 · 8 passed, 2 suites, 0 skipped · 4 checked, 1 watched
- P17.14 · 2 passed, 1 suites, 0 skipped · 4 checked, 1 watched
- P17.17 · 8 passed, 2 suites, 0 skipped · 4 checked, 1 watched
- P17.18 · 15 passed, 8 suites, 0 skipped · 4 checked, 1 watched
- P17.23 · 2 passed, 1 suites, 0 skipped · 4 checked, 1 watched
- P17.09 · 6 passed, 2 suites, 0 skipped · 4 checked, 1 watched
- P17.10 · 2 passed, 2 suites, 0 skipped · 4 checked, 1 watched
- P17.11 · 3 passed, 2 suites, 0 skipped · 4 checked, 1 watched
- P17.12 · 5 passed, 3 suites, 0 skipped · 4 checked, 1 watched
- P17.15 · 6 passed, 4 suites, 0 skipped · 4 checked, 1 watched
- P17.16 · 12 passed, 5 suites, 0 skipped · 4 checked, 1 watched
- P17.19 · 8 passed, 3 suites, 0 skipped · 4 checked, 1 watched
- P17.20 · 2 passed, 1 suites, 0 skipped · 4 checked, 1 watched
- P17.24 · 2 passed, 1 suites, 0 skipped · 4 checked, 1 watched
- P17.21 · 8 passed, 3 suites, 0 skipped · U pair checked midpoint, 3 watched
- P17.22 · 1 passed, 1 suites, 0 skipped · 4 checked, 1 watched
- P17.25 · 23 min 11 s, 2,000-row replay · 4 checked, 1 watched

## Source integration inventory

On `8364a14d`, 0 of 762 production files were unreferenced by other production files. None belonged to Phase 17.
The compiler counted total, skippable and unstable composables in that order. The results were app 23/23/0, chat 173/133/0, files 2/2/0, phone 65/56/0.

## Integrated phase check

[GitHub run 51708868842](https://github.com/abhishekpushp07-debug/eyes/actions/runs/51708868842) passed on `4922a95d` in 23 min 11 s. The ledger check, compiler checks,
reference comparisons and title simulations passed. Worker 4 checked and worker 1 watched.
Device scrolling measurements remain pending.
