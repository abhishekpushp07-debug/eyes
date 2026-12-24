# Phase 15: Lock screen and notifications: where suspense lives

**Goal.** In this kind of game the most frightening object is a notification. Build the lock screen, the banners, the badges and the end-of-episode moment so that every arrival is felt: the right sound, the right vibration, the right half-second of stillness. The story's order across chats is enforced by the director; this phase makes following it feel like dread rather than like a to-do list.

**After this phase.** An episode begins with a dark, locked phone. Notifications land one by one with the title's sounds. Tapping one unlocks into that chat. While the player reads one chat, others announce themselves as banners. The episode ends when the phone locks itself on one last line.

**Exit gate**

- Scripted UI test: Episode 1 opens on the lock screen and its first six notices arrive in script order with correct senders, previews and counts
- A banner never appears for the chat that is on screen, and a banner's arrival does not recompose the open conversation (counter)
- The episode-ending lock screen holds for its minimum time and cannot be skipped
- All lock, banner and ending goldens match in both themes
- Every notification kind has an assigned sound and haptic, listed in one table

**Reads.** Part 4.6 (notices, attention), docs/design.md, docs/director.md, Law 5

## P15.01 [U] :ui:phone: Notification centre state

Depends on: P14.25, P09.09

Files:
- `ui/phone/src/main/kotlin/studio/ui/phone/notify/NotificationCenter.kt`
- `ui/phone/src/test/kotlin/studio/ui/phone/NotificationCenterTest.kt`

`NotificationCenter` turns the director's notices into what the three notification surfaces draw: `lockStack` (rows grouped by context, newest group on top, with a count per group), `banner` (the single notice to show floating right now, or none), and `badges` (unread per app and per thread, from view state). It is a pure function of the notices selector, the focused context and the lock state, exposed as three `distinctUntilChanged` flows. Rules: a notice for the focused context never becomes a banner; while locked there are no banners, only the stack; a new notice replaces the current banner after the current one has shown for at least 1.2 seconds.

Done when:
- [JVM] NotificationCenterTest: six notices from three contexts group into three rows with counts; focusing a context removes its group and its banner; the banner queue respects the 1.2 second minimum in virtual time

## P15.02 [U] :ui:phone: Lock screen

Depends on: P15.01, P14.13, P14.05

Files:
- `ui/phone/src/main/kotlin/studio/ui/phone/lock/LockScreen.kt`
- `ui/phone/src/test/kotlin/studio/ui/phone/LockShotsTest.kt`

The lock screen shows the story time large, the story date under it, the title's lock wallpaper dimmed, and the notice stack from the bottom up. Each row shows avatar or app icon, sender or app name, preview, and a count when grouped. Tapping a row unlocks straight into that context; swiping up on empty space unlocks to home. There is no pattern or PIN: the fiction is that this is the player's own phone. The clock text is the only element that changes on its own, once per story minute. The stack animates row insertion with `bannerIn`, and rows never reorder while the player's finger is down.

Done when:
- [SHOT] `LockShots`: no notices, one, five from three senders, a grouped row with count 4, at 06:00 and at 23:42, both themes, `PhoneSmall` and `PhoneTall`

## P15.03 [U] :ui:phone: The cold open

Depends on: P15.02, P09.13

Files:
- `ui/phone/src/main/kotlin/studio/ui/phone/lock/ColdOpen.kt`
- `ui/phone/src/test/kotlin/studio/ui/phone/ColdOpenTest.kt`

Every episode starts here. From black, the wallpaper fades up over 600 ms to the lock screen showing the story time of the episode's first item; after the director's first gap the first notification arrives with its sound and vibration; further items wait for the player (the director is in `WAITING_FOCUS`), except that a `banners` event may stack several. If the player does nothing for the nudge delay, the first row pulses once. No tutorial text, no title card, no "Episode 1": the episode's name is shown on the title page before play and on the ending card after. The player's first action in the game is to tap a notification from someone called Judge Sahab, which is the point.

Done when:
- [JVM] ColdOpenTest with Tareekh Episode 1 in virtual time: the lock screen shows 06:00 and one row from the judge's thread; nothing else arrives until it is tapped; tapping routes to that thread and reports its focus

## P15.04 [U] :ui:phone: Banners over whatever is open

Depends on: P15.01, P12.14

Files:
- `ui/phone/src/main/kotlin/studio/ui/phone/notify/BannerHost.kt`
- `ui/phone/src/test/kotlin/studio/ui/phone/BannerHostTest.kt`
- `ui/phone/src/test/kotlin/studio/ui/phone/BannerShotsTest.kt`

