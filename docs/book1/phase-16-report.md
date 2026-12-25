# Phase 16 · List of chats

## Integrated list check

The registered chat and messages plugins read app identifiers, thread ownership, and title overrides from the loaded pack. Opening a row pushes its thread onto the phone stack. Returning keeps the list position. The group and contact sheets use the revealed timeline. Missing descriptions stay hidden. Contact numbers are masked. No biography or event time was invented.

The three Episode 1 checkpoints come from a 36-input replay on the best route through the compiled pack. The first two checkpoints use the first revealed event in each group because neither checkpoint needs a synthetic creation notice. The [ordered comparison](../../apps/chat/src/test/resources/list-checkpoints.tsv) records each thread by zero-based cast index, then preview category, grapheme count, and badge. Category 0 is text, 1 is media, 2 is a pill, and −1 is empty.

| Checkpoint | Rows | Text | Media | Pills | Empty | Graphemes | Unread |
|---|---:|---:|---:|---:|---:|---:|---:|
| First group | 6 | 2 | 0 | 1 | 3 | 240 | 0 |
| Second group | 7 | 4 | 0 | 0 | 3 | 355 | 0 |
| Ending | 16 | 14 | 0 | 1 | 1 | 1263 | 0 |

Both the Phase 14 source (`36128056`) and the joined list (`1c703121`)
passed the installed three-checkpoint test. The first and final records
changed. The earlier second record still matched without edits.
The numeric replay matched byte for byte on the frozen `6b82d6b8` and
`a907f6c6` runtimes. The independent checker changed the first group’s second
preview length and the mounted test failed at that row. Restoring the length
passed all three checkpoints.

In a 40-row list, revealing one message changed one row. Revealing another message and moving the row changed that row once more. All 100 typing changes updated just the preview, with no additional full-row compositions. The Compose performance review checked the lazy item keys and types, state reads, effects, drawing, and modifiers. Each list row now uses its known 48 dp portrait size directly. Header and info portraits keep their 40 dp and 88 dp sizes.

### Corrections and checks

- The shared test driver now accepts offered evidence before a bound proof, using the same first-right policy as the existing season test.
- A media pill can have a projected label without a raw title field. The comparator now asks the engine for that label. All expected preview values and assertion limits are unchanged.
- The ending checkpoint puts cast index 24 in row 13. It has revealed activity and an empty preview. The independent 36-input trace and the displayed list agree on all 16 ending rows. The first group now includes the projected pill preview, which raises the total from 139 to 240 graphemes.
- The binding tests passed six seed cases and seven group-info cases. The three lexicon checks passed.
- A second worker reviewed all 15 list and information references. The fresh comparison passed. The extra 360 dp view checks text at 1.5×.
- The contact and group sheets, the shared gallery and message details now get a finite viewport inside the kit sheet. The installed test opens a contact, returns, opens message details and checks the sent time.

The installed walk opened the first visible conversation from the list, checked its contact sheet, returned to the conversation and backed out to the list. The next unrevealed message stayed hidden.

The independent comparison found a blank group list below the correct heading. For this scene the host now waits for a measured row with an active long press before taking the image. All 15 reference files remain unchanged.

The movement review sampled 11 frames each for a rising conversation, an unread badge and a new thread in both motion settings. At 80 ms and 112 ms two portraits overlapped in the rising row. A vertical scan through a 48 dp portrait found continuous runs of 65 and 67 pixels at unit density. The row now uses the list surface behind its content and the first row draws above its neighbours. A new conversation reveals the portrait and labels from the top without stretching them. Under reduced motion the order changes immediately, while badges and new rows fade in.

The watcher approved all 66 replacement frames. A final check found that assigning drawing depth to stationary rows could reverse the order of their accessibility nodes. The list now gives only moving rows extra depth. The installed test confirmed that reduced motion kept the newest conversation first and marked only that conversation as read. At 80 and 112 ms the longest painted run through the portrait fell to 46 pixels. The checker reproduced the installed list and its 15 images. In two isolated negative tests the lexicon rule rejected a hardcoded label in both a chat and a surface. The same checks accepted both labels when resolved through the lexicon.

