# Phase 16 · List of chats

## Integrated list check

The registered chat and messages plugins read app identifiers, thread ownership, and title overrides from the loaded pack. Opening a row pushes its thread onto the phone stack. Returning keeps the list position. The group and contact sheets use the revealed timeline. Missing descriptions stay hidden. Contact numbers are masked. No biography or event time was invented.

The mounted Episode 1 test matched all three checkpoints on the best route through the compiled pack. The first two checkpoints use the first revealed event in each group because neither checkpoint needs a synthetic creation notice. The [ordered comparison](../../apps/chat/src/test/resources/list-checkpoints.tsv) records each thread by zero-based cast index, then preview category, grapheme count, and badge. Category 0 is text, 1 is media, 2 is a pill, and −1 is empty.

| Checkpoint | Rows | Text | Media | Pills | Empty | Graphemes | Unread |
|---|---:|---:|---:|---:|---:|---:|---:|
| First group | 6 | 3 | 0 | 0 | 3 | 139 | 0 |
| Second group | 7 | 4 | 0 | 0 | 3 | 355 | 0 |
| Ending | 16 | 14 | 0 | 1 | 1 | 1263 | 0 |

In a 40-row list, revealing one message changed one row. Revealing another message and moving the row changed that row once more. All 100 typing changes updated just the preview, with no additional full-row compositions. The Compose performance review checked the lazy item keys and types, state reads, effects, drawing, and modifiers. Each list row now uses its known 48 dp portrait size directly. Header and info portraits keep their 40 dp and 88 dp sizes.

### Corrections and checks

- The shared test driver now accepts offered evidence before a bound proof, using the same first-right policy as the existing season test.
- A media pill can have a projected label without a raw title field. The comparator now asks the engine for that label. All expected preview values and assertion limits are unchanged.
- The earlier ending placed cast index 24 at row 13. It is a preexisting thread with zero emitted items and zero final VM rows in the current practice pack. The order from the accepted input trace and the final VM state agree on row 16. The comparison now checks that order separately from the displayed list.
- The binding tests passed six seed cases and seven group-info cases. The three lexicon checks passed.
- A second worker reviewed all 15 list and information references. The fresh comparison passed. The extra 360 dp view checks text at 1.5×.
- The contact and group sheets, the shared gallery and message details now get a finite viewport inside the kit sheet. The installed test opens a contact, returns, opens message details and checks the sent time.

The installed walk opened the first visible conversation from the list, checked its contact sheet, returned to the conversation and backed out to the list. The next unrevealed message stayed hidden.

The independent comparison found a blank group list below the correct heading. For this scene the host now waits for a measured row with an active long press before taking the image. All 15 reference files remain unchanged.

The movement review sampled 11 frames each for a rising conversation, an unread badge and a new thread in both motion settings. At 80 ms and 112 ms two portraits overlapped in the rising row. A vertical scan through a 48 dp portrait found continuous runs of 65 and 67 pixels at unit density. The row now uses the list surface behind its content and the first row draws above its neighbours. A new conversation reveals the portrait and labels from the top without stretching them. Under reduced motion the order changes immediately, while badges and new rows fade in.

The watcher approved all 66 replacement frames. A final check found that assigning drawing depth to stationary rows could reverse the order of their accessibility nodes. The list now gives only moving rows extra depth. The installed test confirmed that reduced motion kept the newest conversation first and marked only that conversation as read. At 80 and 112 ms the longest painted run through the portrait fell to 46 pixels. The checker reproduced the installed list and its 15 images. In two isolated negative tests the lexicon rule rejected a hardcoded label in both a chat and a surface. The same checks accepted both labels when resolved through the lexicon.

### Additional integration evidence

- The compiler and pack reader checked three emitter cases and three readbacks. Seed rows have negative sequence numbers. They do not count as incoming messages or signal presence. The first 20 mini reveals and one typing change matched the expected list.
- In the earlier component check, all 24 Episode 1 choice prefixes reached the bound group evidence. Twelve reached the earlier sequence and twelve followed a retry. The page checks the displayed grant and reconstructs membership from the revealed history. Earlier membership cannot reveal a future removal.
- Six viewport profiles covered 174 accessible rows. Anonymous contact and thread metadata hid both sender and portrait. Fifty live messages caused no extra header composition.
- Returning through a notification originally reset the list offset. Waiting for the resumed selector preserved the first key and the eight-pixel offset, including across an insertion. After the 300 ms exposure threshold the visible thread was read and a second thread stayed unread.
- A message link requires an exact visible sequence in the captured episode. Positive message numbers can repeat after an episode change, so a saved bookmark must also keep the episode identifier.

No missing info required invented data. There are no open questions for the owner or outstanding device measurements for this phase.

## P16.06 · Archive history and replay

The first mini episode still has all 60 original entries. Two archive messages with 15 words are already present on arrival. The simulator now measures coverage over the 58 executable instructions, with all 58 reached. It reads the two earlier messages once on first entry, without issuing new deliveries or changing the sequence number. The first-right route has 267 words. The committed transcripts, route expectations and result for 400 seasons stayed unchanged.

## Checks by pocket

98 of 98 tests passed across 41 suites. These totals count each method once across the focused runs. Some suites support more than one pocket. The final row lists supporting tests for the phase report.