A banner slides down from under the status bar with `bannerIn`, stays 4 seconds (or until replaced under the 1.2 second rule), and leaves upward. Tap: route to its context. Swipe up or sideways: dismiss the banner, not the notice (the badge and shade keep it). It is drawn in the overlay host above apps and below required dialogs and tool surfaces that are in full mode. It must not steal touches from the conversation below except on its own bounds, and it must not cover the composer of the chat on screen (it is at the top, always). Its arrival is isolated in its own composition scope.

Done when:
- [SHOT] `BannerShots`: message, group message with sender name, app notice, reminder; long preview truncated to two lines
- [JVM] BannerHostTest: a banner's arrival and departure leave the recomposition counter of a conversation underneath unchanged

## P15.05 [S] :ui:phone: Leading the player without nagging

Depends on: P15.04, P09.17

Files:
- `ui/phone/src/main/kotlin/studio/ui/phone/notify/Leading.kt`
- `ui/phone/src/test/kotlin/studio/ui/phone/LeadingTest.kt`

When the story is waiting for the player to go to another chat, show it gently and persistently: after the banner leaves, a small pill "1 new" stays at the top of the current screen with the sender's avatar; the home pill area shows a dot; the director's `Nudge` makes the pill pulse once. Tapping the pill routes there. Nothing blinks continuously, nothing blocks reading the current chat, and nothing says "go here" in words. If the player scrolls back through history the pill remains but does not pulse.

Done when:
- [JVM] LeadingTest: with a waiting notice the pill is present on a thread screen, on home and in another app; it pulses once on `Nudge`; it disappears when the context gains focus

## P15.06 [S] :ui:phone: Badges and reading

Depends on: P15.01, P10.11

Files:
- `ui/phone/src/main/kotlin/studio/ui/phone/notify/Badges.kt`
- `ui/phone/src/test/kotlin/studio/ui/phone/BadgesTest.kt`

Unread counts are derived from revealed items above each thread's read mark. A thread is marked read up to the last item that has been on screen for 300 ms with the thread focused and scrolled to it; opening a chat and leaving at once does not mark later items read if they were never displayed. App badges sum their threads. The mark advances through `Intent.View`, debounced, and is saved. Badges animate only when a count rises.

Done when:
- [JVM] BadgesTest: five revealed items with three displayed marks three read and leaves a badge of 2; reopening and scrolling to the end clears it; a count going from 3 to 2 does not animate

## P15.07 [U] :ui:phone: The end of an episode

Depends on: P15.02, P09.13

Files:
- `ui/phone/src/main/kotlin/studio/ui/phone/lock/EpisodeEnding.kt`
- `ui/phone/src/test/kotlin/studio/ui/phone/EpisodeEndingTest.kt`
- `ui/phone/src/test/kotlin/studio/ui/phone/EpisodeEndingShotsTest.kt`

The last line of every episode is a lock-screen notification, and it must land. Sequence: the current screen stays for the director's end hold; the phone locks itself with the `screenSleep` motion and sound; one second of black; the lock screen lights with only that one notification, which arrives with its sound; it holds for at least 2.5 seconds during which no touch does anything; then a quiet line appears at the bottom, the episode's number and name and "continue" (to the title page, where the next episode waits or shows when it arrives). No score, no summary, no confetti. The last image the player keeps is the line.

Done when:
- [SHOT] `EpisodeEndingShots`: the held notification, and the state with the continue line
- [JVM] EpisodeEndingTest in virtual time: touches during the hold are ignored; `continue` appears after the hold; choosing it returns to the title page with the episode marked done

## P15.08 [S] :ui:phone: Sleep and wake

Depends on: P15.02, P12.06

Files:
- `ui/phone/src/main/kotlin/studio/ui/phone/lock/SleepWake.kt`
- `ui/phone/src/test/kotlin/studio/ui/phone/SleepWakeShotsTest.kt`

Two small motions used by locking and by notifications on a dark screen. Sleep: content dims and scales to 0.98 over 350 ms to black. Wake on notification: black to the lock screen at 40 percent brightness in 200 ms, the notification row slides in, brightness rises to full over 600 ms. Both are alpha and scale on one layer. A mid-episode lock (the story locks the phone) uses the same pair. Under reduce motion both are 120 ms fades.

Done when:
- [SHOT] `SleepWakeShots`: frame strips at 0, 150, 350 ms for sleep and 0, 200, 800 ms for wake

## P15.09 [S] :ui:phone: Which sound, which vibration

