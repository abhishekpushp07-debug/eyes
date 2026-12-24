# Phase 18: Chat III: the composer, sending, and a conversation that feels alive

**Goal.** The player does not type; the protagonist does, and the player's thumb releases each line. Build the composer that shows the next line being typed, the send gesture, the reply options, the deleted draft, and the small live behaviours (ticks, typing, arrivals while scrolled away) that make a scripted conversation feel like a real one.

**After this phase.** Episode 1 can be played in the real chat interface up to the first tool: messages arrive with typing, the player's lines appear in the composer and are sent with a tap that answers in the same frame, replies are chosen from chips, and the deleted draft plays out in front of the player.

**Exit gate**

- UI end-to-end test: the first 40 inputs of Episode 1 played through the interface give the same world hash as the engine-only run
- Tap on send to first visual change within one frame (asserted on the test clock)
- Double taps and rapid taps never send twice (journal length check)
- Composer, option tray and draft sequences match their goldens
- Every interactive element has a 48 dp target and a spoken label

**Reads.** Part 4.6 (director states), docs/director.md, docs/design.md, Part 6 (touch response)

## P18.01 [U] :apps:chat: Composer bar

Depends on: P17.25, P09.10

Files:
- `apps/chat/src/main/kotlin/studio/apps/chat/composer/Composer.kt`
- `apps/chat/src/main/kotlin/studio/apps/chat/composer/ComposerState.kt`
- `apps/chat/src/test/kotlin/studio/apps/chat/ComposerTest.kt`
- `apps/chat/src/test/kotlin/studio/apps/chat/ComposerShotsTest.kt`

The bar at the bottom of a conversation has four states from the director: `Idle` (an empty field with the lexicon's placeholder and inert attach and camera glyphs), `Composing(text, typed)` (the protagonist's next line appearing grapheme by grapheme with a caret), `Ready(text)` (the full line, send button lit and gently pulsing once), and `Ghost` (a draft being typed and deleted, P18.05). The field grows to at most five lines and then scrolls internally to keep the caret visible. The player cannot edit the text. The bar reads only the composing selector, so message arrivals do not recompose it, and its height changes are animated with the list above following in the same frame.

Done when:
- [SHOT] `ComposerShots`: idle; composing at 10 and 60 graphemes; ready with one line and with five lines; both themes
- [JVM] ComposerTest: 30 arriving messages leave the composer's recomposition counter unchanged

## P18.02 [U] :apps:chat: Send

Depends on: P18.01, P12.06

Files:
- `apps/chat/src/main/kotlin/studio/apps/chat/composer/SendFlow.kt`
- `apps/chat/src/test/kotlin/studio/apps/chat/SendFlowTest.kt`
- `apps/chat/src/test/kotlin/studio/apps/chat/SendFlowShotsTest.kt`

Tapping send in `Ready`: in the same frame the button depresses and the `confirm` haptic and `ui.send` cue are requested; the intent `Play(Send)` is posted; the text leaves the field and travels to its place as a new outgoing bubble (`sendFly`, 220 ms, a shared-bounds movement on one layer) while the list scrolls to the bottom; the field returns to idle or begins composing the next line. Tapping while still `Composing` completes the text at once (first tap) and sends on the second. The visual response must not wait for the session: the bubble's flight starts optimistically and lands on the real row when the state arrives; if the input is rejected the bubble returns to the field.

Done when:
- [JVM] SendFlowTest: the first frame after the tap shows the pressed state and the flight has started; a rejected input restores `Ready`
- [SHOT] `SendFlowShots`: flight at 0, 70, 140, 220 ms

## P18.03 [S] :apps:chat: Auto-send and pace

Depends on: P18.02, P13.12

Files:
- `apps/chat/src/main/kotlin/studio/apps/chat/composer/AutoSend.kt`
- `apps/chat/src/test/kotlin/studio/apps/chat/AutoSendTest.kt`

