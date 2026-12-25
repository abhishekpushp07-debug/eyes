# ADR 0008 · Phone audio

One session owns the mixer. UI, clip, ambient and tension levels multiply by the master level. Persisted gains initialize before playback. Later changes use a 120 ms ramp and start at the current interpolated level.

Use one six-stream Android SoundPool with game usage and sonification for short mono Vorbis cues. Decode on load and discard play requests until the sample is ready. Limit decoded cue data to 1.5 MB per title. A late tick can suggest an action the player did not take.

Reuse Media3 for Opus clips and overlapping beds. Keep the two loop transports separate so a crossfade does not require a seek on an audible player. Apply the focus policy before the final bus gain. Audio and haptic decisions use wall time and never consume story randomness.

This choice adds no native audio library or new decoder dependency. Release every title-owned output when its session closes. Logic tests use fake outputs. Phone approval covers volume, latency, routing and interruption behavior.
