# Phase 15 · Lock screen and notifications

## Opening

`E1OpeningUiTest` loads the compiled Episode 1 with `Loader`. It drives the mounted phone through
semantic actions. The independent engine run supplies the expected arrivals and world hash.
The test keeps names, message text, journal contents and the hash out of its report.

| Checkpoint | What the test checks |
| --- | --- |
| First arrival | 06:00 on the locked phone, one row after the first gap and no further row for a minute without input |
| Arrivals 2 through 6 | One visible banner at each change of conversation, in script order |
| All six taps | Visible label, preview, row count, unread totals, minute, previous focus and destination |
| Accepted inputs | Two sends and two first choices, with the same journal and world hash as replay |
| Save and reopen | The in-memory file store preserves the revealed prefix, read marks and world hash across a fresh session |

The opening run passed all six checkpoints, with six notice taps, two visits to Home and
32 read marks. The bot waits for storage to acknowledge each accepted input before selecting another
control. The expected media preview comes from the title lexicon.

With B’s question routing, the fifth notice changes conversations before the next
message. The player has seen 32 items. The notice shows the destination alone and
has no source sequence or preview. The first accepted reply becomes item 33 in
that conversation. The earlier expectation failed at this boundary. The revised
check derives the destination from the engine interaction and checks it against
the mounted notice and the previous focus. All three opening and replay tests passed.

A separate untimed opening showed an Unlock action without a clock or date. Tapping it opened
Home. The timed opening still displays the authored minute.

## Title settings and retained records

- **P15.10** The mounted phone showed a reminder at 21:00. One run dismissed the banner.
  A second run showed the same reminder on the lock, opened the shade and dismissed the row
  there. Both runs left the lock state unchanged and kept the quoted label and story time in
  the conversation. A separate chat check rendered the timestamped pill through `EventRow`.
- **P15.14** To preserve a message preview on the lock, set `lockKeeps = true` in the
  `[[stage]]` block whose `at` anchor selects that message. The check supplied a synthetic
  deletion marker for a revealed message. The lock kept the prior preview only with the flag.
  The banner and shade showed the title’s deleted-message phrase in both cases. The deleted
  chat row carries no original text. No practice message was deleted.
- **P15.16** A temporary copy of the mini title declared two widgets. After the title pack
  round trip, the mounted lock counted down from two minutes at 23:59 to one at 00:00.
  A choice hid the countdown and revealed the previously hidden line. An undeclared widget
  index stayed hidden. Without a story minute, a line can appear but a countdown cannot.

## Isolation and timing

- `NotifyIsolationTest` mounts 200 placeholder rows, the phone status bar, banners and shade.
  Across 100 arrivals, 20 badge changes, one shade drag and a four-line burst, the row counters and
  list measurement count stayed unchanged. The status clock drew five times for five minute changes,
  and the badge drew twenty times.
- `ConsistencyNoticeWindowTest` checks the two mounted lists and badge totals across 50 director deliveries
  and 12 read changes. All checks agreed.
- The ordinary banner stays for four seconds with a 1.2-second minimum before replacement.
  A batch shows up to three lines, staggered by 350 ms. The ending ignores input during the
  2,500 ms hold measured from the first visible frame. Time spent paused does not consume the hold.
- The Compose performance review covered `lock` and `notify`. After the duplicate reminder
  and call renderers were removed, 16 files still contained composables.
  Lock rows provide a content type alongside their occurrence key. The lock, opening,
  recap and burst publish immutable row lists. A test mutates the caller’s list after a press
  and checks that the visible target still opens the original conversation.

The mounted alert accepted a tap as it slid away. A saved action stopped working after the
banner disappeared and stayed inactive when its replacement arrived. A downward drag left
the banner in place. Upward and sideways drags dismissed it without changing the shade or
badges. At 360 × 640 a tap at x=20 reached the card. Widening the window to 840 × 640 moved
the phone column. The same tap then missed and a tap at x=580 reached the card.

## References

All 68 references matched the phone rendering tests. A second reviewer checked the images.
Both themes cover 32 lock layouts, 22 full-screen arrivals and endings, six sets of card variants and
eight motion strips. The strips cover sleep, wake, banner entry and exit, and the ending. The small phone
at 1.3× font scale fits the five-row stack. The review caught a banner crossing the status bar and low
contrast on light wallpaper. The new clip and shared dim layer address both issues.