Depends on: P15.01, P12.07, P12.08

Files:
- `ui/phone/src/main/kotlin/studio/ui/phone/notify/NotifyCues.kt`
- `ui/phone/src/test/kotlin/studio/ui/phone/NotifyCuesTest.kt`
- `docs/notification-cues.md`

One table decides the feel of every arrival: notice kind crossed with situation (in the focused chat, in another chat while unlocked, on the lock screen) gives a sound token and a haptic token. Messages in the focused chat: a soft tick and no vibration. Elsewhere: the notify sound and `soft`. On the lock screen: the notify sound and a longer `soft`. Group messages use a second tone. Reminders, calls and app notices have their own. Removal of a group member is `thud`. The table is data that a title may override and is documented in a page the owner can read and comment on. Respect the device ringer: in silent mode play no sound, in vibrate mode play haptics only.

Done when:
- [JVM] NotifyCuesTest: every kind and situation pair resolves to tokens; silent mode yields no sound cue; a title override replaces one cell
- [DOC] `notification-cues.md` shows the table

## P15.10 [S] :ui:phone: Reminders

Depends on: P15.04

Files:
- `ui/phone/src/main/kotlin/studio/ui/phone/notify/ReminderRow.kt`
- `ui/phone/src/test/kotlin/studio/ui/phone/ReminderShotsTest.kt`

A `reminder` event (in Tareekh, the 21:00 reminder that recurs every evening) is drawn as an alarm-style notification: clock glyph, the label in quotes, the story time. It appears as a banner or lock row like any notice but is not tied to a chat: tapping it dismisses it. In the shade it stays until dismissed. It also leaves a pill in the conversation that was open, so it is part of the record the player can scroll back to. Its sound is a distinct two-note chime.

Done when:
- [SHOT] `ReminderShots`: banner, lock row and in-thread pill

## P15.11 [S] :ui:phone: Missed calls

Depends on: P15.04

Files:
- `ui/phone/src/main/kotlin/studio/ui/phone/notify/CallRows.kt`
- `ui/phone/src/test/kotlin/studio/ui/phone/CallRowsShotsTest.kt`

`call.missed`, `call.dialing` and `call.ended` events are drawn in Book 1 as rows and pills only: a missed call shows a red phone glyph, the contact and the story time, as a notice and as a pill in that contact's thread; "3 missed voice calls" shows the count; an outgoing call shows "Calling…" then the ended duration. A real incoming and outgoing call screen with ringing is a Book 2 phase; the events, cues and rows built here are what it will sit on.

Done when:
- [SHOT] `CallRowsShots`: one missed call, three missed calls, dialing, ended with duration

## P15.12 [S] :ui:phone: Notices from other apps

Depends on: P15.04

Files:
- `ui/phone/src/main/kotlin/studio/ui/phone/notify/AppNotices.kt`
- `ui/phone/src/test/kotlin/studio/ui/phone/AppNoticesShotsTest.kt`

`app.notice` events come from apps that exist only as names in the title's manifest (kind `external`): the row shows that app's icon from the title's assets or a lettered squircle, its label, and the text. Tapping does nothing but dismiss; a title may give an external app a one-screen read-only view later through a plugin. Text that contains a quoted part is shown with the quote on its own line. These rows let a title evoke a whole phone full of apps at the cost of an icon each.

Done when:
- [SHOT] `AppNoticesShots`: two different external apps, one with a quoted line, one with a count in the text

## P15.13 [S] :ui:phone: A burst of banners

Depends on: P15.04

Files:
- `ui/phone/src/main/kotlin/studio/ui/phone/notify/BannerBurst.kt`
- `ui/phone/src/test/kotlin/studio/ui/phone/BannerBurstTest.kt`

The `banners` event carries several quoted lines that arrive over whatever is open in quick succession. Draw them as a stack: each new banner pushes the previous one down and shrinks it slightly, up to three visible, 350 ms apart, each with its tick; after the last, the stack collapses upward. This is the one case where the 1.2 second minimum does not apply. Parse the lines with the quote-aware splitter; unquoted fragments between quotes are ignored.

Done when:
- [JVM] BannerBurstTest: an event with four quoted lines shows four banners at the expected virtual times and ends with none
- [SHOT] a frame with three stacked banners

## P15.14 [S] :ui:phone: What a preview shows

Depends on: P15.01

Files:
- `ui/phone/src/main/kotlin/studio/ui/phone/notify/Previews.kt`
- `ui/phone/src/test/kotlin/studio/ui/phone/PreviewsTest.kt`

