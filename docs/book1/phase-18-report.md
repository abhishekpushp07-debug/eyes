# Phase 18 · Sending and live conversations

## Integrated review on 24 December

The installed conversation now uses the shell's current playback, the kit
palette and typography, and the director's revealed input. A held action
must still belong to the active host, version, thread and control. A reply
preview can be dismissed without sending anything.

The Compose review moved the travelling message's position queries to its
drawing layer. Outgoing rows retain placement coordinates and no longer
subscribe to global movement during every scroll. The gallery measures the
available width once and keys repeated album entries by sequence, page and
asset. The layout tests below measure composition counts. Device smoothness
still needs a release build on a phone.

### Sending and input validation

| Exercise | Result on the combined checkout |
| --- | --- |
| Seed 82, 500 attempted presses | The VM accepted 145 distinct versions and the journal contained exactly 145 sends. The fixture supplies 500 lines to keep the test running after each acceptance. |
| Repeated controls | Ten presses in 100 ms sent once. Two concurrent options produced one choice. Ten invocations of the mounted send control issued one cue and advanced to the next line once. |
| Composer | One initial composition and no additional compositions during 30 unrelated updates. Changing the selector refreshed the field. |
| Bottom area | Two compositions, one field and one tray. The viewport lost 158 px. The visible anchor stayed at index 50 with a 13 px offset through three checks. |
| Active time | Paused and disabled timers emitted no idle indication. A fresh input starts its own 20 and 60 second deadlines. |

### Reviewed images

A second worker inspected the original 52 reference images from the joined chat and
kit modules. The 24 full conversation views include ten states in both
themes and four small-screen views at 1.3× type. There are also ten composer
views, three reply trays, four disappearing drafts, four flight samples and
seven views of notices, groups and message details. No image was blank and
no two images had identical pixels.

### Corrections during the joined walk

At the first send, the shell resized after drawing the button. Its
original action was correctly retired, but the mounted control still
referred to that old action. The surface generation now invalidates
the control when the bounds change. The flow also registers the four
temporary app destinations so an app notice can take focus while a
conversation is waiting.

The reply tray belongs to the thread named by the question. Switching
threads cannot move it. A pending proof stays attached to its revealed
message when the next player line becomes ready. Two controls can
coexist in one thread. A line waiting in a different thread leaves
the original prompt available with an empty, disabled composer.

The director owns the send deadline. Its remaining delay controls the
thin indicator. Pausing removes the bar. The resumed bar starts from
elapsed time, including a pace change made during the pause. Drawing
the bar cannot dispatch a send.

Seven captures measured 100, 200, 0, 100, 200, 100 and 200 painted
pixels on a 200 px track. The bar disappeared during the pause and
returned to half width on resume. Only the first two rows of pixels
changed across the seven frames.

The flight review found stretched type in the frames at 0, 70 and
140 ms. At 220 ms the travelling message covered the preceding row.
The revised flight uses the measured bubble width and reserves its
landing space. The call and delayed-message icons now leave space
before the label.

The watcher also inspected 85 additional motion frames across sending
and attachments, including 11 flight and 11 draft samples. The revised
flight keeps its type legible throughout the 220 ms movement. The final
frame leaves the previous row clear. The earlier joined build matched all 45
conversation and detail references in the live suite, plus the two call
and delay images. Those 47 comparisons include the six corrected images.

### Installed episode checks

The first proof follows the opening exchange at script line 97. The
fortieth saved input falls later. The two mounted tests check these
boundaries separately against an independent engine replay.

| Stop | Saved inputs | Semantic actions | Virtual time | Checkpoints | World hash |
| --- | ---: | ---: | ---: | ---: | --- |
| First proof | 12 | 27 | 142,900 ms | 10 of 10 | Matched |
| Longer practice walk | 40 | 102 | 542,000 ms | 10 of 10 | Matched |

