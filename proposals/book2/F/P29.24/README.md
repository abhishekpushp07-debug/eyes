# Accessible messenger actions

Use one P29.12 `DeadlineSlot` per serial playback host. After claiming a revealed wait, construct
`MessengersA11y.Deadline` with the slot, saved occurrence, interaction and wait fields. This calls
`slot.replace` once. Use the binding's `strip` for both the header and travelling bar. The host
supplies localized words using the displayed closing time or a timed-question phrase for a
seconds-only wait. Keep the existing skip action separate. Option zero is an ordinary choice.

On navigation, lock, unlock or a change to projected rows, including tried state, construct
`binding.Publication(occurrence, visibleInteraction, site, rows)` on the serial host. Supply only
the routed, revealed interaction and its projected `OptionView` rows in display order. Use a null
interaction when hidden, locked or when the phone's travelling question bar is absent.

Construction withdraws prior gestures immediately and captures one route and one snapshot.
Queue only the captured publication's `present()`. It mounts the surface, binds the header rows
and announces in that order. It returns null for cancelled, mismatched or superseded work.
Call `dispose()` on cancellation or unmount. A speech callback may navigate or finish the wait
synchronously. Read the binding's current actions after publication and draw through the surface.

When the shell owns input for a return, call `binding.holdForReturn()` once before staging the
stack. Keep its release function with the shell's open callback for this departure. Discard
any prior pending publication. Until release, even newly queued unlocked projections stay
hidden. Only after a successful release capture the current route and rows again. A silent
return uses the same callback for the prior route. A stale or repeated release fails, as does
release after replacement or expiry. The shell alone stages notices and requests the combined
cue. A hold never changes the timer's lifecycle or authorizes real-time overlap with a scene.

Use the ordinary option list, expose “Let the time pass” separately and disable tried rows with `Action.enabled`.
Submit each original `index` even when labels repeat or visible order differs. An empty projection
still exposes pass. The travelling bar stays passive. Read `binding.actions` after each transition.
Retained gestures check the same mount again at dispatch. Navigation preserves the wait's speech
and tick boundaries. Changes during pause take effect on the next active run.

On the serial owner thread, call `anchor` with the latest remaining time and run after entry, pause and resume. Supply a null run while paused. Feed committed progress at half, one fifth and one tenth remaining to `checkpoint`. Use its returned tick once. Draw has no side effects.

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

The isolated host compiles the P29.07 bubble, P29.11 timer, P29.12 slot, routes, strip and tray
acknowledgement, kernel clock, VM Choose and Timeout declarations, OptionView and receipt constants.
It uses the phone's QuestionBar visibility rule with the Compose annotation removed. The fixture
supplies synthetic projections and an in-memory store. The mini episode, P16.24 integration,
durable recovery, live session publication, VM routing, Compose semantics and device screen reader
checks remain open.

To include the isolated return check, set `SERIAL` to the existing kotlinx-serialization-core-jvm
1.10.0 jar and run `bash proposals/book2/F/P29.24/check.sh --return`. This uses the P30.05
queue, P30.10 shell and P30.11 presenter with their existing scene sources. It extracts the
same AttentionMode, Arrival and NoticeGroup declarations as P30.11. A synthetic reminder yields
one accepted notice targeting the held question. The timer starts after the away span ends.
The fixture counts requests at the host boundary. Hardware delivery remains unverified.
