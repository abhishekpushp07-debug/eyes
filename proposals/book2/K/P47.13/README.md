# P47.13 · Frame pacing

Run `bash K/P47.13/run.sh lib build-frame` from the extracted checkpoint or
`bash proposals/book2/K/P47.13/run.sh lib build-frame` from the checkout. Use a fresh
output path, JDK 17+ and existing Kotlin 2.5.0 and JUnit 4.13.2 jars.

| Running movement | Requested Hz |
| --- | --- |
| Scroll, gesture, transition | Display peak |
| Reveal, typing, caption, waveform | 60 |
| Grain, clock | 24 |
| Reading, empty or missing region | No vote |

Clamp to the supported peak and to 60 under battery saver. Transition follows the
P23.21 system boost group. The older low-rate group retains its 24 Hz target.
Submit all active motions after applying P47.12 and accessibility limits. A rate
request does not start motion, override an effect cap or schedule frames.

Keep one owner per window. Update on motion, display or saver changes. Use stable
region IDs while attached and release the old view before reusing an ID. Submit
an empty snapshot before disposal. Per-view voting takes the highest active rate
within each region. Window fallback takes the highest across the window. A null
vote releases an earlier preference. Sink calls must not throw or reenter.

Five synthetic JVM tests include 120 comparisons across ten kinds, three fake
displays, two saver states and two voting modes. P23.21 supplied the modifier
categories. Real Android view votes, window fallback wiring, actual refresh rates,
idle-frame counts and device battery measurements remain open. P25.25, Book 1 GO,
immutable approved P26.01, P42.25 GO, CAST-01, LOG_ROW, level 0 and 2D fallback
remain in force. No integration or acceptance claim.
