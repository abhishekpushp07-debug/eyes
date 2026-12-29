# P41.14 · Flash limits

Run in this directory with Kotlin 2.x and a JDK.

```sh
kotlinc *.kt ../P33.11/StreamEffects.kt -include-runtime -d /tmp/flash.jar
java -jar /tmp/flash.jar
```

The two production sources have no dependency on each other. Only the joint
JVM test reads both. For each reachable timeline supply every potential
excursion with screen area and absolute linear light change rounded up in
percent. Include small contributions, simultaneous cues and entry changes.
A large change exceeds 1,000 basis points. At one tick each additional large
change from smaller fragments needs at least two contributions and 1,001
points. The conservative count is independent of arrival order. A rolling
half-open second admits at most three. The 10% threshold is provisional.

For a complete path use `stageFlashRate`. For a staged replay, retain one
`StageFlashWindow` per reachable path and append each segment once, in order,
on the same millisecond clock. Simultaneous fragments may cross a boundary.
Do not resubmit a prior prefix or start the count over when the view changes.
A backward segment or invalid percentage rejects the entire path. A replay
that reconstructs from scratch must include the whole committed prefix.

The four Book 1 registry entries at 5318a2bce38e7d2a08aaed51390d89613e977155
are proposed limits pending actual strip measurements. Zero counts mean zero
large swings. The test samples all three P33.11 stage transforms at 1 ms.
White-out counts the initial cap plus rise and fall. Create one `FlashStage`
from the effective policy per opening. It owns P33.11 Playback and survives
host replacements. Draw `shown` before any cues. A restricted opening
reserves half the linear-light range from its first frame, without needing
advance knowledge of any cue. Pass committed occurrences and active times to
`sample` before drawing. Ignore a null result. Retain the same frozen source
for the clip. The white-out starts at the previous displayed transform,
including a partial or complete dim. Its reduced slope limit of 0.0005/ms
includes entry when already restricted. A newly restricted brighter source
immediately clamps to the P33.11 mid-grey ceiling. A simultaneous hard cap
and continuous transition from above that ceiling are impossible. Count this
switch in the staging budget. The slope check resumes at the clamp. Share the
transform between both views, freeze the field on request and leave captions
and the mark outside the stage. A new policy reads current saved inputs. Null
follows motion. An explicit setting stays intact even when motion vetoes
the original effect. Keep the two-second fault gate and disable the original
moving faults under either restriction. These sources add no storage keys.

The test checks 12 retained entries at 1 ms, a newly restricted opening,
21 mid-cue restrictions
and splits three staging paths at every boundary. That includes a fourth
cut inside one second, a cut exactly on expiry and same-tick fragments.

Still open are staging expansion and compiler hookup, combined rendered
layers, live Android settings, composite policy switches, Android strip and device evidence.

## Retained stage delivery on the JVM

The host adapter in `host/StageDelivery.kt` connects P33.04, P33.09,
P41.02 and P41.03 to the public render API. Keep the host outside render. From here
with Bash and the existing coroutines JVM jar, run the additional test.

```sh
set -eu
out=$(mktemp -d)
trap 'rm -rf "$out"' EXIT
kotlinc FlashBudget.kt host/*.kt ../P33.04/RealtimeRun.kt ../P33.09/StreamDirector.kt ../P33.11/StreamEffects.kt \
  ../P41.02/Settings{V2,Migration}.kt ../P41.03/SystemComfort.kt \
  -cp "$COROUTINES" -include-runtime -d "$out/stage.jar"
java -cp "$out/stage.jar:$COROUTINES" studio.render.fx.safety.StageDeliveryTestKt
```

On the serial writer keep `StageDelivery(visit::sample, visit::reveals)`
for one opening. Bind both reads to the same retained P33.09 StreamDirector.
Use `StageDelivery(run)` only for a single run without a transfer.
After each restore, transfer or display replacement call
`attach(owner, settings, phone)` with the selected director host, the
current store and comfort port. An optional live flash override defaults
to null. P41.02 stores ReduceMotion only. No flash key is written.
Discard the old view and detach on departure.

Draw `host.frame(sample)` at opening, on preference changes and on subsequent
ticks. Capture `visit.sample(owner)` with the request and drop nulls.
For each newly visible effect, also supply `StageDelivery.Event(ordinal,
cue, reveal)` with a contiguous zero-based ordinal and the original
reveal from the current journal. A transfer may reconstruct the journal.
Reacquire the reveal at its committed position. A repeated ordinal must
match both that position and its cue. Later effects can share a reveal
but may never step backwards even on simultaneous reveals. The binding
owns visibility and cue mapping. Refreshes without an event continue at
the original active time. A rejected or stale call returns null and must
never paint. Use one accepted frame for page and miniature. Keep the
localized live or ended mark and captions outside the transform.

The synthetic test checks 27 settings combinations both with and without
a transfer while paused. It also transfers an active run during a policy
read. Rebuilding the journal and changing the monotonic origin must
preserve the current white-out and its restricted fade. A late cut cannot
end the successor. P33.09 checks the claimed snapshot. Binding a single-claim
storage slot to the correct occurrence and revision remains the storage
owner's job. Durable process restoration, the real effect binding, Android
and physical measurements remain open.