The phone is the protagonist's own, so previews are shown in full, not hidden. Rules: two lines at most; a group row starts with the sender's first name and a colon; media use the lexicon phrases from the notice; a message that was deleted before being read shows the lexicon's deleted-message phrase, except where the story relies on the lock screen having kept the text (a binding flag `lockKeeps` on that message), in which case the lock row keeps the original preview. Emoji render in previews; line breaks become spaces.

Done when:
- [JVM] PreviewsTest: group prefix, media phrase, two-line truncation at a grapheme boundary, and the `lockKeeps` case showing the original text on the lock row while the thread shows the deleted pill

## P15.15 [S] :ui:phone: One source for shade and lock

Depends on: P15.02, P14.15

Files:
- `ui/phone/src/test/kotlin/studio/ui/phone/NoticeConsistencyTest.kt`

The shade, the lock stack, the banner and the badges must never disagree. Drive a scripted session through fifty notice events and focus changes; after each step render the shade and the lock stack from the same state and assert they list the same groups in the same order with the same counts, that the banner (if any) is the newest notice not in focus, and that the sum of thread badges equals the number of unread revealed items.

Done when:
- [JVM] NoticeConsistencyTest: fifty steps, zero disagreements

## P15.16 [S] :ui:phone: Lock-screen widget slot

Depends on: P15.02

Files:
- `ui/phone/src/main/kotlin/studio/ui/phone/lock/LockWidgets.kt`
- `ui/phone/src/test/kotlin/studio/ui/phone/LockWidgetsTest.kt`

Provide a slot above the notice stack for at most two small lock-screen widgets declared by the title, each fed by plain data the engine exposes: a `countdown` (a label and a story instant, shown as time remaining in story time) or a `line` (one line of text from a lexicon key with a value). Widgets appear and disappear on conditions the engine evaluates, like status indicators. Book 1 builds the slot, the two widget types and their data path; Tareekh's use of a countdown to its next date is switched on with content in Book 2. The widget must never recompose more than once per story minute.

Done when:
- [JVM] LockWidgetsTest with the mini title declaring a countdown to a story instant: it shows the right remaining time, updates per story minute and disappears when its condition turns false

## P15.17 [S] :platform: A bridge to real notifications, empty for now

Depends on: P09.18

Files:
- `platform/src/main/kotlin/studio/platform/SystemNotifier.kt`
- `platform/src/test/kotlin/studio/platform/SystemNotifierTest.kt`

Define the port a later book fills: `SystemNotifier.schedule(titleId, atEpochMs, text)` and `cancel(titleId)`, for a real Android notification when a live-mode gate opens. Ship the no-op implementation and wire it into the graph, request no permission, create no channel. Decide now only the rules that will bind the real one: never more than one notification per title per day; never between 22:00 and 07:00 device time; the text is always the story's own lock-screen line or a neutral reminder, never a spoiler and never marketing copy.

Done when:
- [JVM] SystemNotifierTest: the no-op records calls for assertions; the manifest still declares no notification permission

## P15.18 [U] :ui:phone: The opening of Episode 1, played through the UI

Depends on: P15.03, P15.04, P15.06, P11.14

Files:
- `ui/phone/src/test/kotlin/studio/ui/phone/E1OpeningUiTest.kt`

The first end-to-end UI test of real content. With the session bot driving semantics on Robolectric in virtual time, play Tareekh Episode 1 from the cold open through the creation of the second group (script line 66): tap each notice as it arrives, tap send when the composer placeholder is ready, pick the first option on decision placeholders. Assert at each of six checkpoints: which context is focused, the lock or banner contents, badge counts per thread, and the status-bar time. The chat screens are still placeholders that list item counts; the point is that notification routing, focus and order are correct before real chat rendering exists.

Done when:
- [JVM] E1OpeningUiTest: six checkpoints pass; the world hash at the end equals the engine-only run of the same inputs

## P15.19 [S] :ui:phone: Notifications for screen readers

Depends on: P15.04, P12.18

Files:
- `ui/phone/src/main/kotlin/studio/ui/phone/notify/NotifyA11y.kt`
- `ui/phone/src/test/kotlin/studio/ui/phone/NotifyA11yTest.kt`

A banner is announced politely with sender and preview once; the lock stack is a list with each row a button labelled "sender, preview, opens chat"; the leading pill is a button "new message from sender"; the episode ending announces the final line and then the continue button. Timed elements never disappear while focused by accessibility: a banner under accessibility focus stays until focus leaves. Reduce motion replaces slides with fades.