Robolectric used Android API 37 at mdpi. The two phone sizes were 360 × 640 dp and
412 × 915 dp. Both were reviewed in light and dark themes. The smaller phone also ran at
1.3× font scale. A second review sampled 100 frames across sleep, wake, banner entry,
banner exit and the ending. It caught a jump between 4,049 and 4,050 ms. The held
notification now reserves the measured height of the wrapped Continue label. The button
stays hidden from screen readers and touch until the hold ends. Four affected references
were reviewed again.

The reminder and call checks now render the same cards and pill glyphs used on the phone.
Eight references changed across both themes. The second review checked the clock glyph,
red missed-call phone, quoted reminder, missed counts and call duration.

The reference scenes use neutral sample messages. The opening test compares the actual script in memory.
The [arrival cue table](../notification-cues.md) covers nine kinds in three situations.
The verified phone profile can replace either channel of a single arrival before ringer policy applies. Vibrate mode suppresses sound and silent mode suppresses both channels.
The [haptic sheet](../haptics.md) lists the seven shared patterns and three arrival patterns.
The app starts one inert notification observer per opened reader. The observer stops when the
reader closes. A rejected second open leaves the observer count at one. Four platform checks
cover scheduling, cancellation and the absence of a notification permission.

On a 360 × 640 dp launcher at 1.3× text scale, a two-line banner left a sliver of label text visible.
The vertical padding on interactive alerts now grows with text size. Labels occupy pixels 108 through
123. The one-line banner ends just before pixel 106 and the two-line banner just before pixel 133.
Two reviewers inspected both placements. The ending, lock and shade retain their usual padding.

A waiting scene once showed just two pixels of text below a banner. The phone now measures
the alert above the scene. At 412 × 915 the banner ended at y=85 and the first bright text
appeared at y=114. At 360 × 640 with reduced motion and 1.3× text those positions were y=105
and y=135. Both captures showed the complete heading and first line. Both taps opened the
requested conversation before the required prompt appeared. Two reviewers checked the four
frames. This walk uses the P14.10 test and adds no cases to the count below.

## P15.22 · Permission check

The opt-in debug build with `-Pstudio.hapticAudition=true` merged its manifest under the separate
`.audition` package. `ManifestTest` found only the launcher and exactly one requested permission,
`android.permission.VIBRATE`. The ordinary hub declared no requested
permissions. All 38 app checks passed in that build, including the separate manifest check. The ten
patterns still require a device for their ratings.

## Device review

- Open the unstarted title in the private debug build and stop at **Play**. On the connected computer
  with Android Platform Tools installed, run `tools/device/record-opening.sh`. Tap **Play** at the prompt.
  Judge the first 30 seconds, especially the fade, first pause and readability of the first row.
  Keep the video private. The default folder is `$HOME/.studio-private`. The script passed a syntax
  check and six simulated cases covering success, disconnection, an invalid remote path, interrupted
  recording, partial transfer and empty output.
- Use the [debug audition](../../tools/device/haptics-demo.md) to rate all ten patterns by feel.
- Check the balance of arrival sounds in person, including the reminder, group and focused tones.
  The separate [debug audition](../../tools/device/haptics-demo.md) plays the ten exact patterns. During normal play the host uses Android’s system
  tick for enabled arrival feedback. Check normal, vibrate and silent modes once the sound and pattern
  players are connected.
- Judge the pace of the ending from the final conversation through sleep, wake, hold and Continue.

The owner’s device verdicts remain pending. Phase gate and pocket status are recorded in the
[ledger](../ledger.csv).

## Independent checks

A reviewer changed one relevant line per pocket in an isolated copy. All 25 checks caught
the intended fault and passed again after restoration. Replacing dismiss with open in the
mounted banner sent both swipes to the conversation. Requiring more than 300 ms to mark
a row read broke two of four checks. Restoring the inclusive boundary passed all four.
Replacing the preview with the sender changed 45,165 pixels. Restoring it returned all 22
frames in that group to exact matches. Removing cleanup from the recording script failed
four of six simulated cases. All six passed after restoration.

## Pocket checks

The table combines the joined and focused runs. It groups 123 phone checks by their main
assertion and counts each shared test once.
One chat check, one app graph check, four platform checks and four engine checks run separately. The file names omit
`.kt` and the common package prefix. Phone code lives under `studio.ui.phone.lock` and
`studio.ui.phone.notify`, phone tests under `studio.ui.phone`. For example, the test name
`Badges` denotes `BadgesTest.kt`. The 68 PNG files in `ui/phone/src/test/snapshots/notice-*`
are counted separately from the methods that verify them.

