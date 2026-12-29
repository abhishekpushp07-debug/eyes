# P32.11 · Shared final answer bar

Run `bash check.sh LIB` with Kotlin 2.5.0, JUnit 4.13.2 and Hamcrest 1.3 in LIB. JVM 17, warnings as errors.

Use one FinalAnswer on the UI thread for the current attempt. Pass the original single warning line
from the lexicon. Render warning only when present. Use one guarded send path for rows, intervals, rings,
marked words, gathered sets, ties and closing a paper. Pass a callback for the exact displayed answer
and verify that the preview and question are still current at dispatch.

- TAP sends on one activation. TWO_PRESS arms then sends. Use one press per distinct completed action
  and suppress key repeats. A screen reader defaults to TWO_PRESS for commit mode.
- HOLD ignores ordinary clicks. Capture the token from down and call advance with monotonic elapsed
  milliseconds while held and once on release with released true. Draw ring as a fraction from 0 to 1.
  A completed accepted hold requests one heavy haptic. A refusal requires fresh confirmation.
- Cancel immediately on preview change, interruption, focus loss or pointer cancellation. Call depart
  when replacing the owner or leaving the attempt. Return false only on definite refusal. Reconcile
  unknown writes before replacing the bar.

The JVM cases use synthetic answer callbacks and draw states. Wire and verify all seven real surfaces,
lexicon, input events, assistive settings and haptics in the host. FinalAnswerShots, P21.06, P22.03,
P20.03 and original checks remain open. Adoption requires P25.25, owner GO and approved P26.01.
