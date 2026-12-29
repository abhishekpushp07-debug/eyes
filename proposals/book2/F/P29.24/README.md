# Accessible messenger actions

Use one P29.12 `DeadlineSlot` per serial playback host. After claiming a revealed wait, construct
`MessengersA11y.Deadline` with the slot, saved occurrence, interaction and wait fields. This calls
`slot.replace` once. Use the binding's `strip` for both the header and travelling bar. The host
supplies localized words using the displayed closing time or a timed-question phrase for a
seconds-only wait. Keep the existing skip action separate. Option zero is an ordinary choice.

On navigation, lock, unlock or a change in projected rows, including tried state, capture `slot.route(binding.strip)`
immediately. This revokes prior gestures before queued work starts. Call the captured route's
`present` once with the routed occurrence, visible interaction and site. Supply a null interaction
when locked or hidden. Dispose a cancelled route or unmounted surface. Never ask for a fresh route
from a delayed callback.

Pass the current header surface and the revealed question's `OptionView` rows in display order
to `binding.publishOptions(surface, rows)`. Each header accepts one snapshot. Use the ordinary
option list, expose “Let the time pass” separately and mark tried rows disabled with `Action.enabled`.
Submit each original `index` even when labels repeat or visible order differs. An empty projection
still exposes pass. The travelling bar stays passive. Read `binding.actions` after each transition.
Retained gestures check the same mount again at dispatch. Navigation preserves the wait's speech
and tick boundaries. Changes during pause take effect on the next active run.

On the serial owner thread, call `anchor` with the latest remaining time and run after entry, pause and resume. Supply a null run while paused. Feed committed progress at half, one fifth and one tenth remaining to `checkpoint`. Use its returned tick once. Draw has no side effects.

After mounting either surface and publishing any header rows, call `binding.announceProgress()`.
Opening, half and last fifth share one speech cursor. A fresh wait announces its closing time on
the first visible active frame, even if the clock has advanced. It skips reminders already reached
on that frame. While locked, between mounts or after disposal, continue feeding committed progress.
The binding silently consumes reminders and ticks crossed while hidden. A lock during speech also
withdraws any further reminder and tick from that checkpoint. Surface visibility never pauses
the timer on its own. Restore with the same slot and set `restored` to suppress elapsed announcements,
including the opening. Replacing the strip silently retires the former source even when restoring
the same occurrence. On teardown call `retire()` without an exit.

Deliver each action synchronously to the current owner with the captured run. Return the result of `choose` or `letTimePass`. Natural expiry belongs to the timer. If the owner stops with a pending wait, anchor it suspended until lifecycle retry. Retire with the standard exit once the owner clears the wait. A synchronous publication or lifecycle callback cannot submit a nested decision. Acceptance disables replacement gestures too. A refused choice can be retried through the current surface. A refused timeout at zero leaves no actions. Passing adds no haptic or separate return cue.

Use only masked display text for the sender. Speak each Unicode decimal digit separately and each run of mask symbols (`xX*•●…#×∗`) as one localized hidden group. Bind a closed P29.07 bubble to the current tap handler. Both glass and flat tint have a button until open. Use the chat row’s actual receipt enum for tick words.

## Reproduce

From the repository root with JDK 21 and `LIB` pointing to the Kotlin 2.5.0 embeddable compiler and runtime, kotlin-test, kotlin-test-junit, JUnit 4.13.2 and Hamcrest Core 1.3, run `bash proposals/book2/F/P29.24/check.sh`.

The isolated host compiles the P29.07 bubble, P29.11 timer, P29.12 slot, routes and strip, kernel clock, VM Choose and Timeout declarations, the engine’s OptionView declaration and receipt constants. The fixture supplies synthetic inputs and an in-memory store. The mini episode, P16.24 integration, durable recovery, VM routing, Compose semantics and device screen reader checks remain open.