With auto-send on, the director sends each ready line after its delay; the composer shows a thin progress line filling over that delay and the player may tap to send sooner. With pace set to fast, composing and flights run at the director's fast factor. A tap anywhere on the conversation (not on a control) calls `hurry` once; the composer's typing completes if it was composing, otherwise the next arriving item is hastened. These three controls are the whole of the reading-speed interface inside a conversation.

Done when:
- [JVM] AutoSendTest in virtual time: auto-send fires once at the delay; an earlier tap sends once and cancels the timer; a conversation tap completes composing

## P18.04 [U] :apps:chat: Reply options

Depends on: P18.01, P12.10, P08.21

Files:
- `apps/chat/src/main/kotlin/studio/apps/chat/composer/OptionTray.kt`
- `apps/chat/src/test/kotlin/studio/apps/chat/OptionTrayTest.kt`
- `apps/chat/src/test/kotlin/studio/apps/chat/OptionTrayShotsTest.kt`

When the open interaction is a `REPLY` in this conversation and everything before it is revealed, a tray rises above the composer with one `OptionChip` per option, in script order, full width, text wrapping to as many lines as needed. Choosing one: the tray collapses, the chosen text appears in the composer as `Ready` for 150 ms and is sent by the same flight as any line (for a quoted say mode, only the quoted words fly). In retry mode a wrong pick is sent like any other; when the reply has played out the tray returns with that chip disabled. The tray never covers the last message: the list is padded by the tray's height and scrolled so the line being answered stays visible.

Done when:
- [SHOT] `OptionTrayShots`: two, three and four options; a 45-word option; one disabled; font scale 1.3
- [JVM] OptionTrayTest: choosing sends `Choose` with the right index exactly once; the last incoming bubble remains fully visible with the tray open

## P18.05 [S] :apps:chat: The draft that was never sent

Depends on: P18.01, P09.11, P14.17

Files:
- `apps/chat/src/main/kotlin/studio/apps/chat/composer/DraftGhost.kt`
- `apps/chat/src/test/kotlin/studio/apps/chat/DraftGhostShotsTest.kt`

Perform the director's `DraftGhost`: the text types into the composer at the protagonist's speed with the ghost keyboard's keys flashing, rests, then deletes backwards three times faster, leaving the field empty; then the pill recording the deleted draft appears in the conversation. The send button stays unlit throughout and taps on it do nothing. This sequence cannot be hurried. For screen readers the whole event is announced once as the lexicon's "typed, then deleted" phrase with the text.

Done when:
- [SHOT] `DraftGhostShots`: frames at a third typed, fully typed, half deleted, empty with the pill
- [JVM] taps during the sequence send nothing and do not shorten it

## P18.06 [S] :apps:chat: Their typing

Depends on: P17.16, P16.08

Files:
- `apps/chat/src/main/kotlin/studio/apps/chat/live/TypingPresence.kt`
- `apps/chat/src/test/kotlin/studio/apps/chat/TypingPresenceTest.kt`

Join the three places typing appears so they never disagree: the header subtitle, the typing bubble in the list, and the conversation list's preview. All three read the same per-thread typing selector. In groups the header shows "Name is typing…" and, for two at once, "Name and Name are typing…"; the list shows one bubble per typing sender, at most two. When typing stops without a message the three clear together. A contact with typing profile `none` (system-like senders) never shows typing anywhere.

Done when:
- [JVM] TypingPresenceTest: a scripted typing start and stop updates all three places within one frame of each other; two senders typing in a group show the combined header text

## P18.07 [S] :apps:chat: Receipts in the open conversation

Depends on: P17.17, P09.12

Files:
- `apps/chat/src/main/kotlin/studio/apps/chat/live/Receipts.kt`
- `apps/chat/src/test/kotlin/studio/apps/chat/ReceiptsUiTest.kt`

