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

## Batched stage delivery in the draft host

For a transfer that spans several effects, keep one StreamStage per opening.
It lives outside render and uses P41.14 FlashStage directly. Use it as the
sole stage owner for this path. Do not also send these cues to StageDelivery.
The original checks above still test the independent P33.11 render module.
Run the host probe from the same directory with Bash and Kotlin/JVM 2.x.

```bash
set -eu
out=$(mktemp -d)
trap 'rm -rf "$out"' EXIT
kotlinc StreamEffects.kt ../P41.14/FlashBudget.kt ../P33.04/RealtimeRun.kt \
  ../P33.09/StreamDirector.kt host/*.kt -include-runtime -d "$out/host.jar"
java -cp "$out/host.jar" studio.apps.stream.StreamStageTestKt
```

Use `StreamStage(visit::sample, visit::reveals, effects)` with one retained
StreamDirector on its serial writer. The trusted append-only reveal list
has stable order across copies. Bind each revealed item to its ordered
committed effects, returning an empty list for other items. Supply only
effects eligible at that item's first reveal. Resolve current flash and
motion policy on each frame. Keep selection checks read-only. The writer
must publish preference changes to the stage even in the absence of a draw.
A delayed batch uses one policy, without reconstructing unobserved changes.

Call `stage.attach(owner) { policy }` after each restore or view switch.
Call `view.frame(checkpoint)` on the current host. If it returns null,
discard the entire request. On success use its one frame for both clips,
including the ended mark. Detach on departure. A late draw advances the
previous transform to each intervening cue's original active millisecond
before starting the next one. Only the final frame is exposed. Use a new
stage on path changes. No mapping, cursor or policy is persisted.

The JVM test checks all four time allowances, delayed and timely batches,
reduced and ordinary effects, a copied journal, return on a new monotonic
origin and a stale lookup. The views stand in for page and miniature.
Actual binding, settings delivery while paused, journal allocation costs,
durable opening identity, Android clipping, SHOT and device evidence remain open.