The current motion regression records 11 frames each for a rise of three places and for new-thread entry in both motion settings. Placement shows an intermediate painted frame in normal mode and snaps in reduced motion. Entry changes through intermediate frames in both modes. The watcher approved the 44-frame strip, which adds one 73,817-byte reference.

### Additional integration evidence

- The compiler and pack reader checked three emitter cases and three readbacks. Seed rows have negative sequence numbers. They do not count as incoming messages or signal presence. The first 20 mini reveals and one typing change matched the expected list.
- In the earlier component check, all 24 Episode 1 choice prefixes reached the bound group evidence. Twelve reached the earlier sequence and twelve followed a retry. The page checks the displayed grant and reconstructs membership from the revealed history. Earlier membership cannot reveal a future removal.
- Six viewport profiles covered 174 accessible rows. Anonymous contact and thread metadata hid both sender and portrait. Fifty live messages caused no extra header composition.
- Returning through a notification originally reset the list offset. Waiting for the resumed selector preserved the first key and the eight-pixel offset, including across an insertion. After the 300 ms exposure threshold the visible thread was read and a second thread stayed unread.
- A message link requires an exact visible sequence in the captured episode. Positive message numbers can repeat after an episode change, so a saved bookmark must also keep the episode identifier.

No missing info required invented data. There are no open questions for the owner or outstanding device measurements for this phase.

## P16.06 · Archive history and replay

The first mini episode still has all 60 original entries. Two archive messages with 15 words are already present on arrival. The simulator now measures coverage over the 58 executable instructions, with all 58 reached. It reads the two earlier messages once on first entry, without issuing new deliveries or changing the sequence number. The first-right route has 267 words. The committed transcripts, route expectations and result for 400 seasons stayed unchanged.

### What the installed conversation shows

A count-only history entry uses the title’s wording. The mounted case supplies 212 earlier messages. The label has no expand action and contributes nothing to unread counts. The avatar now draws through the installed image provider. Contact details list only groups shared at the revealed point in the story. They follow membership changes without exposing a future addition or removal.

The installed membership test verifies six pills. It resolves a contact’s identifier, display name and alias to one display name and uses the title’s second-person wording for the player. Unknown and missing contacts use the masked label. The membership reference adds one 22,933-byte image.

The header gets presence and messages from the same publication. It retains the author’s punctuation in “20.52”. The profile has no separate presence duration, so the director uses the configured time between bubbles. With a 257 ms interval the indicator was still visible at 256 ms of active playback and expired at 257 ms. Pausing stops that clock. Replay, existing history and removed contacts do not start an online indication.

The conversation header now offers the same scoped search as the long-press menu. Its 48 dp options button opens a popup with the title’s search wording and an explanation that search is unavailable. The installed test checks that the disabled option has no click action. Search remains disabled until the Phase 21 surface is available.

The first unread item sits 80 px below the top in a 240 px viewport. A short unread suffix stays at the bottom. A fresh arrival leaves a reader who scrolled up on the same row. At 1.5× text size the four 360 px wide list targets start at 0, 84, 168 and 252 px, with the last ending at 336 px. Earlier the first target appeared last in reading order because a stationary row still had extra drawing depth.

The installed list walk follows a synthetic episode with one saved Send. An incoming row rises and shows one unread item. Opening it acknowledges the displayed message. A newly visible thread preserves the list’s measured anchor. A shade tap opens the first unread message in that thread, and Back restores the same list row and pixel position. The decoded atomic save still holds the original one-input journal.

The first mounted test returned to Home after a shade tap. The phone now resolves
the registered app root before a thread. It publishes both routes in one change,
so focus and the saved view never report an intermediate visit to the list.
On `f765dac1` the installed walk and nine phone navigation, restoration and
lifecycle checks passed. The six-notice opening still passed after the join.
The independent checker reopened the shade destination without its list parent.
Back then reached Home and the mounted test failed at the saved list anchor.
Restoring the parent-aware route passed the walk.