Connect the director's receipt states to the ticks of the bubbles on screen and to the conversation list's preview tick. A message turning read while the player watches plays the tick transition and nothing else: no sound, no vibration. Receipts for messages scrolled off screen update silently. In a group, ticks turn read on the first reply from anyone. Opening the message's info sheet shows the three story times (sent, delivered, read) when they exist.

Done when:
- [JVM] ReceiptsUiTest: a reply turns the previous outgoing bubble's ticks to read in the same frame the typing bubble appears; an off-screen message updates without composing its row

## P18.08 [S] :apps:chat: Arrivals when the player is elsewhere in the conversation

Depends on: P17.09, P15.04

Files:
- `apps/chat/src/main/kotlin/studio/apps/chat/live/ArrivalRouting.kt`
- `apps/chat/src/test/kotlin/studio/apps/chat/ArrivalRoutingTest.kt`

Decide by one rule where an arrival shows. Conversation on screen and at the bottom: inline with animation and the soft in-chat tick. On screen but scrolled up: the new-messages chip increments and the tick plays, no banner. Another conversation or app on screen: the director is waiting for focus, so the notification layer shows the banner and pill; nothing changes here. Media viewer or info page of this conversation open: treat as "scrolled up" and show the chip on return. The conversation never shows a banner for itself.

Done when:
- [JVM] ArrivalRoutingTest: the four situations produce the stated effect and no other

## P18.09 [U] :apps:chat: Swipe on a message

Depends on: P17.05, P14.09

Files:
- `apps/chat/src/main/kotlin/studio/apps/chat/gesture/SwipeReply.kt`
- `apps/chat/src/test/kotlin/studio/apps/chat/SwipeReplyTest.kt`

A horizontal drag on a bubble moves it up to 72 dp toward the centre on its own layer, with a reply glyph fading in behind it; passing 56 dp fires the `tick` haptic once and arms the action; releasing while armed triggers `onSwipe(row)` and the bubble springs back; releasing before that just springs back. Vertical scrolling must win when the drag is mostly vertical (angle test in the first 12 dp), and the system back gesture must win at the screen edges (exclusion rects from the shell, within the platform limit). The gesture is available on any bubble; what it does is decided by the caller: in this phase it opens a quoted reply preview with nothing to send; Phase 20 attaches evidence to it.

Done when:
- [JVM] SwipeReplyTest: a 60 dp horizontal drag arms and triggers once; a 40 dp drag does not; a diagonal drag scrolls the list; the bubble's translation never recomposes it (counter)

## P18.10 [S] :apps:chat: Long-press menu

Depends on: P17.18

Files:
- `apps/chat/src/main/kotlin/studio/apps/chat/gesture/MessageMenu.kt`
- `apps/chat/src/test/kotlin/studio/apps/chat/MessageMenuTest.kt`

Complete the selection bar of P17.18 with its three actions. "Save as evidence" issues `SavePin(thread, seq)` and plays the pin cue (the evidence phase adds the animation). "Use as answer" appears only when the open interaction accepts message targets and issues `Submit` with this message. "Info" opens the message info sheet. Copying text, forwarding, reacting and deleting are not offered: each would let the player do something the story has not written. The bar's labels come from the lexicon and the title may rename "evidence".

Done when:
- [JVM] MessageMenuTest: "Save as evidence" adds a player pin for that message; "Use as answer" is absent with no tool pending and present with one; choosing it sends `Submit(Message)`

## P18.11 [S] :apps:chat: Message info

Depends on: P18.10

Files:
- `apps/chat/src/main/kotlin/studio/apps/chat/live/MessageInfo.kt`
- `apps/chat/src/test/kotlin/studio/apps/chat/MessageInfoShotsTest.kt`

A small sheet for one message: sender, story date and time sent; for the player's messages, delivered and read times; for a delayed message, "typed at" and "sent at" as two lines (the story uses the difference); for media, the file details supplied by the binding (taken at, sent at, device name), which is how the player can tell when a photograph was really taken. Fields without data are omitted, never shown empty. Reading a file's details is reported as an act so a story moment bound to "open the photograph and read its info" can resolve.

