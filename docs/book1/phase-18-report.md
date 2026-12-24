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

A second worker inspected all 52 reference images from the joined chat and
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

The flight review found stretched type in the frames at 0, 70 and
140 ms. At 220 ms the travelling message covered the preceding row.
The revised flight uses the measured bubble width and reserves its
landing space. The call and delayed-message icons now leave space
before the label.

The watcher also inspected 85 additional motion frames across sending
and attachments, including 11 flight and 11 draft samples. The revised
flight keeps its type legible throughout the 220 ms movement. The final
frame leaves the previous row clear.

### Installed episode checks

The first proof follows the opening exchange at script line 97. The
fortieth saved input falls later. The two mounted tests check these
boundaries separately against an independent engine replay.

| Stop | Saved inputs | Semantic actions | Virtual time | Checkpoints | World hash |
| --- | ---: | ---: | ---: | ---: | --- |
| First proof | 12 | 27 | 142,900 ms | 10 of 10 | Matched |
| Longer practice walk | 40 | 98 | 538,400 ms | 10 of 10 | Matched |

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

The seven episode tests and two installed plugin tests passed together
on the archived debug classpath with the corrected sources. The shell,
notices and chat use the installed components. Test stand-ins cover
the four other app destinations, decision sheets, later tools, pin
offers and the page word bank. Their production interfaces belong to
later phases.

### Cue checks

The six default events map to three sound requests and five haptic
requests. The checks include a custom override and a silent override.
The notice layer owns the focused incoming cue, so the conversation
does not issue a second one. No sound assets changed.

The ten ratings in `tools/device/feel-check-chat.md` remain pending-device.
An emulator cannot rate the timing of a touch, the comfort of one-handed
replies or the emotional effect of a disappearing draft.

### Files and results by pocket

Kotlin names omit the file extension. The changed files cover this
integration and include shared code when two pockets depend on it.
Across the focused runs, 128 distinct test methods passed in 53 suites.
A method can cover several scenarios or images. Suites shared by two
pockets count once in the total. The last column gives the passing
method count and an observation from that pocket. The phase gate
and final reference comparisons are recorded separately.

