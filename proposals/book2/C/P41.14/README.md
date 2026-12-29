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
White-out counts the initial cap plus rise and fall. The reduced slope limit
of 0.0005/ms starts at the capped first frame on a fixed source. Ensure the
host preconditions a brighter source before that frame. A switch from a
brighter normal frame can drop immediately to the cap. The slope check
starts after that clamp. Include the entry change in the staging budget.

Keep one P33.11 Playback per opening across host replacements. Pass committed
occurrences and active times to `FlashPolicy.stage` before drawing. Ignore a
null result and do not repaint the previous effect from time zero. Share the
transform between both views, freeze the field on request and leave captions
and the mark outside the stage. A new policy reads current saved inputs. Null
follows motion. An explicit setting stays intact even when motion vetoes
the original effect. Keep the two-second fault gate and disable the original
moving faults under either restriction. These sources add no storage keys.

The test replaces the policy twice per cue, checks 21 mid-cue restrictions
and splits three staging paths at every boundary. That includes a fourth
cut inside one second, a cut exactly on expiry and same-tick fragments.

Still open are staging expansion and compiler hookup, combined rendered
layers, live settings, entry continuity, Android strip and device evidence.
