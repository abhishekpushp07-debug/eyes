# Simulated phone decoration

P29.13 is an isolated game UI draft. A title supplies an appearance and a condition. The visual
selector receives an evaluated boolean and switches the drawn keyboard label and status indicator
together. A clean app always shows the plain drawing. There is no input capture or device monitoring.

Keep one UI-thread WatchSurface with the plain key label above the predictive-back layers.
Follow the existing reportPhoneFocus lifecycle. At the start of each RESUMED interval capture
`val foreground = surface.resume<R>()` for the shell route type R. In the collector's finally
block call `foreground.interrupt()`. A stopped collector cannot rebind or clear a replacement.

Call `foreground.bind(state, appearance, active, legacyLabel, opening)` synchronously for each
committed shell, visibility or profile change. Read the current state at dispatch. Use false until
the condition is known. Only a missing table uses the profile's legacy label. The shell's
FocusReporter decides visibility without sending a focus intent. Null state, lock, scene, home,
covering modal or insufficient opening clears both decorations. A pinned overlay leaves the app
visible. Draw both fields from the same frame. The host controls keyboard visibility and other icons.

Capture each returned visit in its own condition subscription. For immediate observations call
`visit.update(active)`. For deferred work capture `val paint = visit.queued(active)` in observation
order on the UI thread, then post paint to that thread. Only the newest observation can paint.
Do not queue raw bind or update calls. Interrupt the visit when its subscription ends.

## Reproduce the isolated JVM check

Run `bash proposals/book2/F/P29.13/check.sh` at the reference root with JDK 21. Set LIB to an
absolute directory containing Kotlin 2.5.0 embeddable and its runtime, kotlin-stdlib-2.5.0.jar,
junit-4.13.2.jar and hamcrest-core-1.3.jar. Set SHOTS to an output directory to retain the images.

The JVM 17 target uses the actual shell reducer, state and focus visibility logic, omitting Compose
annotations and using a copy-on-write list stand-in. Headless tests compare pixels on a synthetic
phone surface. Lifecycle transitions are driven manually. Manifest parsing, engine selectors,
Android collector wiring, real mini and official screenshots remain open.
