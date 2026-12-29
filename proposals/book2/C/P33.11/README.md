# P33.11 · Stage transforms

Run here with Bash, Kotlin/JVM 2.x and a JDK.

```sh
kotlinc *.kt -include-runtime -d /tmp/stage.jar
for name in StreamEffectsTestKt StreamEffectsShotsTestKt; do
  java -cp /tmp/stage.jar studio.render.fx.$name
done
```

At 5318a2bc P23.13 excludes script dependencies. The host maps committed effects
to Cue. Retain one Playback per opening, including through controller replacement.
On the selected session writer, call sample with the cue's zero-based ordinal,
its original active time, the current active time and the current settings.
Pause the clock until the player returns to the interaction. A null result rejects
the incoming sample. A cut is terminal. Start a new Playback on a different path
even if it reuses the same stream key.

Prepare a single Frame outside draw for page and miniature. Apply its linear RGB
transform to the stage clip at every quality level. Resolve both marks from the
lexicon. Honour freezeField even when the governor would allow motion. Either
motion reduction or flash reduction restricts the entire remaining cue. If enabled
during a white transition, cap the current transform and fade it to black over
one second. Relaxing the setting affects the next cue. Finished black stays black.

Provisional peak 0.8, reduced peak 0.5 and reduced rise 1 s. The white transition
scales its initial source by the cap. Include entry, settings changes, source
motion and handoffs in the eventual composite safety audit. Enabling a restriction
above mid grey may cause a step at the switch. The host still needs the ordered
occurrences with times, including a cut at an end boundary. Android Fx
adapters, actual page and window clipping, colour management, SHOTs and physical
measurements remain open. The strips are synthetic JVM samples.