Done when:
- [SHOT] `MessageInfoShots`: a plain message, a delayed message, a photograph with taken and sent times
- [JVM] opening a media message's info sends the act once

## P18.12 [S] :apps:chat: A message typed earlier and sent late

Depends on: P17.11

Files:
- `apps/chat/src/main/kotlin/studio/apps/chat/live/DelayedMessage.kt`
- `apps/chat/src/test/kotlin/studio/apps/chat/DelayedMessageShotsTest.kt`

The `msg.delayed` event (a message typed at one time and delivered later, when the sender's phone finds a network again) is drawn as a pill stating the count and both times, followed by the message itself whose meta line shows the original typed time with a small clock glyph instead of the delivery time. The bubble is otherwise ordinary; its position in the list is by delivery. Its info sheet shows both times.

Done when:
- [SHOT] `DelayedMessageShots`: the pill and the bubble with the clock glyph

## P18.13 [S] :apps:chat: Calls inside a conversation

Depends on: P17.11, P15.11

Files:
- `apps/chat/src/main/kotlin/studio/apps/chat/live/CallPills.kt`
- `apps/chat/src/test/kotlin/studio/apps/chat/CallPillsShotsTest.kt`

Draw call events in the thread as pills with a phone glyph: missed call with time; several missed calls with their count; outgoing call "ringing" which, when followed by a `call.ended` event, becomes "call ended" with its duration and any narration that the event carries shown as a narration row beneath. Tapping a call pill does nothing in Book 1. The pills use the notification layer's wording so the lock screen and the thread say the same thing.

Done when:
- [SHOT] `CallPillsShots`: missed, three missed, ringing, ended with a narration line

## P18.14 [U] :apps:chat: The bottom of the screen follows the story

Depends on: P18.01, P18.04, P08.21

Files:
- `apps/chat/src/main/kotlin/studio/apps/chat/composer/BottomArea.kt`
- `apps/chat/src/test/kotlin/studio/apps/chat/BottomAreaTest.kt`

One component owns what is shown at the bottom of a conversation and chooses by priority: an action bar for a selected message; the option tray for an open reply; a proof prompt strip for an open proof in this thread (a one-line hint that a line here can be challenged, per the title's hint setting; evidence attaches in Phase 20); a tool strip with a button that opens the tool surface when the open interaction is a tool or card routed to this thread; the composer in its current state; and for read-only threads (archive, a contact who has left the story) a quiet "you can't reply to this conversation" line. Transitions between them are height animations with the list following. Exactly one is shown.

Done when:
- [JVM] BottomAreaTest: each of the six conditions shows its component and only it; changing condition animates height without the list jumping (first visible row stable)

## P18.15 [S] :apps:chat: Unknown numbers

Depends on: P16.04

Files:
- `apps/chat/src/main/kotlin/studio/apps/chat/live/UnknownNumber.kt`
- `apps/chat/src/test/kotlin/studio/apps/chat/UnknownNumberShotsTest.kt`

A conversation with an unknown number opens with the messenger's usual strip under the header ("not in your contacts") with block and add buttons drawn disabled, the masked number as title, no presence and no typing. Its messages are ordinary bubbles. The strip scrolls away with the content. Nothing here hints at who the number is; a title that wants the number to gain a name later does so with a story event, and the header then changes.

Done when:
- [SHOT] `UnknownNumberShots`: the strip, a short exchange, both themes

## P18.16 [S] :apps:chat: Groups: mentions, names, the player among others

Depends on: P17.07

Files:
- `apps/chat/src/main/kotlin/studio/apps/chat/live/GroupBehaviour.kt`
- `apps/chat/src/test/kotlin/studio/apps/chat/GroupBehaviourShotsTest.kt`

In a group, incoming bubbles show the sender's name in that sender's stable colour on the first bubble of a run and a small avatar at the last. The player's messages are on the right without a name. A mention of the player is bold in the bubble and marks the conversation row with an at-sign beside the badge. The admin's lines are not styled differently. Members who have been removed keep their name and colour on old messages. Twelve or more members must not break the header or the info page.

Done when:
- [SHOT] `GroupBehaviourShots`: a passage with four senders, a mention of the player, and a message from a member later removed

## P18.17 [S] :apps:chat: What the player did, shown as a line

Depends on: P17.12

Files:
- `apps/chat/src/main/kotlin/studio/apps/chat/live/ActionLines.kt`
- `apps/chat/src/test/kotlin/studio/apps/chat/ActionLinesShotsTest.kt`

Options that are acts rather than words leave a `PlayerAction` item. Draw it as a short right-aligned line in label style with a small glyph by kind when the binding gives one (opened, forwarded, called, went there). Forwarding is common in the scripts ("you forward both lines to the Inspector"): when a narration beat says so and a binding marks it, show a compact "forwarded" card with the count instead of plain text. A title can switch action lines off.

Done when:
- [SHOT] `ActionLinesShots`: three action lines with different glyphs and a forwarded card

## P18.18 [U] :apps:chat: Nothing happens twice

Depends on: P18.02, P18.04

Files:
- `apps/chat/src/main/kotlin/studio/apps/chat/composer/InputGuard.kt`
- `apps/chat/src/test/kotlin/studio/apps/chat/InputGuardTest.kt`

Guard every control that issues a story input. Each press takes a token from the session state's version; an input is posted only if the state has not moved since the control was drawn, and a control is disabled from the moment it is pressed until a new state arrives or 400 ms pass. Rapid double taps on send, two fingers on two options, a tap during a window resize or during the send flight, and a tap that lands as the tray is collapsing must all produce at most one input. The engine would reject a stale input anyway; the guard keeps the interface from flickering through a rejected state.

Done when:
- [JVM] InputGuardTest: ten taps in 100 ms on send produce one `Send`; simultaneous presses on two options produce one `Choose`; the journal length equals the number of accepted inputs in a 500-event random tap storm

## P18.19 [S] :apps:chat: Cues for conversation events

Depends on: P14.19, P12.08

Files:
- `apps/chat/src/main/kotlin/studio/apps/chat/live/ChatCues.kt`
- `apps/chat/src/test/kotlin/studio/apps/chat/ChatCuesTest.kt`

One table for the conversation: send (`ui.send`, `confirm`), receive in focus (`ui.receive`, no haptic), pin saved (`ui.pin`, `confirm`), option chosen (`tick`), swipe armed (`tick`), long-press select (`tick`), wrong and right are left to the evidence phase. Cues attached to items by bindings override the defaults for that item. The table is data in the phone profile's cue set and documented in `docs/notification-cues.md` beside the notification table.

Done when:
- [JVM] ChatCuesTest: each event requests its token once; a bound cue replaces the default for its item

## P18.20 [S] :apps:chat: The composer and options for screen readers

Depends on: P18.04, P12.18

Files:
- `apps/chat/src/main/kotlin/studio/apps/chat/composer/ComposerA11y.kt`
- `apps/chat/src/test/kotlin/studio/apps/chat/ComposerA11yTest.kt`

The composer is announced as "your message" with its text and a "send" button; while composing it announces the full text once, not each character. The option tray is a list "choose a reply, n options" and each chip reads its whole text; a disabled chip says "already said". New incoming messages are announced politely as "name: text" when the conversation has accessibility focus, batched if several arrive within a second. The swipe gesture has an equivalent custom action on each bubble ("reply to this message"). Auto-send can be enabled so that no timed gesture is required.

Done when:
- [JVM] ComposerA11yTest: semantics for composer, tray and bubble actions match the description; three messages within one second produce one announcement

## P18.21 [U] :apps:chat: Episode 1 through the real interface

Depends on: P18.14, P18.18, P11.14

Files:
- `apps/chat/src/test/kotlin/studio/apps/chat/E1ChatFlowTest.kt`

Play Tareekh Episode 1 from the cold open to script line 97 (the end of the first exchange with the retired investigator, before the first proof) on Robolectric in virtual time, driving only semantics: tap notices, tap send, choose option chips by their text, and use the decision sheet placeholder for card and tool choices. At each of ten checkpoints assert the visible conversation's last three rows by kind and sender, the bottom area's component, the status-bar time and the badges. At the end, compare the world hash with the engine-only run of the same choices. This is the proof that the chat interface performs the script faithfully.

Done when:
- [JVM] E1ChatFlowTest: ten checkpoints pass and the world hashes are equal; total virtual time and number of semantic actions recorded

## P18.22 [S] :apps:chat: Goldens for the live states

Depends on: P18.05, P18.04, P18.14

Files:
- `apps/chat/src/test/kotlin/studio/apps/chat/ChatLiveShotsTest.kt`

Full-screen goldens of a conversation in each live state: composing; ready; option tray with three options; a retry tray with one disabled; the draft ghost mid-way; typing bubble present; new-messages chip; action bar for a selected message; read-only conversation; unknown-number strip; `PhoneTall` in both themes, and `PhoneSmall` at font scale 1.3 for the tray and composer states.

Done when:
- [SHOT] `ChatLiveShots` verifies its goldens; count recorded

## P18.23 [S] docs: The small motions, listed

Depends on: P18.02, P18.04, P18.05

Files:
- `docs/chat-motion.md`

Write the table of every motion and timing in the conversation with its token, duration and purpose, for the owner and for later tuning: bubble arrival, send flight, tray rise and collapse, composer growth, typing bubble morph, tick change, highlight flash, swipe spring, draft typing and deletion speeds, auto-send progress. Add the reduce-motion behaviour of each. This is the sheet to mark up after playing on a phone ("send feels slow", "tray too bouncy"); changes are made to tokens, not to screens.

Done when:
- [DOC] `docs/chat-motion.md` lists every motion used in `:apps:chat` (a test compares the token names referenced in the module with the table)

## P18.24 [S] :apps:chat: When the player waits

Depends on: P18.14, P09.17

Files:
- `apps/chat/src/main/kotlin/studio/apps/chat/live/IdleNudge.kt`
- `apps/chat/src/test/kotlin/studio/apps/chat/IdleNudgeTest.kt`

If the story is waiting on the player in this conversation and nothing has been touched for 20 seconds, nudge once, gently: the send button pulses twice, or the option chips shimmer once, or the proof strip brightens. After 60 seconds, once more; then never again for that input. No sound, no vibration, no text telling the player what to do. The nudge is driven by the director's nudge state so it also respects pauses. A setting turns nudges off.

Done when:
- [JVM] IdleNudgeTest in virtual time: nudges at 20 and 60 seconds and not after; none while paused; none with the setting off

## P18.25 [S] :apps:chat: Phase 18 gate

Depends on: P18.21, P18.22, P18.23

Files:
- `tools/device/feel-check-chat.md`
- `docs/book1/phase-18-report.md`
- `docs/ledger.csv`

Report the end-to-end test's checkpoints and hash, the tap-storm result, goldens count and the recomposition counters of the composer and bottom area. Write `tools/device/feel-check-chat.md`, a ten-line checklist for the owner on a phone: does send answer instantly; does the bubble land where the eye expects; do options read comfortably one-handed; is the deleted draft legible and uncomfortable in the right way; does the conversation ever jump. Each line gets a mark from 1 to 5. Feel cannot be asserted in a test; this is how it is recorded.

Done when:
- [BUILD] `gate` green
- [DEV] the owner's ten marks recorded in the ledger (pending-device)
- [DOC] report with the figures
