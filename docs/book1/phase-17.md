# Phase 17: Chat II: the conversation timeline, built for 120 frames a second

**Goal.** The conversation screen is where the player spends nine minutes out of ten. Build its rendering as an engine in miniature: items measured once, drawn in one pass, appended without disturbing anything on screen, scrolled through thousands of messages without a dropped frame. Every decision in this phase is checked by a counter or a benchmark, not by eye.

**After this phase.** A conversation shows real bubbles, pills, narration cards and date separators, grouped by sender, with name colours, ticks and big emoji. A synthetic thread of 2,000 messages scrolls smoothly; appending a message composes one item. The layout holds at large font sizes and on small screens.

**Exit gate**

- Appending one item to a 2,000-item thread composes that item and at most its previous neighbour (counter)
- Scroll replay over 2,000 items: text layout cache hit rate at or above 95 percent and zero full-list relayouts
- Heap growth for 2,000 items at most 6 MB (measured on the JVM)
- Macrobenchmark scroll on device: frame time P95 within Part 6 budgets on both tiers (pending-device)
- 30 timeline goldens match in both themes; layout intact at font scale 1.5

**Reads.** Part 6 (frame budgets), docs/compose-rules.md, docs/design.md, Law 5

## P17.01 [U] :engine: Timeline rows

Depends on: P16.25, P09.24

Files:
- `engine/src/main/kotlin/studio/engine/query/TimelineRows.kt`
- `engine/src/test/kotlin/studio/engine/TimelineRowsTest.kt`

Give the UI rows that need no further thought. `TimelineRow` is a sealed interface built from revealed items by a pure function: `BubbleRow` (seq, incoming or outgoing, sender id and whether to show the name, body, time text, receipt, flags for first and last of a sender run, forwarded, delayed), `PillRow`, `NarrationRow`, `ActionRow`, `PinDropRow`, `CardRow`, `DeletedRow`, `DateRow` and `UnreadRow`. Grouping follows the owner's script book: a bubble shows the sender's name only in groups and only when the previous row is not a bubble from the same sender. Keys are stable: the item's `seq`, or a derived key for date and unread rows. Rows for a context are produced incrementally: revealing one item appends one row and may change one flag on the previous row, nothing else.

Contract:
```kotlin
sealed interface TimelineRow { val key: Long; data class BubbleRow(...) : TimelineRow; data class PillRow(...) : TimelineRow; ... }
```

Done when:
- [JVM] TimelineRowsTest: a group passage of six messages from three senders yields the expected name and run flags; appending a seventh changes only the last-of-run flag of the sixth; keys are unique and stable across recomputation

## P17.02 [S] :engine: Dates and day breaks

Depends on: P17.01

Files:
- `engine/src/main/kotlin/studio/engine/query/DayBreaks.kt`
- `engine/src/test/kotlin/studio/engine/DayBreaksTest.kt`

Insert a `DateRow` before the first item of each story day in a thread, labelled from the lexicon as "Today" and "Yesterday" relative to the current story date, and as a written date otherwise. Seeded history and archive messages use their own dates. When an episode crosses midnight the break appears at the first item after it. The labels depend on the story date, so rows carry the date and the UI formats it when the story date changes, without rebuilding the list.

Done when:
- [JVM] DayBreaksTest: a thread with items on three story days has three date rows; after the story date advances, the label of the middle one changes from "Today" to "Yesterday" with the same key

## P17.03 [U] :apps:chat: Bubble geometry

Depends on: P17.01, P12.04, P12.03

Files:
- `apps/chat/src/main/kotlin/studio/apps/chat/timeline/BubbleSpec.kt`
- `apps/chat/src/test/kotlin/studio/apps/chat/BubbleSpecTest.kt`

