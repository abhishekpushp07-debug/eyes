# P31.16 · Page recording cache

Keep P31.02, P31.05 and P31.07 beside this directory. Run `bash check.sh LIB CORE` with HotSpot JDK 21,
Kotlin 2.5.0 compiler and runtime jars, JUnit 4.13.2 and Hamcrest 1.3 in LIB and the
kotlinx-serialization-core-jvm 1.10.0 jar as CORE. The allocation test needs ThreadMXBean allocation support.

Use one cache per viewer, document and theme. Supply the tier budget in bytes. Keep the key returned
by prepare for each resident page and replace it after eviction. Width and font scale bucket affect
layout. Pinch zoom is a transform. Before draw, pass viewport changes as a clipped page-space rectangle
and zoom. A detail replaces the base only for that viewport. Close the cache on viewer exit.

The backend supplies an immutable measured Sheet, exact retained byte costs, optional scan dimensions,
a sized region decoder and recordings that replay without allocation. Return null on a failed recording.
The worker executor runs detail capture off the viewer thread. Route swaps through a serial viewer
executor and drain completions on shutdown. Keep backend release safe on rejected delivery.

Synthetic JVM draft. The counter covers warmed replay with a test picture. Cache accounting covers
resident measurements and recordings, excluding queued work and decoder scratch memory. Android
recording, real sized decodes, tier enforcement across transient memory and device timing remain open.
Keep P31.05, P31.07, P17.05, P19.21 and original JVM checks. P25.25, owner GO and approved P26.01
book2-start remain prerequisites for integration.