The longer walk uses the joined shell at `f765dac1`. On the Phase 14
shell, it took 541,000 ms with the same action and checkpoint counts,
and its final world hash matched the engine replay.

Each checkpoint compares the active conversation, the types
and senders of its last three rows, the bottom control, status time and
app badges. Every accepted input advances the published count by one.
The saved journal must match the expected prefix on disk after each
action. The private run retains the actual hashes and checkpoints.

The first walk uses seven sends, a reply, a dialogue choice, two cards
and the time keypad. The second repeats the opening, saves a visible
message and returns through Home and the launcher to a different
conversation for a proof. A failed route exposed two owners of focus.
The shell now owns focus when a conversation closes, and the test checks
the destination, open thread and focus after every notice tap.

All seven episode tests and both installed plugin tests passed on the
joined debug build. The two walks reproduced the input counts, action
counts and virtual times from the earlier focused run. The shell,
notices and chat use the installed components. Test stand-ins cover
the four other app destinations, decision sheets, later tools, pin
offers and the page word bank. Their production interfaces belong to
later phases.

### Arrivals and message details

Opening a viewer or information sheet pauses automatic following.
Arrivals count toward the chip on return, even when all the rows
fit on screen. Replacing a viewer keeps the conversation covered.

The first message sheet covered only the conversation rows. At 360 dp
and 1.3× type, a tap near the bottom reached Send and added a sixth
row. The sheet now covers the composer as well. Repeating that same tap
left five rows, zero send cues and identical pixels. A retained Send
action also left the session unchanged.

A revealed delay notice supplies the original typing time to the next
message and its details. The test uses a typing time of 23:59 before
a 00:01 delivery. Calls use the same wording as the notice layer.
An ending replaces the adjacent ringing row only for the same caller.
The tests now inspect the installed timeline and its measured messages.
They use the same kit pills, event labels and message metadata as play.
An action receives an icon or a forwarding count only when the script
provides the matching typed values.

Opening details on a single revealed photograph can resolve its active
file action once. Reopening after the action has advanced, selecting an
unrelated file or using a stale row does not resolve another action.
The compiler keeps capture time, file send time and device name separate
from picture descriptions and regions. Only explicitly bound stills
receive those details. A voice note or unrelated operation cannot carry
them. When details are absent, the encoded asset keeps its original form.

The message sheet and viewer request the same revealed photograph.
An album has no single file at the message level, so its message sheet
does not select an arbitrary image.
The message date anchors the file send time, and the file send time
anchors capture. A photograph taken at 23:58 and sent at 00:01 before
a 00:02 message uses the previous date for capture. A message with no
time can still show a supplied device name and report the read. It
cannot supply a date for either clock. The reviewer checked the two
dates and device in the installed 360 dp viewer. Three taps through the
open viewer made no change to the underlying session.

### Checks on the installed conversation

The sender’s colour now follows their contact identity. The first
incoming message in a group run shows the name and the last one has a
small avatar. The watcher compared the three revised group views with
the previous captures. At that point, the direct conversation kept all three references.
The list checks revealed unread text against the same member names and
aliases used in each bubble. A player mention can remain on an earlier
unread line while a newer line supplies the preview. The list shows
an at-sign beside the count until the read mark reaches that mention.
The unknown contact strip sits inside the oldest message row and leaves
the screen with it.

The accessible Reply action and a swipe now open the same quoted preview.
With touch exploration active, only a focused, uncovered conversation
queues incoming messages. The first visible frame is history. A voice
note contributes its transcript when available. The queue rechecks
that each message is still visible before the one-second batch is spoken.

### Cue checks

The six default events map to three sound requests and five haptic
requests. The checks include a custom override and a silent override.
The notice layer owns the focused incoming cue, so the conversation
does not issue a second one. No sound assets changed.

The ten ratings in `tools/device/feel-check-chat.md` remain pending-device.
An emulator cannot rate the timing of a touch, the comfort of one-handed
replies or the emotional effect of a disappearing draft.