## Checks by pocket

118 of 118 tests passed across 47 suites. These totals count each method once across the focused runs. Some suites support more than one pocket. The final row lists supporting tests for the phase report.

P16.11 also checked that clearing the source collections left the published administrator list and membership details intact.

| Pocket | Test suites | Passed |
|---|---|---:|
| P16.01 | `ChatPluginTest`, `InstalledChatPluginTest`, `SessionThreadListTest`, `LiveSessionThreadListTest` | 9/9 |
| P16.02 | `ThreadRowsTest` | 4/4 |
| P16.03 | `ThreadRowShotsTest` | 1/1 |
| P16.04 | `ThreadKindsShotsTest` | 1/1 |
| P16.05 | `SkinShotsTest`, `LiveSkinTest` | 4/4 |
| P16.06 | `SeedBindingTest`, `MountedHistoryTest` | 7/7 |
| P16.07 | `SeedsTest` | 6/6 |
| P16.08 | `ThreadHeaderShotsTest`, `SessionHeaderTest` | 6/6 |
| P16.09 | `PresenceTest`, `PresenceTrackTest`, `SessionHeaderTest` | 12/12 |
| P16.10 | `InfoPagesTest`, `InfoEvidenceTest`, `RevealedInfoTest` | 15/15 |
| P16.11 | `GroupInfoShotsTest`, `GroupBehaviourShotsTest`, `GroupLexiconTest`, `GroupProjectionTest` | 11/11 |
| P16.12 | `ContactInfoShotsTest`, `HiddenContactSessionTest`, `UnknownNumberShotsTest`, `CommonGroupsTest` | 6/6 |
| P16.13 | `MembershipPillsShotsTest` | 3/3 |
| P16.14 | `SearchEntryTest` | 2/2 |
| P16.15 | `ThreadListPerfTest` | 1/1 |
| P16.16 | `ReadTrackingTest`, `MountedExposureTest`, `UnreadPositionTest` | 8/8 |
| P16.17 | `ListMotionShotsTest`, `ChatMotionTest` | 4/4 |
| P16.18 | `RowMenuTest` | 1/1 |
| P16.19 | `ChatListShotsTest` | 1/1 |
| P16.20 | `ChatListFlowTest` | 3/3 |
| P16.21 | `ChatLinksTest`, `SavedLineRouteTest` | 3/3 |
| P16.22 | `ChatAvatarsTest`, `AvatarSessionThreadListTest` | 3/3 |
| P16.23 | `ChatStringsTest`, `LexiconsTest` | 5/5 |
| P16.24 | `ChatListA11yTest` | 3/3 |
| P16.25 | `E1ListCheckpointsTest`, `ListCheckpointPrivacyTest` | 3/3 |

The independent checker changed the fallback link from the last revealed sequence to the first. The route test caught the change, reporting −1 in place of 6.

## Files changed during integration

The table groups the changes by pocket. Chat source names are relative to `studio/apps/chat`. Tests live in the test source set and reference images in `apps/chat/src/test/snapshots`. The engine entries use paths relative to `engine/src/main/kotlin/studio/engine` under `engine/`. Other modules are named explicitly.