P16.11 also checked that clearing the source collections left the published administrator list and membership details intact.

| Pocket | Test suites | Passed |
|---|---|---:|
| P16.01 | `ChatPluginTest`, `InstalledChatPluginTest`, `SessionThreadListTest`, `LiveSessionThreadListTest` | 9/9 |
| P16.02 | `ThreadRowsTest` | 3/3 |
| P16.03 | `ThreadRowShotsTest` | 1/1 |
| P16.04 | `ThreadKindsShotsTest` | 1/1 |
| P16.05 | `SkinShotsTest`, `LiveSkinTest` | 4/4 |
| P16.06 | `SeedBindingTest` | 6/6 |
| P16.07 | `SeedsTest` | 6/6 |
| P16.08 | `ThreadHeaderShotsTest`, `SessionHeaderTest` | 5/5 |
| P16.09 | `PresenceTest` | 6/6 |
| P16.10 | `InfoPagesTest`, `InfoEvidenceTest`, `RevealedInfoTest` | 15/15 |
| P16.11 | `GroupInfoShotsTest`, `GroupBehaviourShotsTest`, `GroupLexiconTest`, `GroupProjectionTest` | 9/9 |
| P16.12 | `ContactInfoShotsTest`, `HiddenContactSessionTest`, `UnknownNumberShotsTest` | 4/4 |
| P16.13 | `MembershipPillsShotsTest` | 1/1 |
| P16.14 | `SearchEntryTest` | 1/1 |
| P16.15 | `ThreadListPerfTest` | 1/1 |
| P16.16 | `ReadTrackingTest` | 4/4 |
| P16.17 | `ListMotionShotsTest`, `ChatMotionTest` | 3/3 |
| P16.18 | `RowMenuTest` | 1/1 |
| P16.19 | `ChatListShotsTest` | 1/1 |
| P16.20 | `ChatListFlowTest` | 2/2 |
| P16.21 | `ChatLinksTest` | 1/1 |
| P16.22 | `ChatAvatarsTest`, `AvatarSessionThreadListTest` | 3/3 |
| P16.23 | `ChatStringsTest`, `LexiconsTest` | 5/5 |
| P16.24 | `ChatListA11yTest` | 3/3 |
| P16.25 | `E1ListCheckpointsTest`, `ListCheckpointPrivacyTest` | 3/3 |

The independent checker changed the fallback link from the last revealed sequence to the first. The route test caught the change, reporting −1 in place of 6.

## Files changed during integration

The table groups the changes by pocket. Chat source names are relative to `studio/apps/chat`. Tests live in the test source set and reference images in `apps/chat/src/test/snapshots`. Other modules are named explicitly.

| Pockets | Files |
|---|---|
| P16.01, P16.05, P16.21 | `ChatContent.kt`, `ChatPlugin.kt`, `ChatRoutes.kt`, `LiveSkinTest.kt`, `ChatPlugins.kt`, `RouteHost.kt`, `MessengerScreen.kt`, `InstalledChatPluginTest.kt` |
| P16.03, P16.04, P16.08, P16.22 | `list/ThreadRow.kt`, `Avatars.kt`, `ChatTheme.kt`, `SessionAvatars.kt`, `thread/SessionHeader.kt`, `thread/ThreadHeader.kt` |
| P16.09 | `engine/src/test/kotlin/studio/engine/EngineDriverTest.kt`, `engine/src/test/kotlin/studio/engine/FirstRightInput.kt` |
| P16.11, P16.12 | `info/ContactInfoScreen.kt`, `info/GroupProjection.kt`, `info/SessionGroupInfo.kt`, `GroupProjectionTest.kt`, `info/MessengerInfo.kt`, `info/GroupInfoScreen.kt`, `MessengerScreen.kt`, `InstalledChatPluginTest.kt` |
| P16.14, P16.18 | `list/SearchEntry.kt`, `list/RowMenu.kt` |
| P16.15 | `list/ThreadList.kt`, `list/SessionThreadList.kt`, `ui/kit/src/main/kotlin/studio/ui/kit/components/Lists.kt`, `ui/kit/src/test/kotlin/studio/ui/kit/ListsTest.kt` |
| P16.16 | `thread/ReadTracking.kt`, `timeline/DisplayTracker.kt`, `timeline/MessengerTimeline.kt` |
| P16.17 | `list/ListMotion.kt`, `ChatTheme.kt`, `list/SessionThreadList.kt`, `list/ThreadList.kt`, `ListMotionShotsTest.kt`, `ChatMotionTest.kt`, `SessionThreadListTest.kt`, `LiveSessionThreadListTest.kt`, `AvatarSessionThreadListTest.kt` |
| P16.19, P16.24 | `ChatListShotsTest.kt`, `EpisodeShotHost.kt`, `chat-list-*.png` |
| P16.23 | `ChatStrings.kt`, `script/model/src/main/kotlin/studio/script/model/Lexicons.kt`, `ChatStringsTest.kt` |
| P16.25 | `apps/chat/build.gradle.kts`, `EpisodeListSession.kt`, `E1ListCheckpointsTest.kt`, `apps/chat/src/test/resources/list-checkpoints.tsv`, `docs/book1/phase-16-report.md` |
