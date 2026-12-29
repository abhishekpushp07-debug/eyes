# P33.10 · Floating window geometry

Run here with Kotlin/JVM 2.x and a JDK.

```sh
kotlinc *.kt -include-runtime -d /tmp/dock.jar
java -cp /tmp/dock.jar studio.ui.phone.FloatDockTestKt
java -cp /tmp/dock.jar studio.ui.phone.FloatingStreamShotsTestKt
```

Bind one shell sample per change. Use a stable Opening token for one live occurrence.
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
