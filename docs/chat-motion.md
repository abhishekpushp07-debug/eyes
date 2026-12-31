# Chat motion

Tune the named value at its source, then update this sheet. Mark the row that felt slow, busy or hard to follow on a phone. File names distinguish tokens with the same local name. Milliseconds use the active reading clock unless driven by a Compose animation. A pause never advances a story timer.

The reduced-motion column is the playback target. Thread entrances, badge changes, bottom height and the ready pulse have direct switches. Where the clock, animation spec or row modifier comes from the host, the host must select the fallback. The live controls use the kit’s press scale and flight duration. Verify their feel on a device.

| Token | Time | Purpose | Reduced motion |
| --- | --- | --- | --- |
| `ListMotion.sheetUp` | supplied spec | Reorder a changing thread list | Place at the new index |
| `ListMotion.press` | supplied spec | Pop a rising unread count | Fade in |
| `ListMotion.ENTER_MS` | 200 ms | Grow and fade a new thread from the top edge | Fade only |
| `Arrival.DURATION_MS` | 180 ms | Raise an incoming bubble 12 dp into place | Show at destination |
| `Arrival.BURST_MS` | 90 ms | Group messages for staggered entry | Bypass queue |
| `Arrival.STAGGER_MS` | 60 ms | Separate the first five arrivals in a burst | No stagger |
| `LiveConversation.press` | 90 ms | Apply the kit’s 0.97 scale at send | No scaling |
| `LiveConversation.sendFly` | 220 ms | Follow the message to the measured outgoing row | Land immediately |
| `LiveProof.EXPLANATION_MS` | 2000 ms | Explain why the selected line cannot be challenged | Keep the reading interval |
| `ProofStrip.IDLE_MS` | 25000 ms | Show the subtle proof hint after inactivity while the chat is active | Keep the idle threshold |
| `ProofFlow.SEND_MS` | 250 ms | Hold the attached evidence in the composer before submission | Keep the submission delay |
| `SubmittedRows.sendFly` | 220 ms | Move the submitted proof from the composer to its quoted row | Show the row in place |
| `SendFlow.PRESS_MS` | 90 ms | Depress the send button on the first frame | Change tint only |
| `SendFlow.SEND_FLY_MS` | 220 ms | Move text from field to row in one layer, returning on rejection | Pass a zero flight time |
| `OptionTray.HOLD_MS` | 150 ms | Show the chosen spoken line before flight | Keep the reading interval |
| `BottomArea.pillIn` | 150 ms | Raise or collapse the tray while reserving space for the last line | Resize immediately |
| `Composer.pillIn` | 150 ms | Grow the field up to five lines | Resize immediately |
| `Composer.ready.pillIn` | 150 ms | Scale up once on ready, then back over the same interval | Keep the ready colour |
| `TypingRow.DURATION_MS` | 900 ms | Cycle three typing dots while visible | Steady dots |
| `TypingRow.REPLACE_MS` | 160 ms | Morph typing into a real bubble or withdraw it | Replace in place |
| `SignState.SIGN_AFTER_MS` | 240 ms | Let the header follow the sent message before a second word comes | Keep the delay |
| `SignState.SIGN_STAYS_MS` | 4000 ms | Leave that word long enough to be read when the answer is quick | Keep the reading interval |
| `Ticks.FADE_MS` | 150 ms | Reveal a new delivery or read mark | Draw the new state |
| `BubbleExtras.DELETE_MS` | 150 ms | Crossfade a deleted body to its placeholder | Replace in place |
| `Rewording.REWORD_MS` | 180 ms | Turn old words into new ones and let the bubble grow down | New words at once |
| `DateChip.HOLD_MS` | 800 ms | Leave the floating date visible after a scroll | Keep reading time |
| `DateChip.FADE_MS` | 150 ms | Clear the date without shifting rows | Hide at end of hold |
| `SaidSo.BEAT_MS` | 700 ms | First who it was, and then that he knew | Show it with the message |
| `SaidSo.FADE_MS` | 420 ms | Let the line come up under the message | Show it with the message |
| `JumpMotion.animateScrollToItem` | viewport dependent | Centre a quoted row within three screens | Jump directly |
| `JumpMotion.REVEAL_MS` | 150 ms | Reveal a long jump without showing intervening history | Jump directly |
| `JumpTo.FLASH_MS` | 450 ms | Brighten then clear a located message | Steady highlight |
| `JumpTo.HIGHLIGHT_MS` | 900 ms | End the highlight after two flashes | Clear the steady tint |
| `NewMessageChip.returning` | spring | Settle a short scroll to the newest row | Scroll directly |
| `ComposeTimeline.returning` | spring | Grow a new row into the spare space in a short chat | Set the full height immediately |
| `RowMenu.pillIn` | 150 ms | Fade and scale the menu into place at the pressed row | Show the menu immediately |
| `SwipeLayer.bubbleIn` | kit spring | Return to rest after release or cancellation | Reset translation immediately |
| `DraftGhost.perClusterMs` | director | Type complete grapheme clusters with a matching ghost key | Keep text timing, omit key flashes |
| `DraftGhost.restMs` | director | Leave the full draft legible | Keep the pause |
| `DraftGhost.DELETE_SPEED` | 3x | Erase from the end at triple speed | Keep the text change and one announcement |
| `AutoSend.delayMs` | director | Fill the thin progress line until send or cancellation | Preserve deadline with a static affordance |
| `AutoSend.pacedDuration` | director factor | Shorten composition and flight at fast pace | Preserve reading time, skip travel |
| `InputGuard.LOCK_MS` | 400 ms | Suppress repeated actions during a pending transition | Keep lock |
| `ComposerA11y.ANNOUNCEMENT_WINDOW_MS` | 1000 ms | Batch polite updates in the focused thread | Keep batching |
| `IdleNudge.FIRST_NUDGE_MS` | 20000 ms | Offer one quiet indication after inactivity | Suppress hint |
| `IdleNudge.LAST_NUDGE_MS` | 60000 ms | Offer the final indication for this input | Suppress hint |
| `IdleNudge.NUDGE_MS` | 800 ms | Pulse send twice, sweep the options once or brighten the proof strip | Suppress hint |
| `PhotoViewer.sendFly` | 220 ms | Move between thumbnail and viewer when an origin exists | Open without travel |
| `LiveFilm.sendFly` | 220 ms | The page of a film grows out of its picture in the row and goes back into it | Fade in place |
| `RideCardView.pillIn` | 150 ms | Crossfade the current ride status | Replace in place |
| `AlbumView.HorizontalPager` | pager snap | Settle a horizontal page drag | Set current page directly |
| `VoiceBubbleView` | playback clock | Advance the cursor only during playback | Show elapsed time |
| `LoopClip` | asset timing | Animate a visible loop | Show its still frame |

`ChatMotionTest` checks direct kit references and named timing constants in the chat module against this table. Express every new local motion duration as a constant ending in `_MS` and each speed multiplier with `_SPEED`. Document host-supplied intervals and springs beside them. Keep timing guards and accessibility windows unchanged when tuning visual motion.