### Joined checks on 25 December

At `d86fdae0`, 26 engine tests passed across six suites. The generated API
keeps the previous constructor and copy method. The six additions expose
an optional second sender. Both API inventory tests passed. Dropping the
first sender failed the group test. Reusing the raw typing map through a
pause failed the preview test. Both passed again with the original code.

The nine chat checks for P18.06 on `fa17fabe` include the installed inbox and
thread with two authored starts and a stop. The playback lifecycle check
passed separately. A primary-only collection lost the paired heading.
Painting only the first bubble lost the second speaker’s label. The mounted
test caught both changes and passed on restoration. Removing the ringing
pill in P18.13 changed the expected count from one to zero. It returned to
one on restoration. The three call checks passed together.

### Files and results by pocket

Kotlin names omit the file extension. The changed files cover this
integration and include shared code when two pockets depend on it.
In the 24 December baseline, 161 distinct test methods passed in 67 suites.
A method can cover several scenarios or images. Suites shared by two
pockets count once in that total. Later targeted checks are recorded
separately above. The last column gives the passing
method count and an observation from that pocket. The phase gate
and final reference comparisons are recorded separately.

| Pocket | Changed files | Checks | Results |
| --- | --- | --- | --- |
| P18.01 | `Composer`, `ComposerState`, `ComposerFixtures`, `ComposerA11yTest` | `ComposerTest`, `ComposerShotsTest`, `ComposerA11yTest`, `DirectorComposerTest`, `LocalizedComposerTest` | 11 passed. 10 images cover 5 states in 2 themes. A burst of 30 messages caused 0 extra compositions of the test's own field. In the app each message composes the field and the send button once, because every press belongs to the state it was drawn for. |
| P18.02 | `LiveSending`, `LiveFlight`, `SendFlightLayer`, `SessionControls`, `SendFlowShotsTest`, `InstalledChatTest`, `HeldControlTest` | `SendFlowTest`, `SendFlowShotsTest`, `InstalledChatTest`, `SessionControlsTest`, `HeldControlTest` | 23 passed. The first 16 ms frame showed the press. The 4 sampled flight positions span 0 to 220 ms. |
| P18.03 | `AutoSend`, `AutoSendProgress`, `LiveConversation`, `SendPlayback`, `PlaybackControls`, `AutoSendTest`, `AutoSendProgressTest` | `AutoSendTest`, `AutoSendProgressTest` | 6 passed. The 500 ms timer sent once. An early tap sent once and the cancelled timer sent 0 more. |
| P18.04 | `OpenInteraction`, `LiveConversation`, `WaitingActionsTest`, `OptionTray`, `ReplyChips`, `LocalizedReplyChips`, `OptionTrayTest`, `OptionTrayShotsTest`, `LocalizedReplyChipsTest` | `OptionTrayTest`, `OptionTrayShotsTest`, `OptionRetryTest`, `OptionTrayLineTest`, `LocalizedReplyChipsTest`, `OpenInteractionTest`, `WaitingActionsTest` | 20 passed. Both the shared-thread controls and a waiting line in another chat preserved the proof. 3 tray images cover 2 to 4 options. The 45-word test reached the fourth option at 1.3× type. |
| P18.05 | `LiveScenes` | `DraftGhostShotsTest`, `DraftKeyboardTest` | 3 passed. 4 draft images cover entry through deletion. All 91 samples in the tap test kept send disabled. |
| P18.06 | `Typing`, `Director`, `Selectors`, `RevealedRows`, `TypingPresence`, `SessionHeader`, `MessengerTimeline`, `TypingSwap` | `TypingPresenceTest`, `DirectorTypingTest`, `TypingSwapTest`, `MountedTypingPairTest` | 9 passed. Two group senders appear in start order. One frame after the stop the installed header, both bubbles and the inbox preview have cleared. |
| P18.07 | `Receipts`, `SessionReceiptTest` | `ReceiptsUiTest`, `SessionReceiptTest`, `DirectorReceiptsTest` | 6 passed. The preview switched to read as typing appeared. A second off-screen update left the row at 1 composition. |
| P18.08 | `ArrivalRouting`, `VisitViewport`, `VisitPauseTest`, `VisitViewportTest`, `ViewerCoverage`, `LiveAttachment`, `LiveConversation`, `FollowLatest`, `DisplayTracker`, `MessengerTimeline`, `FollowLatestTest` | `ArrivalRoutingTest`, `VisitPauseTest`, `VisitViewportTest`, `FollowLatestTest` | 9 passed. 5 arrival routes. A 24-row history kept its previous anchor under a sheet. A single-row history counted 2 arrivals under cover. |
| P18.09 | `SwipeLayer`, `ReplyBubble`, `QuoteGestures`, `QuotePreview`, `SwipeLayerTest` | `SwipeReplyTest`, `SwipeLayerTest`, `ReplyBubbleTest`, `LocalizedReplyBubbleTest` | 8 passed. A 60 dp drag fired once. A 40 dp drag and a diagonal drag fired 0 times. The moving bubble composed once. |
| P18.10 | `MessageMenu`, `MessageActions`, `MessengerTimeline`, `LiveConversation`, `ViewerCoverage`, `MessageSheetGuardTest` | `MessageMenuTest`, `MessageSheetGuardTest` | 2 passed. 1 save, 1 confirmation cue and 1 valid answer. Stale selections produced 0 extra submissions. The retained Send action and a physical tap through the sheet produced 0 send cues. |
| P18.11 | `AssetRef`, `PackReader`, `Placeholders`, `MessageInfo`, `MessageActions`, `PictureRead`, `PhotoViewer`, `ArtPlaceholderView`, `LiveAttachment`, `MessageInfoShotsTest`, `PictureReadTest`, `PictureDetailsTest`, `PictureDetailsBindingTest`, `PictureDetailsUiTest` | `MessageInfoShotsTest`, `PictureReadTest`, `PictureDetailsTest`, `PictureMetadataTest`, `PictureDetailsBindingTest`, `PictureBindingTest`, `PictureDetailsUiTest` | 15 passed. 9 binding and pack checks, 6 chat checks and 3 images. An explicit midnight kept its time while a date alone showed no clock. The matching file action resolved once. Unrelated and stale actions resolved 0 times. |
| P18.12 | `Delivery`, `InstalledPassage`, `MessageGraphics`, `MessengerTimeline`, `EventRow`, `MessageActions`, `DelayedMessageShotsTest` | `DelayedMessageShotsTest` | 2 passed. 1 image shows the delay pill and clock marker. The mounted row used the previous day for 23:59 and retained 00:01 for delivery. |
| P18.13 | `InstalledPassage`, `ConversationCalls`, `CallRows`, `EventRow`, `MessengerTimeline`, `CallPillsShotsTest` | `CallPillsShotsTest` | 3 passed. The ringing reference captures the installed call while the player send is pending. The completed reference shows a missed call, 3 missed calls, the 1:10 duration replacing ringing on the same row, and the follow-up note. Both references were verified and reviewed. |
| P18.14 | `BottomArea`, `LiveConversation`, `ChatServices` | `BottomAreaTest`, `BottomInsetsTest` | 3 passed. 6 exclusive controls. The list retained the same position through 3 height checks. |
| P18.15 | `LiveScenes`, `UnknownStrip`, `MessengerTimeline`, `InstalledUnknownTest` | `UnknownNumberShotsTest`, `InstalledUnknownTest` | 2 passed. 2 full conversation images cover the unknown number in both themes. The installed thread shows the strip once. Both actions are disabled and reveal no sender name. |
| P18.16 | `GroupBehaviourShotsTest`, `InstalledPassage`, `GroupBehaviour`, `GroupMentions`, `Spans`, `ThreadRow`, `ConversationCells`, `SessionThreadList`, `RouteHost`, `MessengerTimeline`, `MessageGraphics`, `GroupSenderColorTest` | `GroupBehaviourShotsTest`, `GroupLexiconTest`, `GroupSenderColorTest` | 4 passed. The installed group image shows 4 senders, 3 terminal avatars, a mention and a removed member. 12 sender colours were checked against both themes at a minimum contrast of 4.5 to 1. Three group references show the installed sender runs. |
| P18.17 | `ActionLines`, `EventRow`, `ActionLinesShotsTest` | `ActionLinesShotsTest` | 1 passed. 1 image includes 3 distinct action glyphs and a card for 2 forwarded messages. |
| P18.18 | `InputGuard`, `InputGuardTest`, `InstalledChatTest`, `HeldControlTest` | `InputGuardTest`, `InstalledChatTest`, `HeldControlTest`, `GuardedMessageTest`, `RewindGuardTest` | 23 passed. 500 presses yielded 145 accepted versions and exactly 145 saved sends. |
| P18.19 | `ChatCues`, `InstalledCues`, `QuoteGestures`, `MessageActions`, `MessengerTimeline` | `ChatCuesTest` | 1 passed. 6 events issued 3 sound and 5 touch requests. A custom override sent once and a silent one sent 0. |
| P18.20 | `ComposerA11yTest`, `ComposerA11y`, `LiveConversation`, `SpeakerWords`, `AnnounceArrivals`, `DisplayTracker`, `QuoteGestures`, `SpokenRowsTest` | `ComposerA11yTest`, `IncomingAnnouncementsTest`, `SpokenRowsTest` | 7 passed. 3 controls measured at least 48 dp on each side. 3 arrivals yielded 1 announcement. The installed Reply action opens one photo preview without sending anything. A replay or a retreat of the visible message list produced no extra announcement. |
| P18.21 | `ExchangePlan`, `ExchangeWalk`, `ExchangeSlot`, `ExchangePlaceholders`, `EpisodeUiTrace`, `PracticePrefix`, `PracticeControls`, `PracticePanel`, `E1ChatFlowTest` | `E1ChatFlowTest` | 7 passed. 10 checkpoints per walk. Independent world hashes matched after 12 and 40 saved inputs. |
| P18.22 | `LiveScenes`, `ChatLiveShotsTest` | `ChatLiveShotsTest` | 5 passed. 53 images in all. This suite covers 24 conversation views and 21 details. Other suites cover the remaining 8, including the ringing call. |
| P18.23 | `docs/chat-motion.md`, `ChatMotionTest` | `ChatMotionTest` | 2 passed. 22 local timings and 7 kit references matched the tuning sheet. |
| P18.24 | `IdleNudge`, `MountedIdle`, `IdleNudgeTest`, `MountedNudgeTest` | `IdleNudgeTest`, `MountedNudgeTest` | 5 passed. The 800 ms effect crossed the options and lit the full proof control. 2 active deadlines at 20 and 60 seconds. Paused and disabled states emitted 0 nudges. |
| P18.25 | `docs/book1/phase-18-report.md` | Phase gate | Passed on `a694fbc3` in 23 min 53 s. |

