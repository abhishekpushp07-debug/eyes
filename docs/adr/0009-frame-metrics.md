# ADR 0009 · Window frame measurements

The effects governor needs timings even when animations run on the render thread. An
always-on frame callback wakes a static reader and misses work outside Compose.

Use AndroidX Metrics Performance 1.0.0 (JankStats) in `:render:fx` only. The activity
owns one observer per visible window. The callback copies primitive durations and
navigation categories before the library recycles its frame data. A background worker
retains up to 600 timings per category for 32 recently used screen and surface pairs.
A separate rolling three-second count drives the governor. Compare durations to the
actual display interval, including refresh-rate changes. A debug view reads percentiles
on demand. Measurements are local, transient, and contain no title or player text.

Rendering uses the existing Compose convention, `:ui:kit` for device tier and theme,
and `:kernel` for shared contracts. The platform sensor, story engine, and media code
stay outside the renderer. Only shader source assets are packaged with it. On API 26,
or after a failed shader compile, the same modifiers use draw-only fallbacks.

A test-only edge to the existing Activity Compose catalog entry hosts the idle-frame
check under Robolectric. It adds no dependency to the production classpath.