Done when:
- [JVM] NotifyA11yTest: semantics trees for lock, banner and ending contain the expected labels and roles; a focused banner does not time out in virtual time

## P15.20 [S] :ui:phone: Arrivals must not disturb reading

Depends on: P15.04, P14.21

Files:
- `ui/phone/src/test/kotlin/studio/ui/phone/NotifyIsolationTest.kt`

Measure isolation with recomposition counters on a composed thread placeholder containing 200 rows: across one hundred banner arrivals, twenty badge changes, a shade pull and a burst, the rows' counters must not move, the list must not re-measure, and the status bar must recompose only on a story-minute change. Notification UI lives in sibling composition scopes fed by their own selectors; this test is what keeps a later change from quietly coupling them to the conversation.

Done when:
- [JVM] NotifyIsolationTest: row and list counters unchanged; status bar recompositions equal the number of story-minute changes

## P15.21 [S] :ui:phone: Goldens for arrivals

Depends on: P15.07, P15.13, P15.10, P15.11, P15.12

Files:
- `ui/phone/src/test/kotlin/studio/ui/phone/NotifyShotsTest.kt`

Full-screen goldens with the test host: lock with a stack; a banner over a thread placeholder; the leading pill; a burst; the reminder; a missed call; the ending hold and the ending with continue; each on `PhoneTall` in both themes, plus `PhoneSmall` at font scale 1.3 for the three densest (stack of five, burst, ending). Frame strips for banner in and out and for the ending sequence at five instants.

Done when:
- [SHOT] `NotifyShots` verifies its goldens; count recorded

## P15.22 [S] docs: Haptic patterns, written for a human to judge

Depends on: P15.09

Files:
- `docs/haptics.md`
- `tools/device/haptics-demo.md`

List every haptic token with its exact pattern (primitive names and scales, fallback timings and amplitudes) and what it should feel like in a few words (a fingertip tap; a dull knock; a heartbeat). Add a short script for the owner: a debug-menu page plays each pattern on his phone with its name, and he marks each as right, too strong, too weak or wrong character. Vibration cannot be judged in an emulator or by a coding agent; this page is how the judgement gets made and recorded.

Done when:
- [DOC] `docs/haptics.md` lists all tokens
- [DEV] owner's marks for each pattern recorded in the ledger (pending-device)

## P15.23 [S] :ui:phone: Corner cases of arrival

Depends on: P15.04, P15.06

Files:
- `ui/phone/src/test/kotlin/studio/ui/phone/NotifyEdgeTest.kt`

Cover the awkward moments. A notice arrives during an app-open transition: it waits until the transition ends. The player taps a banner as it is leaving: the tap wins. The window is resized with a banner up: it stays attached to the phone column. Two contexts raise notices in the same frame: order follows `seq`. The player locks nothing (there is no lock button); the app going to the background with a banner up drops the banner and keeps the notice. A notice for a thread hosted by an app without a plugin routes to home with a logged warning.

Done when:
- [JVM] NotifyEdgeTest: the six cases behave as stated

## P15.24 [S] :ui:phone: Coming back after a long break

Depends on: P15.02, P09.14

Files:
- `ui/phone/src/main/kotlin/studio/ui/phone/lock/Recap.kt`
- `ui/phone/src/test/kotlin/studio/ui/phone/RecapTest.kt`

When the player returns to a title after more than six hours of real time, do not drop them mid-sentence. Show the lock screen with the story time and, as a stack, the last three notices they had already seen (greyed, marked as earlier), then the outstanding one if any. Unlocking returns to the screen they left. This uses the director's `Recap` and costs no story state. Below six hours, return directly to where they were.

Done when:
- [JVM] RecapTest: resuming after seven hours of fake wall time shows the recap lock screen with three earlier rows; after one hour it does not

## P15.25 [S] :ui:phone: Phase 15 gate

Depends on: P15.18, P15.20, P15.21

Files:
- `tools/device/record-opening.sh`
- `docs/book1/phase-15-report.md`
- `docs/ledger.csv`

Report: the Episode 1 opening test's checkpoints; isolation counters; the notification cue table as shipped; goldens count; and the list of what waits for a human on a device (the feel of each haptic, the loudness balance of the notification sounds, the timing of the ending). Record a 30-second screen capture script (`tools/device/record-opening.sh`) that the owner can run to film the cold open on his phone and judge it: the first thirty seconds of the game are the ones that decide whether a player stays.

Done when:
- [BUILD] `gate` green
- [DEV] owner's verdict on the filmed cold open recorded (pending-device)
- [DOC] report with the figures and the device list