Fix the geometry in one data object so that layout is arithmetic, not discovery. Maximum bubble width 80 percent of the list width (as in the owner's script book) and at most 420 dp. Padding 10 dp horizontal and 7 dp vertical; corner radius 18 dp with the corner nearest the sender reduced to 6 dp on the last bubble of a run; 2 dp between bubbles of a run and 10 dp between runs; name line in label style above the text in group threads; time and ticks on the bottom line at the right, sharing the last text line when there is room and dropping below it when not. `BubbleSpec.measure(textLayout, hasName, metaWidth, maxWidth)` returns width, height and the positions of name, text and meta as plain numbers.

Contract:
```kotlin
object BubbleSpec { fun measure(text: TextLayoutResult?, nameWidth: Int, metaWidth: Int, maxWidth: Int, density: Density): BubbleLayout }
```

Done when:
- [JVM] BubbleSpecTest: twelve cases with expected sizes, including a one-word message (meta beside the text), a message whose last line is full (meta below), and a name wider than the text (bubble grows to the name)

## P17.04 [U] :apps:chat: Measure text once, off the scroll path

Depends on: P17.03, P12.16

Files:
- `apps/chat/src/main/kotlin/studio/apps/chat/timeline/RowLayouts.kt`
- `apps/chat/src/test/kotlin/studio/apps/chat/RowLayoutsTest.kt`

Each bubble's text is measured once per (text, width, font scale) through the `TextCache` and its `BubbleLayout` is cached beside it in a second small cache keyed by row key and width. When an item is revealed, its layout is computed before the frame in which it appears (during the typing indicator, which is free time). When a conversation opens, layouts for the rows of the first two screens are computed during the open transition. Scrolling into older history computes layouts in the lazy list's prefetch, not on the frame the row appears. Changing font scale or window width clears both caches.

Done when:
- [JVM] RowLayoutsTest: replaying a scroll through 2,000 rows twice gives a cache hit rate above 95 percent on the second pass; revealing an item during a typing state shows its layout already cached when the row first composes

## P17.05 [U] :apps:chat: One layout pass, one draw

Depends on: P17.04

Files:
- `apps/chat/src/main/kotlin/studio/apps/chat/timeline/Bubble.kt`
- `apps/chat/src/test/kotlin/studio/apps/chat/BubbleTest.kt`
- `apps/chat/src/test/kotlin/studio/apps/chat/BubbleShotsTest.kt`

A bubble is a single composable with a custom `Layout` or a `drawWithCache` modifier: background path, name, text and meta are drawn from the cached `BubbleLayout` in one draw call sequence, with no nested rows, columns or boxes. Paths for the four corner variants are cached per width bucket. Colours come from tokens as packed values. Nothing is allocated in the draw block. The composable's parameters are the immutable row, the cached layout and stable callbacks, so it skips when nothing about it changed. Selection and highlight are drawn as overlays driven by state read in the draw phase.

Done when:
- [SHOT] `BubbleShots`: incoming and outgoing, first, middle and last of a run, with and without name, short and long, both themes
- [JVM] BubbleTest: recomposing the parent with equal parameters does not recompose the bubble; a highlight animation does not recompose it

## P17.06 [S] :apps:chat: Emoji that look right everywhere

Depends on: P17.05, P12.03

Files:
- `apps/chat/src/main/kotlin/studio/apps/chat/timeline/Emoji.kt`
- `apps/chat/src/test/kotlin/studio/apps/chat/EmojiShotsTest.kt`

A message of one to three emoji and nothing else is drawn large (34 sp) without a bubble background, as messengers do. Emoji inside text keep the line height fixed so a line with an emoji is not taller than its neighbours. Initialise `androidx.emoji2` lazily on first use off the main thread, so that emoji newer than the device's font are downloaded and drawn where Google Play services provide them, and fall back silently where they do not; the compiler's emoji audit (P03.23) tells the writer which those are. Never bundle an emoji font: it would cost about 10 MB.

Done when:
- [SHOT] `EmojiShots`: one, two and three emoji alone; emoji within text across three lines with even line spacing
- [BUILD] the release size report shows no font file

## P17.07 [S] :apps:chat: Mentions and links

Depends on: P17.05

Files:
- `apps/chat/src/main/kotlin/studio/apps/chat/timeline/Spans.kt`
- `apps/chat/src/test/kotlin/studio/apps/chat/SpansTest.kt`

Style what a messenger styles and nothing more. A mention (`@Name` or `@~Name` where the name is a member alias) is drawn in the accent colour; in groups a mention of the player is drawn bold. Web addresses and phone numbers are drawn as links but are inert: tapping does nothing and the accessibility label says "link, not available", because nothing in the fiction may open the device's real browser or dialler. Spans are computed once when the row is built and stored as index ranges, not as annotated strings rebuilt on recomposition.

Done when:
- [JVM] SpansTest: `@Samar bro yeh tera alumni group hai?` yields one mention range for the player; an email address and a phone number yield inert link ranges; a lone at-sign yields none

## P17.08 [U] :apps:chat: The list

Depends on: P17.05, P12.12

Files:
- `apps/chat/src/main/kotlin/studio/apps/chat/timeline/Timeline.kt`
- `apps/chat/src/test/kotlin/studio/apps/chat/TimelineTest.kt`

The conversation is a `StudioLazyColumn` with `reverseLayout = true`, so the newest row is index 0 at the bottom, the list is naturally anchored to the bottom, and appending a row does not shift what is on screen. Every row has its `key` and a `contentType` by row kind. Item placement animation is off for existing rows; only the newly appended row animates. The list state is hoisted and saved through the view state's scroll anchor (a row key and offset), not by index. A cache window of one viewport ahead in each direction lets composition be prepared and paused across frames.

Done when:
- [JVM] TimelineTest: appending to a list scrolled to the bottom keeps it at the bottom; appending while scrolled up leaves the visible rows' positions unchanged to the pixel; restoring from an anchor shows the same first visible row

## P17.09 [S] :apps:chat: Staying at the bottom, or not

Depends on: P17.08

Files:
- `apps/chat/src/main/kotlin/studio/apps/chat/timeline/AutoScroll.kt`
- `apps/chat/src/test/kotlin/studio/apps/chat/AutoScrollTest.kt`

Rules for following new messages. If the newest row is within 120 dp of being fully visible when a row is revealed, scroll to reveal it with a short spring. If the player has scrolled further up, do not move: show a chip above the composer with the count of new rows and an arrow; tapping it scrolls to the first new row and clears the chip. The player's own sent message always scrolls to the bottom. While a finger is on the list nothing auto-scrolls. Typing indicators count as the newest row for the purpose of staying at the bottom.

Done when:
- [JVM] AutoScrollTest: the four cases (at bottom, slightly up, far up, finger down) behave as stated; the chip count rises with reveals and clears on tap

## P17.10 [S] :apps:chat: Date chips while scrolling

Depends on: P17.08, P17.02

Files:
- `apps/chat/src/main/kotlin/studio/apps/chat/timeline/DateChip.kt`
- `apps/chat/src/test/kotlin/studio/apps/chat/DateChipShotsTest.kt`

Date rows are pills in the list. In addition, while the list is being scrolled, a floating date chip at the top shows the story day of the topmost visible row and fades out 800 ms after scrolling stops. The floating chip is computed with `derivedStateOf` from the first visible item's key, so it changes only when the day changes, not on every scroll pixel. It is drawn outside the list's composition.

Done when:
- [SHOT] `DateChipShots`: the in-list date row and the floating chip
- [JVM] scrolling 500 px within one day does not recompose the chip (counter)

## P17.11 [S] :apps:chat: System pills for every event kind

Depends on: P17.08, P12.14, P16.13

Files:
- `apps/chat/src/main/kotlin/studio/apps/chat/timeline/Pills.kt`
- `apps/chat/src/main/kotlin/studio/apps/chat/timeline/PillRegistry.kt`
- `apps/chat/src/test/kotlin/studio/apps/chat/PillsShotsTest.kt`

Render each typed event kind of Part 7.5 as a pill through a registry from kind to a small formatter that turns event fields into text with lexicon templates and an optional glyph: membership (from P16.13), message deleted, media sent by a third party, delayed message, calls, reminder, ride updates, ledger opened and synced, permission requests, recorder on and off, app notices, cards, private-message notice. An unknown kind falls back to showing the event's raw text as a plain pill, so a title's new event pattern is visible before anyone writes a formatter for it. Titles and later phases add formatters through the same registry.

Done when:
- [SHOT] `PillsShots`: one pill per kind in both themes
- [JVM] an event of an unregistered kind renders its raw text

## P17.12 [S] :apps:chat: Narration and actions in the list

Depends on: P17.08, P14.11

Files:
- `apps/chat/src/main/kotlin/studio/apps/chat/timeline/NarrationRows.kt`
- `apps/chat/src/test/kotlin/studio/apps/chat/NarrationRowsShotsTest.kt`

Place the shell's `NarrationCard` and action line in the conversation: full width between margins, 12 dp above and below, never grouped with bubbles. A narration row with several beats reveals them as the director reveals the item; because one item holds all its beats, the row shows a tap-to-continue affordance and each tap calls `hurry` until all beats are shown, then the next item may arrive. Beats already seen stay visible; history shows all beats at once.

Done when:
- [SHOT] `NarrationRowsShots`: a narration row between two runs of bubbles; a three-beat row with one beat shown; an action line

## P17.13 [S] :apps:chat: Deleted, forwarded, quoted

Depends on: P17.05

Files:
- `apps/chat/src/main/kotlin/studio/apps/chat/timeline/BubbleExtras.kt`
- `apps/chat/src/test/kotlin/studio/apps/chat/BubbleExtrasShotsTest.kt`

Three decorations. A deleted message is a bubble with a glyph and the lexicon phrase in italic low emphasis; if the item was revealed first and deleted later by an event, the bubble changes in place with a 150 ms cross-fade and keeps its size until the fade ends. A forwarded message shows a small "Forwarded" line with an arrow above the text. A quoted reply block (used when the player answers a line with evidence) shows, inside the top of the bubble, a bar in the quoted sender's colour, their name, and one line of the quoted text; tapping it scrolls to and highlights the quoted row.

Done when:
- [SHOT] `BubbleExtrasShots`: deleted incoming and outgoing, forwarded, quoted reply with and without an attached pin chip

## P17.14 [S] :apps:chat: Media rows keep their place

Depends on: P17.05

Files:
- `apps/chat/src/main/kotlin/studio/apps/chat/timeline/MediaPlaceholders.kt`
- `apps/chat/src/test/kotlin/studio/apps/chat/MediaPlaceholdersTest.kt`

A row that will hold a photograph, a voice note or a document must have its final size before its content loads, or the list would jump. Size comes from the asset's metadata in the pack (width and height, duration, page count) or, for a placeholder asset, from the binding's aspect ratio. Photographs are at most 72 percent of the list width and 360 dp tall. This phase draws only sized placeholders with a kind glyph and caption; the media phase fills them through the message renderer registry, keyed by body kind.

Done when:
- [JVM] MediaPlaceholdersTest: a photo row has identical bounds before and after a fake image "loads"; a row for an unknown body kind renders the generic attachment placeholder

## P17.15 [S] :apps:chat: A message arriving

Depends on: P17.08, P12.06

Files:
- `apps/chat/src/main/kotlin/studio/apps/chat/timeline/Arrival.kt`
- `apps/chat/src/test/kotlin/studio/apps/chat/ArrivalShotsTest.kt`

A newly revealed bubble enters with `bubbleIn`: 12 dp upward translation and fade on its own layer, 180 ms to settle. Only rows revealed while the conversation is on screen animate; rows present when the screen opens do not. If several rows are revealed within 90 ms (after a resume or a hurry), stagger their start by 60 ms each and cap the queue at five; beyond that they appear without animation. Outgoing bubbles use `sendFly` from the composer instead (Phase 18). The animation never changes the row's measured size.

Done when:
- [SHOT] `ArrivalShots`: frame strip of one incoming bubble at 0, 60, 120, 240 ms
- [JVM] eight rows revealed in one frame animate five and place three instantly; row heights are constant through the animation

## P17.16 [S] :apps:chat: Typing dots in the list

Depends on: P17.08, P09.05

Files:
- `apps/chat/src/main/kotlin/studio/apps/chat/timeline/TypingRow.kt`
- `apps/chat/src/test/kotlin/studio/apps/chat/TypingRowShotsTest.kt`

When the director reports typing in this conversation, a small incoming bubble with three dots appears as the newest row, with the sender's name in groups. The dots are one `Canvas` animated by a single infinite transition read in the draw phase; the row composes once. When the message arrives, the typing bubble is replaced by the message bubble with a size cross-fade that grows from the dots' bounds to the message's bounds, so the eye reads it as the same object. If typing stops with no message (a hesitation), the bubble shrinks and fades.

Done when:
- [SHOT] `TypingRowShots`: dots at three phases; the replace transition at 0, 80, 160 ms
- [JVM] sixty frames of dot animation cause zero recompositions

## P17.17 [S] :apps:chat: Ticks

Depends on: P17.05, P09.12

Files:
- `apps/chat/src/main/kotlin/studio/apps/chat/timeline/Ticks.kt`
- `apps/chat/src/test/kotlin/studio/apps/chat/TicksShotsTest.kt`

Outgoing bubbles show receipt ticks beside the time: one grey for sent, two grey for delivered, two in the accent colour for read. A change of state cross-fades the glyph in 150 ms on the meta layer only. The receipt state comes from a small per-thread selector keyed by `seq`, so a change in one message's receipt does not touch other rows. The messages skin (P16.05) has no ticks.

Done when:
- [SHOT] `TicksShots`: the three states and the two transitions
- [JVM] a receipt change recomposes nothing and redraws one bubble's meta layer

## P17.18 [S] :apps:chat: Selecting a message

Depends on: P17.05, P12.07

Files:
- `apps/chat/src/main/kotlin/studio/apps/chat/timeline/Selection.kt`
- `apps/chat/src/test/kotlin/studio/apps/chat/SelectionTest.kt`

A long press on a bubble selects it: the `tick` haptic, a tinted overlay on that row, and a small action bar above the composer offering what the fiction allows: "Save as evidence" (a player pin), "Use as answer" when a tool is waiting, and "Info". Only one row can be selected. Tapping elsewhere, back, or scrolling far clears it. Selection state lives in the conversation's state holder as the selected key, read by bubbles in the draw phase, so selecting does not recompose rows.

Done when:
- [JVM] SelectionTest: long press selects and shows the three actions when a tool is pending and two otherwise; back clears selection before leaving the conversation; selection survives a new message arriving

## P17.19 [S] :apps:chat: Jumping to a message

Depends on: P17.08

Files:
- `apps/chat/src/main/kotlin/studio/apps/chat/timeline/JumpTo.kt`
- `apps/chat/src/test/kotlin/studio/apps/chat/JumpToTest.kt`

`Timeline.jumpTo(seq)` scrolls so the target row is centred and flashes it twice with the accent tint over 900 ms. If the row is within three viewports it scrolls with animation; if further, it jumps without animation and fades the list in, because animating through hundreds of rows drops frames and helps nobody. The target must be revealed; otherwise the call is ignored and logged. This is used by search results, quoted replies, pin sources and notifications.

Done when:
- [JVM] JumpToTest: near targets animate, far targets jump; the flash runs on the target row only and does not recompose neighbours; an unrevealed target is ignored

## P17.20 [U] :apps:chat: Counters that prove it

Depends on: P17.08, P17.15, P17.16

Files:
- `apps/chat/src/test/kotlin/studio/apps/chat/TimelinePerfTest.kt`
- `apps/chat/src/main/kotlin/studio/apps/chat/timeline/Counters.kt`

Add debug-only recomposition and layout counters to the timeline (compiled out of release by a constant) and assert the properties this phase promises, on a 2,000-row synthetic thread under Robolectric: revealing one row composes one row and updates at most one neighbour; a receipt change composes none; a typing toggle composes the typing row only; scrolling by one viewport composes only rows entering the cache window; no interaction triggers a measure of rows outside the window; the text cache hit rate over a scripted scroll is at least 95 percent. These tests are the contract; a later change that breaks one is a regression even if the screen looks the same.

Done when:
- [JVM] TimelinePerfTest: all six assertions hold; the measured counts are printed and recorded

## P17.21 [U] :benchmark: Scrolling on a real device

Depends on: P17.20, P13.25

Files:
- `benchmark/src/androidTest/kotlin/studio/benchmark/ChatScrollBenchmark.kt`
- `tools/device/bench-chat.sh`
- `docs/benchmarks.md`

Create the macrobenchmark module's first scenario: start the benchmark build variant with a debug-free synthetic title of one thread with 2,000 mixed rows (text of varied length, emoji, pills, placeholders), open the conversation, fling up five times and down five times, and report `FrameTimingMetric`. Budgets from Part 6: P95 frame time 16.6 ms at 60 Hz on the floor device and 8.3 ms at 120 Hz on the reference device, janky frames at most 1 percent and 0.5 percent. `bench-chat.sh` runs it and prints the four numbers. `docs/benchmarks.md` explains how to run each benchmark and where results are recorded.

Done when:
- [BUILD] `:benchmark:assemble` succeeds
- [DEV] the four numbers for each available device recorded against budget (pending-device)

## P17.22 [S] :apps:chat: Memory of a long conversation

Depends on: P17.20

Files:
- `apps/chat/src/test/kotlin/studio/apps/chat/TimelineMemoryTest.kt`

Measure, on the JVM, the heap cost of holding a 2,000-row conversation: the engine's items, the row list, cached layouts for the visible window and one screen each way. Budget: at most 6 MB over the empty state, with the text and layout caches at their capacity. The row list must share structure with the engine's item list rather than copy it, and layouts outside the caches must not be retained. Report the top three contributors by class from a heap histogram if the budget is missed.

Done when:
- [JVM] TimelineMemoryTest: heap delta for 2,000 rows at or under 6 MB, measured value recorded

## P17.23 [S] :apps:chat: Large type and awkward text

Depends on: P17.05

Files:
- `apps/chat/src/test/kotlin/studio/apps/chat/TimelineRobustShotsTest.kt`

Screenshots of the hard cases at font scales 1.0, 1.3 and 1.5 on `PhoneSmall`: a 600-character message; a 90-character word with no spaces (it must break inside the bubble, never overflow); a message of only spaces and a line break; mixed Latin and Devanagari text with emoji; a 40-character sender name in a group; a time string in a locale with long forms; a narrow split-screen width of 280 dp. Nothing may clip, overlap the meta line or extend past the 80 percent width.

Done when:
- [SHOT] `TimelineRobustShots`: 21 images verified; none shows clipped or overlapping text (checked by a pixel test that the bubble background fully contains the text bounds)

## P17.24 [S] :apps:chat: Timeline goldens

Depends on: P17.11, P17.12, P17.13, P17.16

Files:
- `apps/chat/src/test/kotlin/studio/apps/chat/TimelineShotsTest.kt`

Thirty full-conversation goldens through the test host with scripted mini content and with the first two conversations of Tareekh Episode 1: one-to-one and group passages, a run of five from one sender, pills of several kinds between messages, a narration row, a deleted message, a forwarded message, emoji-only rows, the typing row, the unread divider, the new-messages chip, and a selected row; `PhoneTall` in both themes and `PhoneSmall` at font scale 1.3 for six of them.

Done when:
- [SHOT] `TimelineShots` verifies 30 goldens; total golden size recorded

## P17.25 [S] :apps:chat: Phase 17 gate

Depends on: P17.20, P17.21, P17.22, P17.24

Files:
- `docs/book1/phase-17-report.md`
- `docs/ledger.csv`

Report the counters from the performance test, the cache hit rate, the heap figure, the goldens count and the benchmark numbers (or their pending-device status). Include a short paragraph in plain words on what makes the list fast, for the owner: text is measured once; a bubble is one drawing, not a stack of boxes; a new message touches one row; nothing on screen moves when something arrives above it. If any counter assertion had to be relaxed to pass, say so and why; a relaxed assertion is a decision for the owner, not a detail.

Done when:
- [BUILD] `gate` green
- [DOC] report with the figures and the plain-words paragraph
- [DEV] device benchmark numbers attached when available