| Pockets | Files |
|---|---|
| P16.01, P16.05, P16.21 | `ChatContent.kt`, `ChatPlugin.kt`, `ChatRoutes.kt`, `LiveSkinTest.kt`, `ChatPlugins.kt`, `RouteHost.kt`, `MessengerScreen.kt`, `InstalledChatPluginTest.kt`, `SavedLineRouteTest.kt` |
| P16.02 | `engine/query/ThreadRows.kt`, `ThreadRowsTest.kt` |
| P16.03, P16.04, P16.08, P16.22 | `list/ThreadRow.kt`, `Avatars.kt`, `ChatTheme.kt`, `SessionAvatars.kt`, `thread/SessionHeader.kt`, `thread/ThreadHeader.kt` |
| P16.06 | `timeline/ComposeTimeline.kt`, `timeline/Timeline.kt`, `timeline/MessengerTimeline.kt`, `MountedHistoryTest.kt` |
| P16.09 | `engine/src/test/kotlin/studio/engine/EngineDriverTest.kt`, `engine/src/test/kotlin/studio/engine/FirstRightInput.kt`, `engine/director/PresenceTrack.kt`, `engine/director/Director.kt`, `engine/director/Playback.kt`, `engine/director/RestorePlayback.kt`, `engine/query/Selectors.kt`, `engine/query/ThreadPresence.kt`, `thread/HeaderProjection.kt`, `thread/SessionHeader.kt`, `SessionHeaderTest.kt`, `PresenceTrackTest.kt` |
| P16.11, P16.12 | `info/ContactInfoScreen.kt`, `info/GroupProjection.kt`, `info/SessionGroupInfo.kt`, `GroupProjectionTest.kt`, `info/MessengerInfo.kt`, `info/GroupInfoScreen.kt`, `MessengerScreen.kt`, `InstalledChatPluginTest.kt`, `CommonGroupsTest.kt` |
| P16.13 | `thread/MembershipPills.kt`, `timeline/EventRow.kt`, `MembershipPillsShotsTest.kt`, `chat-membership-*.png`, `timeline-group-*.png` |
| P16.14, P16.18 | `list/SearchEntry.kt`, `list/RowMenu.kt`, `thread/SessionHeader.kt`, `thread/ThreadHeader.kt`, `SearchEntryTest.kt`, `script/model/LexKeys.kt`, `script/model/Lexicons.kt` |
| P16.15 | `list/ThreadList.kt`, `list/SessionThreadList.kt`, `ui/kit/src/main/kotlin/studio/ui/kit/components/Lists.kt`, `ui/kit/src/test/kotlin/studio/ui/kit/ListsTest.kt` |
| P16.16 | `thread/ReadTracking.kt`, `thread/UnreadDivider.kt`, `timeline/DisplayTracker.kt`, `timeline/MessengerTimeline.kt`, `timeline/UnreadPosition.kt`, `ReadTrackingTest.kt`, `UnreadPositionTest.kt`, `MountedExposureTest.kt` |
| P16.17 | `list/ListMotion.kt`, `ChatTheme.kt`, `list/SessionThreadList.kt`, `list/ThreadList.kt`, `ListMotionShotsTest.kt`, `ChatMotionTest.kt`, `SessionThreadListTest.kt`, `LiveSessionThreadListTest.kt`, `AvatarSessionThreadListTest.kt`, `chat-list-motion-*.png` |
| P16.19, P16.24 | `ChatListShotsTest.kt`, `EpisodeShotHost.kt`, `chat-list-*.png` |
| P16.20 | `ChatListFlowTest.kt`, `ListShadeWalk.kt`, `ExchangeSlot.kt`, `ui/phone/src/main/kotlin/studio/ui/phone/shell/SessionNavigation.kt` |
| P16.23 | `ChatStrings.kt`, `script/model/src/main/kotlin/studio/script/model/Lexicons.kt`, `ChatStringsTest.kt` |
| P16.25 | `apps/chat/build.gradle.kts`, `EpisodeListSession.kt`, `E1ListCheckpointsTest.kt`, `apps/chat/src/test/resources/list-checkpoints.tsv`, `docs/book1/phase-16-report.md` |

## Source integration inventory

On `3b4a229b`, 0 of 762 production files were unreferenced by other production files. None belonged to Phase 16.
The compiler counted total, skippable and unstable composables in that order. The results were app 23/23/0, chat 173/133/0, files 2/2/0, phone 65/56/0.

## Benchmark source check

