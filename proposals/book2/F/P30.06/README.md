# P30.06 · Place backdrop and tap policy

Run `bash proposals/book2/F/P30.06/check.sh` from the reference root with JDK 21, LIB pointing at
the Kotlin 2.5.0 and JUnit 4.13.2 jars and SERIAL at the cached serialization-core JVM jar.
The check uses the real kernel and serialization declarations, P30.02 and the AttentionMode
declaration. Only the isolated host test sees the internal P30.04 signals.

Prepare PlaceBackdrop once from a matched decoded image and all its sRGB pixels, away from the
draw path. A black underlay, source-over grade and dark vignette keep the luminance estimate
conservative through crop and depth changes. Draw the named static gradient when no image can
be shown. Supply the available depth id only for a supported path and allow it only while
the governor, motion setting and interaction permit. Shedding keeps the flat 2D picture.

This SceneLayer.kt is an additive fragment for the existing file. Preserve its SceneBackdrop
interface, visit key, director-provided beats, time and pins. Implement PlaceCanvas inside that
slot, route depth through the existing host, and set white serif narration below NARRATION_TOP.
Bind the live advanceScene callback on each newly eligible frame. Clear it on cover, waits and
disposal. Do not rebind from each redraw. A tap consumes only that callback before invoking it.
The retained owner still validates the frame. This adds no notice, history or cue handling.

The synthetic JVM checks exercise contrast, draw commands, fallback and director progression.
Android canvas and text layout, host depth integration, the actual SceneTwoShots matrix with
art, placeholder, night and PhoneSmall at scale 1.3, Gradle and device checks remain open.
