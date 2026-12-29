# P40.11 · Nudge policy

Run here on JDK 17+ and Kotlin 2.x with TEST_CP pointing to the existing
kotlin-test, kotlin-test-junit, JUnit 4 and Hamcrest jars.

```sh
set -eu
out=$(mktemp -d)
trap 'rm -rf "$out"' EXIT
kotlinc -cp "$TEST_CP" ../P40.07/StuckLevel.kt *.kt -d "$out/test.jar"
kotlin -cp "$TEST_CP:$out/test.jar" org.junit.runner.JUnitCore studio.ui.phone.NudgePolicyTest
```

Keep one NudgePolicy on the serialized phone owner across player selections.
Give each verified player, title and authored revision a stable opaque
`Any()` token. Keep it across reselection and use a fresh one on reset.
Do not use a player, view or prompt as a token. The host owns this identity.
The policy stores only the token, local IDs and counts for inactive questions.

- On focus call `select(token, interaction, occurrence, prompt, prompt.presentation)`.
  Use the current P40.20 prompt from the ladder. Keep the returned handle.
  Every successful selection invalidates the old handle. Reselecting the
  same occurrence with a fresh prompt recovers all three counts.
- Call `pulse(handle, prompt.presentation, nowMs, frame)` with the live
  presentation at dispatch. A hidden frame suspends that handle. On a
  presenter replacement or settings return call
  `restore(handle, prompt, interaction, occurrence, prompt.presentation)`.
  After hiding, require a new presentation. Discard old callbacks.
- Use `leave(handle)` on departure. Use `leave(handle, finished = true)` for a
  confirmed terminal answer or `finish(token, interaction, occurrence)`
  when the writer completes a question in the background. Use `reset(token)`
  on player or title reset, even when another player is selected. Neither
  operation resets the phone clock. Only the lifecycle writer may select,
  finish or reset.

Send P40.07's stuck level on a monotonic foreground clock. Levels 1–3
permit one visible signal every 20,000 ms, twice each per occurrence.
Fewest pulses wins, then pill, strip, link. Cancel motion on blocked frames.
Only animate in place. Leave manual help available. A pulse never reveals,
requests, navigates or records learning.

At 5318a2bce38e7d2a08aaed51390d89613e977155, feed the visible P15.05 pill
after focus and banner filtering, P20.13's projected chat strip and the
host's hint link. Only Pill may refresh nudgeId. Keep internal chat types
outside ui.phone. Disable motion for guidance off, reduced motion or
competing coaching. Treat holds, deadlines and real-time spans as urgent.

Seven synthetic JVM tests cover three minutes, clock boundaries, blocking,
replacement, reselection, foreign handles and cleanup. Actual host wiring,
animation, process recovery, durable identity and receipt verification,
production rules and module gates remain open.
