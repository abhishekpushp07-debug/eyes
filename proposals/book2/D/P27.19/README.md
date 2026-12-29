# P27.19 · Playing a recording that has sound

JVM proposal for 5318a2b. P27.16, P27.18, P19.08, P23.01, P25.25, P26.01 and Book 1 GO remain prerequisites.

Use one serialized Selection outside both restorable copies. Build a fresh Track.finished(entries, durationMs) from validated rows and pass the same entry objects to one RecordingView. The host must independently match the asset and never regenerate authorization from a save. Pass a fresh handle per select(track, clip), with no aliasing behind handles. Keep the session bounded as it remembers handles. The current grant can be claimed once. On a rejected view binding the caller still owns the player and must close it.

Selection starts without focus. Route current focus to Selection.focus and resume explicitly after loss or hiding. Replacing or withdrawing closes the previous player or releases an unused handle. Before releasing any handle, the host pauses active playback and requires a synchronous
`VoiceClip.confirmSilence()` acknowledgement for that handle, including pending fades.
Return false for unknown or pending silence. A failed pause, confirmation or release during
retirement propagates and blocks further selection. Never retry an ambiguous operation.
A distinct unused replacement is retired separately. On mute, withdraw before switching to the silent clock. Constructing a muted player alone ignores the grant and leaves it with the host. Dispose silent players separately.

For live playback supply a director reveal callback and queue hurryAction() for the current line. Call frame() on display frames for clip or clock playback. The clip stops at the exclusive end. The 40 ms fade is provisional. Synthetic checks assume trusted synchronous controls. Deliver visibility changes from the screen owner outside clip callbacks. Never recursively hide the screen or pause from a position getter. Repeated loss of the same focus state is safe. A position read that triggers a newer
sample or a seek discards the old return value. The regression cases seek to 5000 ms
during an end sample and hand off to a new live line at 5200 ms during a frame. Real output, bus arbitration, recovery, rendering and performed stops remain open.

For timed muted playback use `RecordingPlayback(track, clockMs = clock)` with an optional trailing
live reveal callback. Supply a synchronous non-reentrant monotonic millisecond clock on the same
writer as the view. Pass the player alone to the view. The P27.16 note about manually supplying
muted deltas still applies to the original constructor. The clock constructor accepts no grant or
manual elapsed deltas. Use `visible(false)` on departure and resume explicitly after returning.
A delayed frame or pause stops at the next live mark. Only the director can reveal the row or
begin the next line. The muted clock never takes audio focus.

Run from the archive root with JDK 21 and LIB pointing to the existing Kotlin and JUnit jars.
This compiles P27.05 against the P27.16 kernel ID double, then compiles recorder code separately
against those engine classes. The duplicate row fixture is excluded. All inputs are synthetic.
Title and Android behavior, device output, CAST-01, LOG_ROW, the 2D fallback and chapter holds
remain open or unchanged.

```bash
bash proposals/book2/D/P27.05/check.sh
```

A queued hurry belongs to one live play interval. Discard it on pause, loss of focus
or hiding the screen. After explicit resume bind a fresh action even on the same line.
An action captured after focus loss, hiding or explicit pause is inert. A natural end mark
leaves the active line with the director. Direct hurry remains a synchronous director input.