| Pocket | Changed files | Checks | Results |
| --- | --- | --- | --- |
| P18.01 | `Composer`, `ComposerState`, `ComposerFixtures`, `ComposerA11yTest` | `ComposerTest`, `ComposerShotsTest`, `ComposerA11yTest`, `DirectorComposerTest`, `LocalizedComposerTest` | 11 passed. 10 images cover 5 states in 2 themes. A burst of 30 messages caused 0 extra compositions. |
| P18.02 | `LiveSending`, `LiveFlight`, `SendFlightLayer`, `SessionControls`, `SendFlowShotsTest`, `InstalledChatTest`, `HeldControlTest` | `SendFlowTest`, `SendFlowShotsTest`, `InstalledChatTest`, `SessionControlsTest`, `HeldControlTest` | 23 passed. The first 16 ms frame showed the press. The 4 sampled flight positions span 0 to 220 ms. |
| P18.03 | `AutoSend` | `AutoSendTest`, `ConversationTapTest` | 5 passed. The 500 ms timer sent once. An early tap sent once and the cancelled timer sent 0 more. |
| P18.04 | `OptionTray`, `ReplyChips`, `LocalizedReplyChips`, `OptionTrayTest`, `OptionTrayShotsTest`, `LocalizedReplyChipsTest` | `OptionTrayTest`, `OptionTrayShotsTest`, `OptionRetryTest`, `OptionTrayLineTest`, `LocalizedReplyChipsTest`, `OpenInteractionTest` | 17 passed. 3 tray images cover 2 to 4 options. The 45-word test reached the fourth option at 1.3× type. |
| P18.05 | `LiveScenes` | `DraftGhostShotsTest`, `DraftKeyboardTest` | 3 passed. 4 draft images cover entry through deletion. All 91 samples in the tap test kept send disabled. |
| P18.06 | `TypingPresence`, `ChatPlayback`, `PlaybackFixture` | `TypingPresenceTest`, `TypingSwapTest`, `ChatPlaybackTest`, `DirectorTypingTest` | 8 passed. 3 observers agreed within one frame for 1 sender, 2 senders and no sender. |
| P18.07 | `Receipts` | `ReceiptsUiTest`, `SessionReceiptTest`, `DirectorReceiptsTest` | 5 passed. The preview switched to read as typing appeared. A second off-screen update left the row at 1 composition. |
| P18.08 | `ArrivalRouting`, `VisitViewport` | `ArrivalRoutingTest`, `VisitPauseTest`, `VisitViewportTest` | 5 passed. 5 arrivals covered inline display, a reader above the end, another thread, no thread and a covered conversation. |
| P18.09 | `SwipeLayer`, `ReplyBubble`, `QuoteGestures`, `QuotePreview`, `SwipeLayerTest` | `SwipeReplyTest`, `SwipeLayerTest`, `ReplyBubbleTest`, `LocalizedReplyBubbleTest` | 7 passed. A 60 dp drag fired once. A 40 dp drag and a diagonal drag fired 0 times. The moving bubble composed once. |
| P18.10 | `MessageMenu`, `MessageActions` | `MessageMenuTest` | 1 passed. 1 save, 1 confirmation cue and 1 valid answer. Stale selections produced 0 extra submissions. |
| P18.11 | `MessageInfo`, `MessageInfoShotsTest` | `MessageInfoShotsTest` | 1 passed. 3 images cover plain, delayed and photo details. Refreshing metadata left 1 open action. |
| P18.12 | `DelayedClock`, `DelayedMessageShotsTest` | `DelayedMessageShotsTest` | 1 passed. 1 image shows the delay pill and clock marker together. |
| P18.13 | `CallPills`, `CallPillsShotsTest` | `CallPillsShotsTest` | 1 passed. 1 image compares 4 call states. The ended call retains its original row key. |
| P18.14 | `BottomArea`, `LiveConversation`, `ChatServices` | `BottomAreaTest`, `BottomInsetsTest` | 3 passed. 6 exclusive controls. The list retained the same position through 3 height checks. |
| P18.15 | `LiveScenes` | `UnknownNumberShotsTest` | 1 passed. 2 full conversation images cover the unknown number in both themes. |
| P18.16 | `GroupBehaviourShotsTest` | `GroupBehaviourShotsTest`, `GroupLexiconTest` | 2 passed. 1 group image covers 4 senders, a mention and a removed member. |
| P18.17 | `ActionLinesShotsTest` | `ActionLinesShotsTest` | 1 passed. 1 image includes 3 distinct action glyphs and a forwarding count. |
| P18.18 | `InputGuard`, `InputGuardTest`, `InstalledChatTest`, `HeldControlTest` | `InputGuardTest`, `InstalledChatTest`, `HeldControlTest`, `GuardedMessageTest`, `RewindGuardTest` | 23 passed. 500 presses yielded 145 accepted versions and exactly 145 saved sends. |
| P18.19 | `ChatCues`, `InstalledCues`, `QuoteGestures`, `MessageActions`, `MessengerTimeline` | `ChatCuesTest` | 1 passed. 6 events issued 3 sound and 5 touch requests. A custom override sent once and a silent one sent 0. |
| P18.20 | `ComposerA11yTest` | `ComposerA11yTest`, `IncomingAnnouncementsTest` | 5 passed. 3 controls measured at least 48 dp on each side. 3 arrivals yielded 1 announcement. |
| P18.21 | `ExchangePlan`, `ExchangeWalk`, `ExchangeSlot`, `ExchangePlaceholders`, `EpisodeUiTrace`, `PracticePrefix`, `PracticeControls`, `PracticePanel`, `E1ChatFlowTest` | `E1ChatFlowTest` | 7 passed. 10 checkpoints per walk. Independent world hashes matched after 12 and 40 saved inputs. |
| P18.22 | `LiveScenes`, `ChatLiveShotsTest` | `ChatLiveShotsTest` | 5 passed. 52 images in all. This suite covers 24 conversation views and 21 details. Other suites cover the remaining 7. |
| P18.23 | `docs/chat-motion.md`, `ChatMotionTest` | `ChatMotionTest` | 2 passed. 22 local timings and 7 kit references matched the tuning sheet. |
| P18.24 | `IdleNudge`, `MountedIdle`, `IdleNudgeTest` | `IdleNudgeTest` | 4 passed. 2 active deadlines at 20 and 60 seconds. Paused and disabled states emitted 0 nudges. |
| P18.25 | `docs/book1/phase-18-report.md` | Phase gate | Awaiting gate |

## Earlier checks

The entries below preserve the evidence and open issues at each earlier
revision. The integrated review above gives the latest measurements.

### Earlier isolated results

The isolated chat build compiled release Kotlin and passed 69 tests across 41 named suites in the chat and model modules. It used generated sample messages with an Android host, a controlled frame clock and a local callback recorder. Production replay, approved images and device scores remain open.

### Episode proof

| Required evidence | Result |
| --- | --- |
| Opening inputs | 0 of 40 production inputs exercised |
| Conversation checkpoints | 0 of 10 verified. Each must include the thread, last three message kinds and senders, bottom control, clock and badges |
| Final world hash | The private engine walk matched on all 35 prefixes. Equality at the required UI endpoint is unverified |
| Semantic actions and virtual time | No production measurement. The isolated driver activated two enabled controls and rejected a disabled one |

The integration run needs the director, real notices and chat selectors, an independent engine replay and private choices. The comparator checks the input count, terminal line, checkpoint data and hash. It cannot supply those observations.

### Local measurements