## Earlier component measurements

The earlier 69-case run covered 41 chat and model suites with generated
messages, a controlled clock and local callbacks. The integrated results
above include the later installed walks and the on-disk journal checks.

| Exercise | Earlier result |
| --- | --- |
| Send cancellation | Both early and late rejection returned the field to its original state. |
| Retry and selection | A confirmed retry disabled prior choices. A stale row could neither consume the send lock nor open info. |
| Read tracking | Pausing after 299 ms cancelled a pending 300 ms exposure. Returning required a fresh dwell. |
| Soft keyboard | None of the four bottom controls had a text input connection. Dismissal applied navigation and keyboard insets once. |
| Localization | 23 keys covered screen-reader phrases, translated word order, disabled choices and the alternate reply action. |

An earlier 500-event guard test included 133 stale presses, 75 resize
invalidations and 56 competing taps. All 12 accepted actions in that
exercise reached its journal exactly once. The integrated send test
uses a different sequence with 145 accepted versions.

Three pace cases, four director deadline cases and two gesture cases
showed that tapping outside a control can shorten an arrival or finish
composition. It cannot send a ready line. The gesture ignored scrolling,
long presses, competing pointers and a replaced publication.

A separate 17-case timeline run covered interrupted fades, same-key
replacement and late disposal. A displaced owner could not settle a
newer transition. The read marker was present at the first typing
publication and at the first mounted typing composition.

