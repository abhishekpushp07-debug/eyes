# P34.03 · Hearing against reading

Run `./check.sh LIB` with JDK 21, Kotlin 2.5.0 compiler jars, JUnit 4.13.2 and Hamcrest 1.3.

Bind one visible attempt at a time. Supply ordered P31.10 reader lines with the original source words
and immutable line targets. Keep the reader's numbered body runs for drawing. Supply the revealed
P34.04 sentence strings in order with punctuation and spaces intact. Never derive links across panels.

Use narrow for the host's tabbed layout and showDocument and showTranscript to bind visible regions.
Retain independent scroll offsets. Keep one play control outside both panels whenever playVisible
is true. Forward playPause to the host player. Only its playback samples change the highlight.
Supply strictly increasing nonnegative sentence start times in milliseconds or null for no marks.
Before the first mark nothing is highlighted. Without audio, set audio to false and show the same text.

Use choose with the zero-based reader index. Confirm the exact displayed answer through the shared bar
and check the live question at dispatch. Cancel confirmation on tab, preview or owner change. Return
false only on definite refusal. Drop old callbacks on departure and reconcile uncertain writes.

Synthetic JVM checks only. Reader and player wiring, P22.05, P19.09, P31.10, P34.01, P34.04,
Android input and rendering, HeardAgainstReadShots, real playback and device checks remain open.
Preserve P25.25, owner GO and approved P26.01 before adoption.
