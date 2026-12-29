# P33.10 · Floating window geometry

Run here with Kotlin/JVM 2.x and a JDK.

```sh
kotlinc ../P33.04/RealtimeRun.kt *.kt -include-runtime -d /tmp/dock.jar
java -cp /tmp/dock.jar studio.ui.phone.FloatDockTestKt
java -cp /tmp/dock.jar studio.ui.phone.FloatingStreamShotsTestKt
```

For a timed visit that can transfer to a new run, the session writer supplies
the retained director's selection check to the shell.

```kotlin
val layer = FloatingStream(bounds, window, tab, minimumPx) { director.sample(it) != null }
```

Keep this check read-only and non-reentrant. Serialize it with attachment,
binding, input and replacement. A single run that never transfers may still
be passed directly. Standalone shells omit the check and director host.
Use attach(opening, selectedDirectorHost) after each restore. A null return
rejects an inactive or foreign host without changing the layer. During a write
the old host cannot act, including pausing the layer. A refused write restores
its target. A committed transfer keeps it hidden until a fresh attach and bind.

Bind one shell sample per change. Use a stable Opening token for one live occurrence.
Keep one FloatingStream for the measured shell. On a restored path call attach
with that opening and pass its returned host to bind. On departure pause the
layer before pausing the director. The director alone can also hide the target
immediately. A replacement cancels the drag and retains the last settled geometry.
It retains a tuck only for the same opening. Recompute occupied regions on return.
Use a fresh opening for each new path, even if the stream key repeats. For an
attached host, a null live sample closes the occurrence. Hidden states while live
keep the opening. Direct bind without a host works only before the first attach.
Supply only committed beats. Set sceneShowsItem only for the exact item hosted by
the visible scene. The shell maps a valid open request to its current route.
This draft adapts the earlier synthetic dock and continuity probes. No app module
imports are needed. P33.09 and the shell use separate tokens for their own callbacks.

Bounds exclude insets. Use measured window, tab and minimum hit sizes in pixels.
Include all reserved regions, including composer, options, answer bar and call chip.
The JVM types stand in for layout coordinates. A drop uses the clamped top-left
origin. Ties follow corner declaration order. Placement includes the chosen corner
and origin. If none fit, return null and expose an existing shell action instead
of covering controls or leaving a tab that cannot restore. A swipe off the edge
is a distinct gesture. Only the current target can act. Translate just its layer.

At 5318a2bc P14.01 navigation is blocked in a scene. Resolve the in-hand route and
P28.11 chip measurement before integration. Android layout, gesture classification,
real occlusion, accessibility, layer recomposition measurement and SHOTs remain open.