| Exercise | Observation |
| --- | --- |
| Send press | An enabled semantics tap changed the button pixels and advanced the flight by the first 16 ms test frame, before any session reply |
| Flight | Four native layer samples at 0, 70, 140 and 220 ms. Early and late rejections returned to the original field |
| Repeated actions | 10 taps in 100 ms produced 1 send. Two concurrent option presses produced 1 choice |
| Seeded storm | 500 events, 145 accepted, 145 distinct callback versions. A production journal count is still required |
| Composer | 1 initial composition and 0 more over 30 unrelated parent updates. The composer updated when its own selector changed |
| Bottom control | 2 compositions total, one composer and one option tray. The viewport shrank by 158 px and the anchor stayed at index 50 with a 13 px offset |
| Images | 24 synthetic live renders, 636,340 bytes in total. 20 tall day and night states plus 4 small states at 1.3× text. 0 approved production goldens compared |
| Retry and message selection | A confirmed retry reopened the tray with prior choices disabled. A stale row could neither consume the send lock nor trigger the info action. |
| Read tracking | Pausing after 299 ms cancelled a pending 300 ms exposure. Returning required a fresh dwell. |
| Soft keyboard | The four bottom-control states had no text input connection. Navigation and keyboard insets were applied once during dismissal. |
| Localization | 23 keys, including complete screen-reader phrases. Compose checks exercised translated word order, disabled choices and the alternate reply action. |
| Idle hints | At most two indications per input at 20 and 60 active seconds. Paused and disabled samples emitted none |

Record all ten [phone scores](../../tools/device/feel-check-chat.md) on the device. Use 1 for very poor and 5 for excellent. All ten are pending-device. The [motion sheet](../chat-motion.md) names the timings to review.

### Clean-clone check

The corrected reference and all 69 scoped tests pass. The full gate ran 750
tasks (371 executed, 379 cached) in 87 seconds. It remains blocked. Three of
187 compiler tests failed because the restored inputs do not include the full
Episode 1 binding. The ledger check points to the same P06.09 failure. The
binding reference test checks every nested key, including the mixed-case
table names. No check was excluded.

### P07 replay

The available first-right route ended after 35 accepted inputs. All 35
prefixes agreed with the independent replayer on the world, hash and blocking
state. The target line fell inside a step. No extra inputs were manufactured.
The private evidence contains ten sampled engine observations. The production
UI still has to supply its own observations and the requested route.

### P08 integration

The P08.21 view supplies options and tried flags. The chosen words are
resolved separately, only on an enabled pick. Silent or rejected choices
never create a speech flight. Proof locations respect both thread and reveal
boundaries. Held control and rewind checks cover retired taps, disabled
accessibility actions and speech that became hidden while queued.

With the supplied private inputs, seven Episode 1 engine assertions failed
on both the combined checkout and an unmodified P08.25 checkout. All seven
failure names, exception types and messages matched. This affects two action
checks, two tool checks, two player pin checks and an interaction view check.
The approved private binding is missing. No test or visibility check was
removed. The earlier phase gate numbers above refer to the phase checkpoint.

A separate component walk matched all 35 P08.25 prefix hashes. Eighteen
semantic actions produced eighteen expected player deliveries, with thirteen
sends and five replies. The remaining seventeen inputs used the engine
policy. They covered cards, tools, proofs, a fill and forwarded messages.
The full phone route and the 40-input criterion are still open.

### P09 integration

Mounted controls and an independent replay agreed on 36 public states across 35 inputs, with 22 semantic actions and 13 direct engine actions. The 40-input proof remains open. Input confirmation rechecks the active publication, focused context and untried option. Finishing composition cannot send the same line on a stale tap.

### P11 integration

The P11 opening reached the first exchange in 147,400 virtual ms. Ten notice taps, two home taps, seven sends, one reply and four decision choices matched 12 accepted commands. The independent longer trial compared 41 accepted commands and 42 states in 599,500 virtual ms. It used 33 control-driven inputs, eight direct policy inputs and one direct route. The first 40 commands therefore do not meet the UI-only requirement. A separate send-first traversal reached the first page on 84,480 paths at depths 23 to 31. This result covers the tested priority policy. It makes no claim about arbitrary input orders.

A live guard test replayed 500 events with 133 stale presses, 75 resize invalidations and 56 competing taps. All 12 accepted actions reached the journal exactly once. An independent engine agreed at each prefix. The version adapter in this private trial still needs a home in the installed player.

Three pace cases, four real director deadline cases and two mounted gesture cases passed. Tapping the conversation outside a control can shorten an arrival or finish composition. It cannot send an already ready line. The gesture ignores scrolling, long presses, competing pointers and a replaced publication.

### Additional verification after P12.25

Seventeen scoped checks across the timeline and open conversation passed. Cancelling a visible fade settled the glyph without a new director publication. A displaced owner could not settle a newer transition. A guarded direct session projected read at the first typing publication and at the first mounted typing composition. Same-key replacement retired its old layer before a late disposal. Late registration, rewind, skin suppression and the original input style were checked.

The installed preview and timestamp sources, the required UI-only walk, device checks and the complete binding for the phase gate remain outstanding.