[Run 51698295319](https://github.com/abhishekpushp07-debug/eyes/actions/runs/51698295319)
stopped at `:apps:chat:compileBenchmarkKotlin` after 14 min 52 s.
The same task failed locally in 37 seconds. The chat benchmark called
`rememberTimelineState`, which now belongs only to the test fixture.
The benchmark in `f296aa46` uses the installed timeline’s key lookup.
It requires the middle row to exist, so a missing key cannot silently
change the measured start. The original 2,000 rows and counters are intact.
The benchmark variant compiled, both mounted checks passed without skips,
and `:benchmark:assemble` succeeded in the same 2 min 11 s run.

## Chat labels and binding guide

[Run 51701365826](https://github.com/abhishekpushp07-debug/eyes/actions/runs/51701365826)
reported `:apps:chat:testDebugUnitTest` and `:script:compiler:test` after
20 min 3 s. The local chat run passed 460 of 461 cases without skips.
Only the key count failed. The conversation menu adds `chat.more` to the
previous 53 keys. At `18ed79ab`, all 54 keys are distinct and have defaults.
Both chat checks and the three model checks passed. Removing only the
English menu default yielded `<chat.more>` and failed the new assertion.
Both chat checks passed again after restoration.

The local compiler run passed 228 of 230 cases. The binding guide omitted
two accepted keys. At `ee391416` the table covers all 81 keys and 14 binding
diagnostics. Its reference test passed. The second local failure was a
timing test that the hosted workflow schedules separately.

Episode 1 measured 29.271 ms with the compiler suite and 24.726 ms in the
split run with guide verification. With both local work queues reserved,
`:script:compiler:clockTest` alone measured 14.046, 13.328, 4.621, 7.833,
4.569 and 2.640 ms for Episodes 1–6. All six passed the unchanged 15 ms
limit. No reader, fixtures, JVM settings or timing tests changed.

## Integrated phase check

[GitHub run 51705319934](https://github.com/abhishekpushp07-debug/eyes/actions/runs/51705319934) passed on `7f0e4c11` in 26 min 16 s. The ledger check, compiler checks,
reference comparisons and title simulations passed. Worker 4 checked and worker 1 watched.

## Independent review record
- P16.01 · 9 passed, 4 suites, 0 skipped · 4 checked, 1 watched
- P16.16 · 8 passed, 3 suites, 0 skipped · 4 checked, 1 watched
- P16.03 · 1 passed, 1 suites, 0 skipped · 4 checked, 1 watched
- P16.05 · 4 passed, 2 suites, 0 skipped · 4 checked, 1 watched
- P16.08 · 6 passed, 2 suites, 0 skipped · 4 checked, 1 watched
- P16.13 · 3 passed, 1 suites, 0 skipped · 4 checked, 1 watched
- P16.14 · 2 passed, 1 suites, 0 skipped · 4 checked, 1 watched
- P16.21 · 3 passed, 2 suites, 0 skipped · 4 checked, 1 watched
- P16.04 · 1 passed, 1 suites, 0 skipped · 4 checked, 1 watched
- P16.11 · 11 passed, 4 suites, 0 skipped · 4 checked, 1 watched
- P16.15 · 1 passed, 1 suites, 0 skipped · 4 checked, 1 watched
- P16.18 · 1 passed, 1 suites, 0 skipped · 4 checked, 1 watched
- P16.22 · 3 passed, 2 suites, 0 skipped · 4 checked, 1 watched
- P16.23 · 54 labels, 5 passed, 0 missing · 4 checked, 1 watched
- P16.12 · 6 passed, 4 suites, 0 skipped · 4 checked, 1 watched
- P16.17 · 4 passed, 2 suites, 0 skipped · 4 checked, 1 watched
- P16.20 · 3 passed, 1 suites, 0 skipped · 4 checked, 1 watched
- P16.19 · 1 passed, 1 suites, 0 skipped · 4 checked, 1 watched
- P16.24 · 3 passed, 1 suites, 0 skipped · 4 checked, 1 watched
- P16.25 · 26 min 16 s, 3 inbox checkpoints · 4 checked, 1 watched
