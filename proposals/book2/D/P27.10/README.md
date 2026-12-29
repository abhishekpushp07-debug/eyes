# P27.10 · Captions for speech

Isolated JVM proposal for 5318a2b. Adapted the inherited word boundaries, meter and scroll helper.
Prepare CaptionLayout on changes to committed rows, active line, names or labels. Render each name
small above the body, align mine to the end and keep the static notice label separate. Measure the
complete line once. Clip the last body's existing layout at drawLast's UTF-16 end and draw its bars
as a single decorative canvas. Give assistive technology only committed lines. Capture whether the
reader can scroll forward before applying the next list and use the two displayed counts, including
the live line, for captionScrollTarget.

Supply only the current line authorized by the director. P27.06 Speaking reports contact and
duration without text. The session must independently resolve the exact active occurrence before
supplying text. Withhold live text on ambiguity. Read elapsed active milliseconds since that
Speaking event, excluding pauses. Replace the live line atomically with its committed row on
reveal or hurry. Discard old draws on replacement or take change. Replay uses committed rows
and no SpeakingState. The recorder owns its highlight and targets.

Run from the checkpoint root with Bash, JDK 21 and LIB pointing to existing pinned jars.

```bash
LIB=/absolute/path/to/lib bash proposals/book2/D/P27.10/verify.sh
```

Seven synthetic draw tests and two playback tests compile together to exercise internal APIs.
P27.02 kernel IDs and P27.06 pace are doubles. The phone source uses only Kotlin, ContactId
and RecordingRow. P27.05, P27.06, P12.16 and P14.03 remain prerequisites. Real session binding,
Compose SpeechCaptions and LevelMeter, recomposition counters, scrolling on device and SHOT
(three rows with one half spoken, reduced motion and font scale 1.3) remain open.
No formal JVM or SHOT pass. Preserve P25.25, Book 1 owner GO, approved immutable P26.01,
later chapter holds, CAST-01, LOG_ROW and level-zero 2D fallback. No ledger change.
