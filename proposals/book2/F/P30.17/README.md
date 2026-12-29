# Place ambience

Run `bash proposals/book2/F/P30.17/check.sh` from the checkout root with JDK 21, LIB and SERIAL
as in P30.02. This isolated Kotlin 2.5.0 and JUnit 4.13.2 check uses the existing Bus, BedPlayer
and extracted AudioEngine interface from the pinned media module. Its silent fake advances a
virtual playback clock. Only the host test depends on the P30.02 place model.

## Use on the audio writer

Create PlaceBeds with the current underlying mix and the validated profile fade duration in
milliseconds. Feed `update` the latest underlying bed ID, ambient bus gain and smoothed tension
gain alongside the validated place's ambient ID and phone mode. Use only verified bed IDs.
Use null for a bedless place or when leaving. A change of spot keeps the place's ID. An underlying
bed change during the scene takes effect on exit. Use a null underlying bed to return to silence.

Keep one routing point for settings and atmosphere changes. Apply settings first, then reapply the
latest mix here before playback whenever settings, focus policy or tension change. For an away
place with a bed, the chosen fixed step halves linear ambient gain (about −6 dB). The tension
audio gain is capped just below P23.06's PEAK threshold using its existing gain curve. The
story's tension value stays unchanged. A bedless place leaves both layers at the underlying mix.

Call `setPaused(true)` when the title owner suspends audio. Resume the engine before calling
`setPaused(false)`. Only the latest target is then sent. Keep the existing engine responsible for
mix ramps, streams, loop overlap, focus and release. Discard the policy on title close.

## Evidence and limits

The fake runs the actual two-track player through a reversed change, retargets during a paused
fade, a loop overlap, a fade to silence and idle release. Every allocation checks the two-track
limit. No audio files are opened or created. Live profile and focus wiring, decoder resources,
streamed playback on device and audible seam quality remain unverified.
