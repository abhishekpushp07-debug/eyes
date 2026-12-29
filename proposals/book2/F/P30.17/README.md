# Place ambience

Run `bash proposals/book2/F/P30.17/check.sh` from the checkout root with JDK 21, LIB and SERIAL
as in P30.02. The Kotlin 2.5.0 and JUnit 4.13.2 check compiles Bus, BedPlayer and AudioEngine
(including AudioMixer) unchanged. It extracts the four volume fields and defaults from
platform's Settings.kt, omitting persistence and unrelated settings. Only the host test depends
on the P30.02 place model.

## Use on the audio writer

Apply initial volumes first. Create PlaceBeds with AudioMixer, the current mix and the profile fade duration in
milliseconds. Feed `update` the latest underlying bed ID, ambient bus gain and smoothed tension
gain alongside the validated place's ambient ID and phone mode. Use only verified bed IDs.
Use null for a bedless place or when leaving. A change of spot keeps the place's ID. An underlying
bed change during the scene takes effect on exit. Use a null underlying bed to return to silence.

Keep one routing point for settings and atmosphere changes. After each applyVolumes call,
send the same ambient setting through update before the next mixer tick, even while paused.
Route tension gain through update as well. For an away place with a bed, the chosen fixed
step halves linear ambient gain (about −6 dB). The tension
audio gain is capped just below P23.06's PEAK threshold using its existing gain curve. The
story's tension value stays unchanged. A bedless place leaves both layers at the underlying mix.

Call `setPaused(true)` when the title owner suspends audio. A volume change retargets the ambient
ramp even while paused because AudioMixer ticks before resuming playback. Resume the engine before
calling `setPaused(false)` to send the latest bed and tension. Keep the existing engine responsible for
mix ramps, streams, loop overlap, focus and release. Discard the policy on title close.

## Evidence and limits

The fake runs the actual two-track player through a reversed change, retargets during a paused
fade, a loop overlap, a fade to silence and idle release. Every allocation checks the two-track
limit. A mixer regression starts at 0.4, doubles the setting on entry to an away room, then
changes the setting to 0.6 and back to 0.8 during pause. Let the mixer clock advance by a full ramp.
The first resumed gain must be 0.4. Repeat with a final setting of 0.5 and expect 0.25 on resume
and 0.5 on exit. No audio files are opened or created. Live profile and focus wiring, decoder
resources, streamed playback on device and audible seam quality remain unverified.
