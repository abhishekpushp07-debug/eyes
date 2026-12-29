# Loupe gesture geometry

Run `bash check.sh LIB GEOMETRY` with JDK 21, Kotlin 2.5.0 compiler libraries, JUnit 4.13.2 and Hamcrest
1.3 in LIB, and the path to the existing ui-geometry-android-1.13.1.jar in GEOMETRY. The runner compiles
to JVM 17 with warnings treated as errors.

Use one state per fixed transform. Supply viewport size, the image rectangle after fit, pan and zoom,
current viewport pixels per source pixel, requested lens radius and finger gap. Use viewport pixels for
all dimensions. The image must intersect the viewport. Leave enough vertical space for the gap on either
side of the midpoint. The radius shrinks on small viewports. Cancel before changing transforms.

- Route a quick tap to tap. Call press once the host recognizes a hold, then drag and lift. Feed the last
  pointer coordinate to drag before lifting. Cancel on interruption. Ignore Offset.Unspecified.
- A press in a margin does nothing. A drag beyond the visible picture stops at its edge. Nonfinite
  drags keep the last valid point. The lens sits above that point when it fits and below otherwise.
- The cross is drawn at center in the viewport. Place the ring at the source pixel returned by lift or
  tap. Both use the same inverse transform, independent of lens placement.
- For either sampling path, clip to a circle at center with the actual radius. Draw the picture only at
  lensScale with origin `center - focus * lensScale`, then draw the cross. Read moving coordinates in
  the draw layer. The host must invalidate drawing on pointer updates.

This tests pure state with Compose geometry. Sixty drags per zoom exercise coordinates only. Android
gesture routing, drawing, shader and scaled fallback parity, recomposition counting, device performance,
the two zoom screenshots and flipped screenshot remain open.
