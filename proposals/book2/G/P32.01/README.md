# P32.01 · The loupe

Use OpenJDK 21 and a writable existing directory in OUT. Run from this folder.

- `bash check.sh LIB GEOMETRY` compiles the independent state and runs LoupeTest. LIB contains the
  Kotlin 2.5.0 compiler and runtime, JUnit 4.13.2 and Hamcrest 1.3. GEOMETRY is the existing
  ui-geometry-android-1.13.1.jar.
- `bash android/check.sh LIB HOST` compiles the same state with the Android adapter and mounts it
  in a ComposeView. Use the prebuilt offline Android test classpath in HOST. Its lib directory
  contains Compose Android 1.13.1, Activity 1.13.1, AndroidX resource IDs, Robolectric 4.18.1,
  native graphics, Kotlin runtime, JUnit and their existing dependencies. Its kotlinc directory
  holds kotlin-compose-compiler-plugin-embeddable-2.5.0.jar. Its plain and sdk directories contain
  android-all-17-robolectric-16653203.jar and android-all-instrumented-17-robolectric-16653203-i7.jar,
  respectively. No dependency resolution is needed.

The state takes viewport pixels, a transformed image rectangle after fit, pan and zoom, viewport
pixels per source pixel, a radius and positive finger gap. The image must intersect the viewport.
The lens shrinks to leave the gap even at the flip. Press follows a recognized hold. Drag clamps
to the visible picture. Lift and tap return source pixels. Ignore Offset.Unspecified.

Keep one LoupeLayer per fixed transform and source bitmap. Append its attach modifier in place of
the image tap detector. Replace it on image or transform changes. Leave the divider first refusal
of its handle and keep the screen reader on the existing region list. The callback receives a
normalized image point for selection, e.g. CompareAnswer.select(ImagePoint(it.x, it.y)). Confirmation
and hit testing stay separate. The layer uses a BitmapShader by default. Supply shader = false for
the scaled Canvas path. Draw samples only the supplied picture. Keep overlays out of this bitmap.

The Android sources are isolated alongside the portable state to preserve geometry-only consumers.
LoupeShotsTest uses synthetic MotionEvents, native Canvas pixel assertions and a mounted recomposer.
Studio SHOT goldens, production surface routing, hardware timing, memory and device proof remain open.
Keep P22.03, P19.05, P26.02, P26.04 and both original checks. P25.25, owner GO and approved immutable
P26.01 book2-start remain prerequisites for integration.