## Device checks

Record the ten [phone scores](../../tools/device/feel-check-chat.md)
from 1 for very poor to 5 for excellent. All ten remain pending-device.
The [motion sheet](../chat-motion.md) lists the timings to review.

## Independent review record
- P18.19 · 6 events, 8 channels, 2 overrides, 1 mutation caught. Checker 1. No audio files changed.
- P18.01 · 11 passed, 10 images, 5 states · 1 checked, 2 watched
- P18.06 · 9 passed, 3 observers, 1 frame · 3 checked UI, U pair checked director
- P18.07 · 6 passed, 1 off-screen update, 1 composition · 1 checked, 2 watched
- P18.08 · 9 passed, 5 routes, 24 rows · 1 checked, 2 watched
- P18.09 · 8 passed, 60 dp triggers, 40 dp cancels · 1 checked, 2 watched
- P18.10 · 2 passed, 1 save, 1 answer · 1 checked, 2 watched
- P18.12 · 2 passed, 1 image, 2 clocks · 1 checked, 2 watched
- P18.13 · 3 passed, 3 missed, 1 ended · 1 checked, 3 watched ringing
- P18.15 · 2 passed, 2 images, 2 themes · 1 checked, 2 watched
- P18.16 · 4 passed, 4 senders, 3 avatars · 1 checked, 2 watched
- P18.17 · 1 passed, 3 glyphs, 2 forwards · 1 checked, 2 watched
- P18.02 · 23 passed, 16 ms, 4 positions · 1 checked, 2 watched
- P18.04 · 20 passed, 2 contexts, 0 lost actions · 1 checked, 2 watched
- P18.05 · 3 passed, 4 images, 91 samples · 1 checked, 2 watched
- P18.11 · 15 passed, 9 pack checks, 3 images · 1 checked, 2 watched
- P18.03 · 6 passed, 500 ms, 1 send · 1 checked, 2 watched
- P18.14 · 3 passed, 6 controls, 3 height changes · 1 checked, 2 watched
- P18.18 · 23 passed, 500 taps, 145 saved · 1 checked, 2 watched
- P18.20 · 7 passed, 48 dp, 1 announcement · 1 checked, 2 watched
- P18.23 · 2 passed, 22 timings, 7 kit references · 1 checked, 2 watched
- P18.21 · 7 passed, 10 checkpoints, 40 inputs · 1 checked, 2 watched
- P18.22 · 5 passed, 52 images, 24 conversations · 1 checked, 2 watched
- P18.24 · 5 passed, 800 ms, 2 hints · 1 checked, 2 watched
- P18.25 · 23 min 53 s, 40 saved inputs and 10 checkpoints · 1 checked, 2 watched

## Source integration inventory

On `baa9309c`, 0 of 762 production files were unreferenced by other production files. None belonged to Phase 18.
The compiler counted total, skippable and unstable composables in that order. The results were app 23/23/0, chat 173/133/0, files 2/2/0, phone 65/56/0.

## Integrated phase check

[GitHub run 51712028164](https://github.com/abhishekpushp07-debug/eyes/actions/runs/51712028164) passed on `a694fbc3` in 23 min 53 s. The ledger check, compiler checks,
reference comparisons and title simulations passed. Worker 1 checked and worker 2 watched.
The player’s ten ratings remain pending.