| Pocket | Implementation and fixtures | Tests | Result |
| --- | --- | --- | --- |
| P15.01 | NotificationCenter, DirectorNotices, PlaybackNotices | NotificationCenter, DirectorNotices, RevealedNotice | 15 passed. Six notices group into three contexts. A free-mode choice preserves the previous message card. |
| P15.02 | LockScreen, LockSurface, DirectorLock, NoticeCard, NoticeTheme, NoticeViews | LockScreen, LockShots, DirectorLock | 8 passed. 32 layouts cover two times, themes and phone sizes. |
| P15.03 | ColdOpen, ColdOpenSurface, OpeningNotices | ColdOpen | 3 passed. The mounted opening in P15.18 waits one minute without advancing. |
| P15.04 | BannerHost, BannerOverlay, NoticeCard, NoticeWindow, SessionNoticeSurfaces, shell/StoryPhone | BannerHost, BannerShots, NoticeWindow, SessionNoticeSurfaces | 12 passed. Swiping removes only the banner. Large-font banners leave launcher labels fully visible or fully covered. |
| P15.05 | Leading, DirectorLeading, LeadingPill | Leading | 2 passed. One prompt persists until focus changes. |
| P15.06 | Badges, ReadExposure | Badges, BadgeRestore, ReadExposure | 8 passed. Three of five rows read leave two unread. |
| P15.07 | EpisodeEnding, EndingSurface, SessionEnding, shell/StoryPhone | EpisodeEnding, EpisodeEndingShots, SessionEnding | 8 passed. Hold of 2,500 ms, then Continue. |
| P15.08 | SleepWake, ScreenMotion | SleepWake, SleepWakeShots | 3 passed. Sleep takes 350 ms and full wake takes 800 ms. |
| P15.09 | NotifyCues, ArrivalCues, NoticeCuePlayer, NotificationHaptics, notification-cues.md | NotifyCues, ArrivalCues | 7 passed. Nine event kinds across three situations, with per-channel title overrides. |
| P15.10 | ReminderRow, NoticeTheme, DirectorNotices, chat/EventRow | ReminderRow, ReminderShots, chat/ReminderPill | 3 phone and 1 chat check passed. Mounted dismissal is counted in P15.15. |
| P15.11 | CallRows, NoticeTheme, DirectorNotices | CallRows, CallRowsShots | 4 passed. Conversation labels match the four lock presentations, including grouped calls and duration. |
| P15.12 | AppNotices, AppNoticeSurface, NoticeTheme, shell/StoryPhone, engine/Attention | AppNotices, AppNoticesShots | 3 passed. The title requested its icon at 36 dp. Missing artwork used a letter. Taps only dismissed. |
| P15.13 | BannerBurst, BurstSurface, PlaybackNotices, engine/Interleave | BannerBurst, engine/Interleave | 3 phone and 4 engine checks passed. Four arrivals, three visible at once. |
| P15.14 | Previews, DirectorNotices, NotificationCenter, PlaybackNotices, SeenNotices | Previews, AnonymousNotice, HiddenContactNotice | 10 passed. Group, media, masked destinations for waiting input, two-line previews and lock-only retention. Wrong sender, wrong sequence and unrevealed rows are excluded. |
| P15.15 | SessionNotices, SessionShade | NoticeConsistency, ConsistencyNoticeWindow, SessionNotices, SessionShade | 9 passed. Both reminder dismissals kept the record. All 50 deliveries and 12 read changes agreed. |
| P15.16 | LockWidgets, WidgetSlot, LockSurface, SessionNotices, SessionNoticeSurfaces | LockWidgets, MountedWidgets | 4 passed. The mini title exercised midnight, visibility and an undeclared index. |
| P15.17 | platform/SystemNotifier, platform/PlatformNotifications, app/AppGraph | platform/SystemNotifier, platform/NotificationBinding, app/AppGraph | Four platform checks and one graph check passed. No notification permission. |
| P15.18 | OpeningNotices, OpeningPlan, OpeningRoutes, OpeningSlot, OpeningComparison, sim/Bot, RunTrace, SessionTypes, ui/phone/build.gradle.kts | E1OpeningUi, OpeningTrace | 3 passed. Six checkpoints, two choices, two sends and a matching replay. |
| P15.19 | NotifyA11y | NotifyA11y, NotifySemantics | 4 passed. Labels, actions and announcement suppression. |
| P15.20 | LockSurface, SessionNoticeSurfaces | NotifyIsolation | 1 passed. No additional row compositions or list measurements. |
| P15.21 | ArrivalScenes, notice-*.png | ArrivalGoldens, NoticeMotionGoldens, NotifyShots | 5 passed. All 68 references matched. |
| P15.22 | app/build.gradle.kts, debug/AndroidManifest.xml, audition/AndroidManifest.xml, DebugMenu, HapticAudition, haptics.md, haptics-demo.md | ManifestTest and debug audition | Ten patterns documented. Physical ratings pending. |
| P15.23 | NoticeRouting, shell/SessionNavigation | NotifyEdge | 6 passed. Missing routes show a redacted warning and return Home. |
| P15.24 | Recap, RecapSurface, SeenNotices | Recap | 2 passed. Seven hours away, three earlier rows and a safe return. |
| P15.25 | record-opening.sh, test_record_opening.py, phase-15-report.md | Script syntax and simulated device flows | Syntax and six simulations passed. The phase gate is tracked in the ledger. Device verdicts pending. |

## Independent review record
- P15.01 · 15 passed, 6 notices, 3 chats · 3 checked, 4 watched
- P15.02 · 8 passed, 32 layouts, 2 times · 3 checked, 4 watched
- P15.04 · 12 passed, 360 and 840 dp · 3 checked, 4 watched
- P15.06 · 8 passed, 3 read, 2 unread · 3 checked, 4 watched
- P15.09 · 7 passed, 9 events, 3 situations · 3 checked, 4 watched
- P15.14 · 10 passed, 2 lines, 0 exposed answers · 3 checked, 4 watched
- P15.03 · 3 passed, 60 s held, 0 extra arrivals · 3 checked, 4 watched
- P15.05 · 2 passed, 1 prompt, 0 duplicates · 3 checked, 4 watched
- P15.07 · 8 passed, 2,500 ms, 1 Continue · 3 checked, 4 watched
- P15.08 · 3 passed, 350 ms sleep, 800 ms wake · 3 checked, 4 watched
- P15.10 · 3 phone and 1 chat check, 2 dismissal paths · 3 checked, 4 watched
- P15.11 · 4 passed, 4 lock presentations · 3 checked, 4 watched
- P15.12 · 3 passed, 36 dp, 1 fallback · 3 checked, 4 watched
- P15.13 · 3 phone and 4 engine checks, 4 arrivals, 3 visible · 3 checked, 4 watched
- P15.15 · 9 passed, 50 deliveries, 12 read changes · 3 checked, 4 watched
- P15.16 · 4 passed, 1 midnight, 1 invalid index · 3 checked, 4 watched
- P15.19 · 4 passed, 0 duplicate announcements · 3 checked, 4 watched
- P15.20 · 1 passed, 0 extra compositions, 0 remeasures · 3 checked, 4 watched
- P15.22 · 10 documented patterns, 0 ratings, phone pending · 3 checked, 4 watched
- P15.23 · 6 passed, 1 Home fallback, 0 raw routes · 3 checked, 4 watched
- P15.24 · 2 passed, 7 hours, 3 prior rows · 3 checked, 4 watched
- P15.18 · 3 passed, 6 checkpoints, 4 inputs · 3 checked, 4 watched
- P15.21 · 5 passed, 68 images, 0 differences · 3 checked, 4 watched
- P15.25 · 18 min 58 s, 6 arrivals, 32 read marks and 68 images · 3 checked, 4 watched

## Source integration inventory

On `8f462ee8`, 12 of 761 production files were unreferenced by other production files. None belonged to Phase 15.
The compiler counted total, skippable and unstable composables in that order. The results were app 23/23/0, chat 176/137/0, files 1/1/0, phone 65/56/0.

## Integrated phase check

[GitHub run 51695694703](https://github.com/abhishekpushp07-debug/eyes/actions/runs/51695694703) passed on `314d51fe` in 18 min 58 s. The ledger check, compiler checks,
reference comparisons and title simulations passed. Worker 3 checked and worker 4 watched.
Phone feedback on the recorded opening and haptics remains pending.
